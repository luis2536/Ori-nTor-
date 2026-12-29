mod agents;
mod models;
mod state;

use axum::{
    extract::{Path, State},
    http::StatusCode,
    response::IntoResponse,
    routing::{delete, get, post},
    Json, Router,
};
use models::{
    AgentCommandRequest, AgentToggleRequest, ApiResponse, NodeStatus, PayoutRecord, PayoutRequest,
    PoolNode, RustHealthResponse, TelemetryPacket,
};
use state::{now_ms, PoolState, SNAPSHOT_FILE};
use std::net::SocketAddr;
use std::sync::Arc;
use tokio::sync::RwLock;
use tower_http::cors::{Any, CorsLayer};
use tracing::info;

type SharedState = Arc<RwLock<PoolState>>;

#[tokio::main]
async fn main() {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env()
                .unwrap_or_else(|_| "orion_thor_core=info".into()),
        )
        .init();

    let snapshot_path = std::env::var("ORION_SNAPSHOT_PATH")
        .unwrap_or_else(|_| SNAPSHOT_FILE.to_string());
    let bind_addr = std::env::var("ORION_BIND")
        .unwrap_or_else(|_| "0.0.0.0:8080".to_string());

    let shared = Arc::new(RwLock::new(PoolState::load_or_init(snapshot_path)));
    {
        let mut s = shared.write().await;
        s.log_event("rust_core", "INFO", "Núcleo Rust Orion Thor v3.0 iniciado en modo Local-First.".into());
    }

    // Launch autonomous Tokio agents loop
    tokio::spawn(agents::spawn_autonomous_agents(shared.clone()));

    let cors = CorsLayer::new()
        .allow_origin(Any)
        .allow_methods(Any)
        .allow_headers(Any);

    let app = Router::new()
        .route("/api/rust/health", get(get_health))
        .route("/api/pool/stats", get(get_stats))
        .route("/api/nodes", get(list_nodes).post(upsert_node))
        .route("/api/nodes/:id", delete(delete_node))
        .route("/api/telemetry", post(ingest_telemetry))
        .route("/api/payouts", get(list_payouts))
        .route("/api/payouts/request", post(request_payout))
        .route("/api/payouts/:id/approve", post(approve_payout))
        .route("/api/agents", get(list_agents))
        .route("/api/agents/toggle", post(toggle_agent))
        .route("/api/agents/command", post(run_agent_command))
        .layer(cors)
        .with_state(shared);

    let addr: SocketAddr = bind_addr.parse().expect("ORION_BIND inválida");
    info!("Orion Thor Rust Core escuchando en http://{}", addr);
    let listener = tokio::net::TcpListener::bind(addr)
        .await
        .expect("No se pudo abrir el puerto TCP");
    axum::serve(listener, app).await.expect("Error ejecutando axum");
}

async fn get_health(State(state): State<SharedState>) -> Json<RustHealthResponse> {
    let s = state.read().await;
    let active_nodes = s.data.nodes.values().filter(|n| n.status != NodeStatus::Offline).count();
    let active_agents = s.data.agents.iter().filter(|a| a.enabled).count();
    Json(RustHealthResponse {
        ok: true,
        engine: "Orion Thor Rust Core (tokio + axum)".into(),
        version: env!("CARGO_PKG_VERSION").into(),
        arch: std::env::consts::ARCH.into(),
        os: std::env::consts::OS.into(),
        uptime_secs: s.started_at.elapsed().as_secs(),
        active_nodes,
        total_nodes: s.data.nodes.len(),
        active_agents,
        snapshot_path: s.snapshot_path.clone(),
    })
}

async fn get_stats(State(state): State<SharedState>) -> Json<models::PoolStatsResponse> {
    let s = state.read().await;
    Json(s.stats())
}

async fn list_nodes(State(state): State<SharedState>) -> Json<Vec<PoolNode>> {
    let s = state.read().await;
    let mut list: Vec<PoolNode> = s.data.nodes.values().cloned().collect();
    list.sort_by(|a, b| a.id.cmp(&b.id));
    Json(list)
}

