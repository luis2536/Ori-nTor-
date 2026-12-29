use crate::models::NodeStatus;
use crate::state::{now_ms, PoolState};
use std::sync::Arc;
use std::time::Duration;
use tokio::sync::RwLock;
use tracing::{info, warn};

/// Runs autonomous Local-First agents on a non-blocking Tokio interval.
pub async fn spawn_autonomous_agents(state: Arc<RwLock<PoolState>>) {
    let mut interval = tokio::time::interval(Duration::from_secs(5));
    let mut cycle: u64 = 0;

    loop {
        interval.tick().await;
        cycle += 1;

        let mut guard = state.write().await;
        let now = now_ms();

        let thermal_cfg = guard.data.agents.iter().find(|a| a.id == "thermal_guard").cloned();
        let battery_cfg = guard.data.agents.iter().find(|a| a.id == "battery_guard").cloned();
        let watchdog_cfg = guard.data.agents.iter().find(|a| a.id == "watchdog_offline").cloned();

        let mut dirty = false;
        let mut thermal_hits = 0u64;
        let mut battery_hits = 0u64;
        let mut offline_hits = 0u64;

        let node_ids: Vec<String> = guard.data.nodes.keys().cloned().collect();
        for id in node_ids {
            let mut action_log: Option<(&str, &str, String)> = None;

            if let Some(node) = guard.data.nodes.get_mut(&id) {
                // 1. Watchdog Offline Agent
                if let Some(ref cfg) = watchdog_cfg {
                    if cfg.enabled && node.status != NodeStatus::Offline {
                        let stale_ms = (cfg.threshold.max(10.0) * 1000.0) as u64;
                        if node.last_seen_ms > 0 && now.saturating_sub(node.last_seen_ms) > stale_ms {
                            node.status = NodeStatus::Offline;
                            node.hash_rate_hs = 0;
                            offline_hits += 1;
                            dirty = true;
                            action_log = Some((
                                "watchdog_offline",
                                "WARN",
                                format!("Nodo {} sin heartbeat por >{:.0}s — marcado OFFLINE.", node.id, cfg.threshold),
                            ));
                        }
                    }
                }

                // 2. Thermal Guard Agent
                if action_log.is_none() && node.status == NodeStatus::Online {
                    if let Some(ref cfg) = thermal_cfg {
                        if cfg.enabled && node.temp_celsius >= cfg.threshold {
                            node.status = NodeStatus::Throttled;
                            node.power_limit_percent = node.power_limit_percent.min(45);
                            thermal_hits += 1;
                            dirty = true;
                            action_log = Some((
                                "thermal_guard",
                                "ALERT",
                                format!("Freno térmico en {}: {:.1}°C >= {:.0}°C (límite {}%).", node.id, node.temp_celsius, cfg.threshold, node.power_limit_percent),
                            ));
                        }
                    }
                }

                // 3. Battery Guard Agent
                if action_log.is_none() && node.status == NodeStatus::Online {
                    if let Some(ref cfg) = battery_cfg {
                        if cfg.enabled && node.battery_percent > 0 && (node.battery_percent as f32) <= cfg.threshold {
                            node.status = NodeStatus::Throttled;
                            node.power_limit_percent = node.power_limit_percent.min(35);
                            battery_hits += 1;
                            dirty = true;
                            action_log = Some((
                                "battery_guard",
                                "WARN",
                                format!("Ahorro de batería en {}: {}% <= {:.0}%.", node.id, node.battery_percent, cfg.threshold),
                            ));
                        }
                    }
                }
            }

            if let Some((agent, sev, msg)) = action_log {
                warn!("[{}] {}", agent, msg);
                guard.log_event(agent, sev, msg);
            }
        }

        for rule in &mut guard.data.agents {
            match rule.id.as_str() {
                "thermal_guard" if thermal_hits > 0 => {
                    rule.triggers_count += thermal_hits;
                    rule.last_action = format!("Limitó {} nodo(s)", thermal_hits);
                }
                "battery_guard" if battery_hits > 0 => {
                    rule.triggers_count += battery_hits;
                    rule.last_action = format!("Protegió {} nodo(s)", battery_hits);
                }
                "watchdog_offline" if offline_hits > 0 => {
                    rule.triggers_count += offline_hits;
                    rule.last_action = format!("Detectó {} offline", offline_hits);
                }
                _ => {}
            }
        }

        // Persist snapshot periodically or on state transitions
        if dirty || cycle % 12 == 0 {
            if let Err(err) = guard.save_snapshot() {
                warn!("No se pudo guardar snapshot local: {}", err);
            } else if dirty {
                info!("Snapshot local actualizado tras intervención de agentes.");
            }
        }
    }
}
