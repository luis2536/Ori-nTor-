package com.example.data

import com.example.data.local.*
import com.example.network.RustHealthInfo
import com.example.network.RustPoolApiClient
import kotlinx.coroutines.flow.Flow

/**
 * Local-First Repository wrapping Room DAOs and optional Tailscale/Rust API sync.
 * Every mutation commits locally to Room first so the app remains 100% functional offline.
 */
class OrionRepository(private val dao: OrionDao) {

    val nodes: Flow<List<PoolNodeEntity>> = dao.observeNodes()
    val nodeCount: Flow<Int> = dao.observeNodeCount()
    val agentRules: Flow<List<AgentRuleEntity>> = dao.observeAgentRules()
    val activeAgentCount: Flow<Int> = dao.observeActiveAgentCount()
    val agentEvents: Flow<List<AgentEventEntity>> = dao.observeAgentEvents()
    val payouts: Flow<List<PayoutLedgerEntity>> = dao.observePayouts()

    suspend fun ensureSeeded(workerId: String, endpoint: String, wallet: String) {
        if (dao.getAgentRulesSnapshot().isEmpty()) {
            val now = System.currentTimeMillis()
            dao.upsertAgentRules(
                listOf(
                    AgentRuleEntity(
                        id = "thermal_guard",
                        name = "Guardia Térmica",
                        description = "Limita la potencia automáticamente si el nodo alcanza el umbral de temperatura.",
                        enabled = true,
                        thresholdValue = 43f,
                        thresholdUnit = "°C",
                        minThreshold = 36f,
                        maxThreshold = 52f,
                        lastStatus = "Listo",
                        lastRunAtMs = now,
                        triggersCount = 0
                    ),
                    AgentRuleEntity(
                        id = "battery_guard",
                        name = "Protector de Batería",
                        description = "Aplica modo ahorro si la batería cae bajo el mínimo sin cargador conectado.",
                        enabled = true,
                        thresholdValue = 15f,
                        thresholdUnit = "%",
                        minThreshold = 10f,
                        maxThreshold = 40f,
                        lastStatus = "Listo",
                        lastRunAtMs = now,
                        triggersCount = 0
                    ),
                    AgentRuleEntity(
                        id = "tailscale_sync",
                        name = "Sincronizador Tailscale/Rust",
                        description = "Consulta el servidor orion-thor-core y sincroniza nodos/pagos sobre la red privada.",
                        enabled = true,
                        thresholdValue = 15f,
                        thresholdUnit = "s",
                        minThreshold = 5f,
                        maxThreshold = 60f,
                        lastStatus = "En espera",
                        lastRunAtMs = now,
                        triggersCount = 0
                    ),
                    AgentRuleEntity(
                        id = "pplns_auditor",
                        name = "Auditor PPLNS Local",
                        description = "Verifica shares, comisión de pool y balance proporcional en la base Room local.",
                        enabled = true,
                        thresholdValue = 2f,
                        thresholdUnit = "% fee",
                        minThreshold = 0f,
                        maxThreshold = 15f,
                        lastStatus = "Listo",
                        lastRunAtMs = now,
                        triggersCount = 0
                    )
                )
            )
            dao.insertEvent(
                AgentEventEntity(
                    agentId = "local_db",
                    severity = "OK",
                    message = "Base Local-First Room inicializada con 4 agentes autónomos.",
                    timestampMs = now
                )
            )
        }

        if (dao.getNodesSnapshot().isEmpty()) {
            val now = System.currentTimeMillis()
            val shortWallet = if (wallet.length > 10) "${wallet.take(4)}...${wallet.takeLast(4)}" else wallet.ifBlank { "Local" }
            dao.upsertNodes(
                listOf(
                    PoolNodeEntity(
                        id = workerId.ifBlank { "MI_NODO" },
                        label = "Este Dispositivo",
                        tailscaleIp = "Local/VPN",
                        status = "OFFLINE",
                        hashRateHs = 0,
                        sharesAccepted = 0,
                        batteryPercent = 100,
                        tempCelsius = 32,
                        powerLimitPercent = 70,
                        walletShort = shortWallet,
                        region = "LOCAL",
                        termsAccepted = true,
                        isLocal = true,
                        lastSeenMs = now
                    ),
                    PoolNodeEntity(
                        id = "CANAIMA_RUST_01",
                        label = "Servidor Canaima (Rust)",
                        tailscaleIp = endpoint.removePrefix("http://").removePrefix("https://").substringBefore(":").ifBlank { "100.64.0.10" },
                        status = "ONLINE",
                        hashRateHs = 640,
                        sharesAccepted = 68,
                        batteryPercent = 100,
                        tempCelsius = 38,
                        powerLimitPercent = 80,
                        walletShort = "Pool Core",
                        region = "VE-CENTRAL",
                        termsAccepted = true,
                        isLocal = false,
                        lastSeenMs = now
                    )
                )
            )
        }
    }