async fn upsert_node(
    State(state): State<SharedState>,
    Json(mut node): Json<PoolNode>,
) -> impl IntoResponse {
    if node.id.trim().is_empty() {
        return (
            StatusCode::BAD_REQUEST,
            Json(ApiResponse {
                ok: false,
                message: "El ID del nodo es obligatorio".into(),
            }),
        );
    }
    node.last_seen_ms = now_ms();
    let mut s = state.write().await;
    let id = node.id.clone();
    s.data.nodes.insert(id.clone(), node);
    s.log_event("nodes_api", "SYNC", format!("Nodo registrado/actualizado vía API: {}", id));
    let _ = s.save_snapshot();
    (
        StatusCode::OK,
        Json(ApiResponse {
            ok: true,
            message: format!("Nodo {} guardado", id),
        }),
    )
}

async fn delete_node(
    State(state): State<SharedState>,
    Path(id): Path<String>,
) -> impl IntoResponse {
    let mut s = state.write().await;
    if s.data.nodes.remove(&id).is_some() {
        s.log_event("nodes_api", "WARN", format!("Nodo eliminado: {}", id));
        let _ = s.save_snapshot();
        (
            StatusCode::OK,
            Json(ApiResponse {
                ok: true,
                message: format!("Nodo {} eliminado", id),
            }),
        )
    } else {
        (
            StatusCode::NOT_FOUND,
            Json(ApiResponse {
                ok: false,
                message: format!("Nodo {} no encontrado", id),
            }),
        )
    }
}

async fn ingest_telemetry(
    State(state): State<SharedState>,
    Json(pkt): Json<TelemetryPacket>,
) -> Json<ApiResponse> {
    let mut s = state.write().await;
    let ts = now_ms();
    let status = if pkt.hashrate == 0 {
        NodeStatus::Offline
    } else if pkt.temp >= 43.0 || pkt.battery <= 15 {
        NodeStatus::Throttled
    } else {
        NodeStatus::Online
    };

    let entry = s.data.nodes.entry(pkt.miner_id.clone()).or_insert_with(|| PoolNode {
        id: pkt.miner_id.clone(),
        label: pkt.miner_id.clone(),
        tailscale_ip: "Tailscale/VPN".into(),
        status: NodeStatus::Online,
        hash_rate_hs: 0,
        shares_accepted: 0,
        battery_percent: pkt.battery,
        temp_celsius: pkt.temp,
        power_limit_percent: pkt.power_limit,
        wallet: pkt.wallet.clone(),
        region: pkt.region.clone().unwrap_or_else(|| "LATAM".into()),
        terms_accepted: pkt.terms_accepted,
        last_seen_ms: ts,
    });

    entry.hash_rate_hs = pkt.hashrate;
    entry.shares_accepted = entry.shares_accepted.saturating_add(pkt.new_shares);
    entry.temp_celsius = pkt.temp;
    entry.battery_percent = pkt.battery;
    entry.power_limit_percent = pkt.power_limit;
    entry.status = status;
    entry.terms_accepted = pkt.terms_accepted || entry.terms_accepted;
    if !pkt.wallet.is_empty() {
        entry.wallet = pkt.wallet;
    }
    entry.last_seen_ms = ts;

    if pkt.new_shares > 0 {
        s.data.total_mined_xmr += (pkt.new_shares as f64) * 0.0000042;
    }

    Json(ApiResponse {
        ok: true,
        message: "Telemetría procesada por Rust Core".into(),
    })
}

async fn list_payouts(State(state): State<SharedState>) -> Json<Vec<PayoutRecord>> {
    let s = state.read().await;
    Json(s.data.payouts.clone())
}

async fn request_payout(
    State(state): State<SharedState>,
    Json(req): Json<PayoutRequest>,
) -> Json<ApiResponse> {
    let mut s = state.write().await;
    let id = format!("PAY-{}", now_ms() % 1_000_000);
    s.data.payouts.insert(
        0,
        PayoutRecord {
            id: id.clone(),
            worker_id: req.worker_id.clone(),
            destination_wallet: req.wallet,
            amount_xmr: req.amount_xmr,
            share_percent: req.share_percent,
            status: "PENDING".into(),
            created_at_ms: now_ms(),
        },
    );
    s.log_event(
        "pplns_auditor",
        "SYNC",
        format!("Solicitud de cobro {} creada por {} ({:.6} XMR).", id, req.worker_id, req.amount_xmr),
    );
    let _ = s.save_snapshot();
    Json(ApiResponse {
        ok: true,
        message: format!("Pago {} registrado", id),
    })
}

