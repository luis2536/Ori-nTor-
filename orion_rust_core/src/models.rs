use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "UPPERCASE")]
pub enum NodeStatus {
    Online,
    Throttled,
    Offline,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PoolNode {
    pub id: String,
    pub label: String,
    pub tailscale_ip: String,
    pub status: NodeStatus,
    pub hash_rate_hs: u64,
    pub shares_accepted: u64,
    pub battery_percent: u8,
    pub temp_celsius: f32,
    pub power_limit_percent: u8,
    pub wallet: String,
    pub region: String,
    pub terms_accepted: bool,
    pub last_seen_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TelemetryPacket {
    #[serde(rename = "minerId")]
    pub miner_id: String,
    pub hashrate: u64,
    #[serde(rename = "newShares", default)]
    pub new_shares: u64,
    pub temp: f32,
    pub battery: u8,
    #[serde(default)]
    pub wallet: String,
    #[serde(rename = "termsAccepted", default)]
    pub terms_accepted: bool,
    #[serde(rename = "powerLimit", default = "default_power_limit")]
    pub power_limit: u8,
    #[serde(default)]
    pub timestamp: u64,
    #[serde(default)]
    pub region: Option<String>,
}

fn default_power_limit() -> u8 {
    70
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AgentRule {
    pub id: String,
    pub name: String,
    pub enabled: bool,
    pub threshold: f32,
    pub unit: String,
    pub triggers_count: u64,
    pub last_action: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AgentEvent {
    pub id: u64,
    pub agent_id: String,
    pub severity: String,
    pub message: String,
    pub timestamp_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PayoutRecord {
    pub id: String,
    pub worker_id: String,
    pub destination_wallet: String,
    pub amount_xmr: f64,
    pub share_percent: f64,
    pub status: String,
    pub created_at_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PayoutRequest {
    pub worker_id: String,
    pub wallet: String,
    pub amount_xmr: f64,
    pub share_percent: f64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AgentToggleRequest {
    pub agent_id: String,
    pub enabled: bool,
    pub threshold: Option<f32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AgentCommandRequest {
    pub command: String,
    pub target_node: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ApiResponse {
    pub ok: bool,
    pub message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RustHealthResponse {
    pub ok: bool,
    pub engine: String,
    pub version: String,
    pub arch: String,
    pub os: String,
    pub uptime_secs: u64,
    pub active_nodes: usize,
    pub total_nodes: usize,
    pub active_agents: usize,
    pub snapshot_path: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PoolStatsResponse {
    pub server: String,
    pub engine: String,
    #[serde(rename = "activeCount")]
    pub active_count: usize,
    #[serde(rename = "totalNodes")]
    pub total_nodes: usize,
    #[serde(rename = "totalHashrate")]
    pub total_hashrate: u64,
    #[serde(rename = "totalShares")]
    pub total_shares: u64,
    #[serde(rename = "totalMined")]
    pub total_mined: f64,
    pub pool_fee_percent: f32,
    pub uptime_secs: u64,
}
