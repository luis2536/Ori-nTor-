use crate::models::{AgentEvent, AgentRule, NodeStatus, PayoutRecord, PoolNode, PoolStatsResponse};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::fs;
use std::path::Path;
use std::time::{Instant, SystemTime, UNIX_EPOCH};

pub const SNAPSHOT_FILE: &str = "orion_state.json";

pub fn now_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PersistedState {
    pub pool_fee_percent: f32,
    pub total_mined_xmr: f64,
    pub next_event_id: u64,
    pub nodes: HashMap<String, PoolNode>,
    pub agents: Vec<AgentRule>,
    pub events: Vec<AgentEvent>,
    pub payouts: Vec<PayoutRecord>,
}

impl Default for PersistedState {
    fn default() -> Self {
        Self {
            pool_fee_percent: 2.0,
            total_mined_xmr: 0.00425,
            next_event_id: 1,
            nodes: HashMap::new(),
            agents: vec![
                AgentRule {
                    id: "thermal_guard".into(),
                    name: "Guardia Térmica".into(),
                    enabled: true,
                    threshold: 43.0,
                    unit: "°C".into(),
                    triggers_count: 0,
                    last_action: "Esperando lecturas".into(),
                },
                AgentRule {
                    id: "battery_guard".into(),
                    name: "Protector de Batería".into(),
                    enabled: true,
                    threshold: 15.0,
                    unit: "%".into(),
                    triggers_count: 0,
                    last_action: "Esperando lecturas".into(),
                },
                AgentRule {
                    id: "watchdog_offline".into(),
                    name: "Watchdog de Nodos".into(),
                    enabled: true,
                    threshold: 35.0,
                    unit: "s".into(),
                    triggers_count: 0,
                    last_action: "Monitoreando heartbeats".into(),
                },
                AgentRule {
                    id: "pplns_auditor".into(),
                    name: "Auditor PPLNS".into(),
                    enabled: true,
                    threshold: 2.0,
                    unit: "% fee".into(),
                    triggers_count: 0,
                    last_action: "Listo para reparto".into(),
                },
            ],
            events: Vec::new(),
            payouts: Vec::new(),
        }
    }
}

pub struct PoolState {
    pub data: PersistedState,
    pub started_at: Instant,
    pub snapshot_path: String,
}

impl PoolState {
    pub fn load_or_init(snapshot_path: String) -> Self {
        let data = if Path::new(&snapshot_path).exists() {
            fs::read_to_string(&snapshot_path)
                .ok()
                .and_then(|raw| serde_json::from_str::<PersistedState>(&raw).ok())
                .unwrap_or_default()
        } else {
            PersistedState::default()
        };

        Self {
            data,
            started_at: Instant::now(),
            snapshot_path,
        }
    }

    pub fn save_snapshot(&self) -> std::io::Result<()> {
        let tmp = format!("{}.tmp", self.snapshot_path);
        let serialized = serde_json::to_string_pretty(&self.data)
            .map_err(|e| std::io::Error::new(std::io::ErrorKind::Other, e))?;
        fs::write(&tmp, serialized)?;
        fs::rename(&tmp, &self.snapshot_path)?;
        Ok(())
    }

    pub fn log_event(&mut self, agent_id: &str, severity: &str, message: String) {
        let id = self.data.next_event_id;
        self.data.next_event_id = id + 1;
        self.data.events.insert(
            0,
            AgentEvent {
                id,
                agent_id: agent_id.to_string(),
                severity: severity.to_string(),
                message,
                timestamp_ms: now_ms(),
            },
        );
        if self.data.events.len() > 200 {
            self.data.events.truncate(200);
        }
    }

    pub fn stats(&self) -> PoolStatsResponse {
        let mut active_count = 0usize;
        let mut total_hashrate = 0u64;
        let mut total_shares = 0u64;

        for node in self.data.nodes.values() {
            if node.status != NodeStatus::Offline {
                active_count += 1;
                total_hashrate += node.hash_rate_hs;
            }
            total_shares += node.shares_accepted;
        }

        PoolStatsResponse {
            server: format!("Orion Thor Rust Core ({})", std::env::consts::ARCH),
            engine: "tokio+axum".into(),
            active_count,
            total_nodes: self.data.nodes.len(),
            total_hashrate,
            total_shares,
            total_mined: self.data.total_mined_xmr,
            pool_fee_percent: self.data.pool_fee_percent,
            uptime_secs: self.started_at.elapsed().as_secs(),
        }
    }

    pub fn rebalance_shares_summary(&self) -> String {
        let total_shares: u64 = self.data.nodes.values().map(|n| n.shares_accepted).sum();
        if total_shares == 0 {
            return "Sin shares registrados todavía".into();
        }
        let fee_factor = (100.0 - self.data.pool_fee_percent as f64).clamp(0.0, 100.0) / 100.0;
        let distributable = self.data.total_mined_xmr * fee_factor;
        format!(
            "Auditoría PPLNS: {} nodos, {} shares totales, {:.6} XMR repartibles (comisión {:.1}%).",
            self.data.nodes.len(),
            total_shares,
            distributable,
            self.data.pool_fee_percent
        )
    }
}