    suspend fun upsertNode(node: PoolNodeEntity, endpoint: String): Boolean {
        dao.upsertNode(node)
        dao.insertEvent(
            AgentEventEntity(
                agentId = "nodes",
                severity = "INFO",
                message = "Nodo ${node.id} guardado en Room local (${node.tailscaleIp}).",
                timestampMs = System.currentTimeMillis()
            )
        )
        return RustPoolApiClient.upsertRemoteNode(endpoint, node).isSuccess
    }

    suspend fun toggleNodeControl(node: PoolNodeEntity, newStatus: String, newPower: Int, newHash: Int) {
        dao.updateNodeControl(node.id, newStatus, newPower, newHash, System.currentTimeMillis())
        dao.insertEvent(
            AgentEventEntity(
                agentId = "control",
                severity = if (newStatus == "OFFLINE") "WARN" else "SYNC",
                message = "Nodo ${node.id} -> $newStatus ($newPower%).",
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNode(nodeId: String, endpoint: String): Boolean {
        dao.deleteNodeById(nodeId)
        dao.insertEvent(
            AgentEventEntity(
                agentId = "nodes",
                severity = "WARN",
                message = "Nodo $nodeId eliminado del registro local.",
                timestampMs = System.currentTimeMillis()
            )
        )
        return RustPoolApiClient.deleteRemoteNode(endpoint, nodeId).isSuccess
    }

    suspend fun updateAgentRule(rule: AgentRuleEntity) {
        dao.updateAgentRule(rule)
        dao.insertEvent(
            AgentEventEntity(
                agentId = rule.id,
                severity = "INFO",
                message = "${rule.name}: ${if (rule.enabled) "ACTIVO" else "PAUSADO"} (umbral ${rule.thresholdValue.toInt()} ${rule.thresholdUnit}).",
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun logEvent(agentId: String, severity: String, message: String) {
        dao.insertEvent(
            AgentEventEntity(
                agentId = agentId,
                severity = severity,
                message = message,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearEvents() {
        dao.clearEvents()
        logEvent("command_center", "INFO", "Registro de eventos limpiado por el usuario.")
    }

    suspend fun syncWithRustServer(endpoint: String): Result<RustHealthInfo> {
        val healthRes = RustPoolApiClient.fetchHealth(endpoint)
        healthRes.onSuccess { info ->
            dao.insertEvent(
                AgentEventEntity(
                    agentId = "tailscale_sync",
                    severity = "OK",
                    message = "Conectado a ${info.engine} v${info.version} (${info.arch}) · ${info.latencyMs} ms.",
                    timestampMs = System.currentTimeMillis()
                )
            )
            RustPoolApiClient.fetchRemoteNodes(endpoint).onSuccess { remoteNodes ->
                if (remoteNodes.isNotEmpty()) dao.upsertNodes(remoteNodes)
            }
            RustPoolApiClient.fetchRemotePayouts(endpoint).onSuccess { remotePayouts ->
                if (remotePayouts.isNotEmpty()) dao.upsertPayouts(remotePayouts)
            }
        }.onFailure { err ->
            dao.insertEvent(
                AgentEventEntity(
                    agentId = "tailscale_sync",
                    severity = "WARN",
                    message = "Modo Local-First activo (Rust offline: ${err.localizedMessage ?: "sin respuesta"}).",
                    timestampMs = System.currentTimeMillis()
                )
            )
        }
        return healthRes
    }

    suspend fun approvePayoutLocal(id: String) {
        dao.updatePayoutStatus(id, "PAID")
        logEvent("pplns_auditor", "OK", "Pago $id marcado como PAID en ledger local.")
    }
}