async fn approve_payout(
    State(state): State<SharedState>,
    Path(id): Path<String>,
) -> impl IntoResponse {
    let mut s = state.write().await;
    if let Some(record) = s.data.payouts.iter_mut().find(|p| p.id == id) {
        record.status = "PAID".into();
        s.log_event("pplns_auditor", "OK", format!("Pago {} aprobado por el administrador.", id));
        let _ = s.save_snapshot();
        (
            StatusCode::OK,
            Json(ApiResponse {
                ok: true,
                message: format!("Pago {} marcado como PAID", id),
            }),
        )
    } else {
        (
            StatusCode::NOT_FOUND,
            Json(ApiResponse {
                ok: false,
                message: format!("Pago {} no encontrado", id),
            }),
        )
    }
}

async fn list_agents(State(state): State<SharedState>) -> Json<serde_json::Value> {
    let s = state.read().await;
    Json(serde_json::json!({
        "rules": s.data.agents,
        "events": s.data.events
    }))
}

async fn toggle_agent(
    State(state): State<SharedState>,
    Json(req): Json<AgentToggleRequest>,
) -> impl IntoResponse {
    let mut s = state.write().await;
    if let Some(rule) = s.data.agents.iter_mut().find(|a| a.id == req.agent_id) {
        rule.enabled = req.enabled;
        if let Some(t) = req.threshold {
            rule.threshold = t;
        }
        rule.last_action = if req.enabled { "Activo".into() } else { "Pausado".into() };
        let msg = format!(
            "Agente {} {} (umbral {:.1} {}).",
            rule.name,
            if req.enabled { "ACTIVADO" } else { "PAUSADO" },
            rule.threshold,
            rule.unit
        );
        s.log_event(&req.agent_id, "INFO", msg.clone());
        let _ = s.save_snapshot();
        (StatusCode::OK, Json(ApiResponse { ok: true, message: msg }))
    } else {
        (
            StatusCode::NOT_FOUND,
            Json(ApiResponse {
                ok: false,
                message: format!("Agente {} no existe", req.agent_id),
            }),
        )
    }
}

async fn run_agent_command(
    State(state): State<SharedState>,
    Json(req): Json<AgentCommandRequest>,
) -> Json<ApiResponse> {
    let mut s = state.write().await;
    let cmd = req.command.trim().to_uppercase();
    let msg = match cmd.as_str() {
        "THERMAL_AUDIT" => {
            let hot: Vec<String> = s
                .data
                .nodes
                .values()
                .filter(|n| n.temp_celsius >= 43.0)
                .map(|n| format!("{} ({:.1}°C)", n.id, n.temp_celsius))
                .collect();
            if hot.is_empty() {
                "Auditoría térmica OK: todos los nodos bajo 43°C.".into()
            } else {
                format!("Alerta térmica en: {}", hot.join(", "))
            }
        }
        "REBALANCE" => s.rebalance_shares_summary(),
        "SAVE_SNAPSHOT" => match s.save_snapshot() {
            Ok(_) => format!("Snapshot guardado en {}.", s.snapshot_path),
            Err(e) => format!("Error al guardar snapshot: {}", e),
        },
        "THROTTLE_NODE" => {
            if let Some(target) = req.target_node {
                if let Some(n) = s.data.nodes.get_mut(&target) {
                    n.status = NodeStatus::Throttled;
                    n.power_limit_percent = 40;
                    format!("Nodo {} limitado al 40%.", target)
                } else {
                    format!("Nodo {} no encontrado.", target)
                }
            } else {
                "Falta target_node".into()
            }
        }
        _ => format!("PING_ALL completado ({} nodos registrados).", s.data.nodes.len()),
    };

    s.log_event("command_center", "SYNC", msg.clone());
    let _ = s.save_snapshot();
    Json(ApiResponse { ok: true, message: msg })
}
