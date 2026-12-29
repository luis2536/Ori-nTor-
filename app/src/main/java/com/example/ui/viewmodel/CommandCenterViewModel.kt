package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agents.LocalAgentOrchestrator
import com.example.data.OrionRepository
import com.example.data.local.*
import com.example.model.Session
import com.example.network.RustHealthInfo
import com.example.network.TailscalePoolClient
import com.example.security.SecurityManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface RustConnectionState {
    data object Idle : RustConnectionState
    data object Checking : RustConnectionState
    data class Online(val info: RustHealthInfo) : RustConnectionState
    data class LocalFallback(val reason: String) : RustConnectionState
}

class CommandCenterViewModel(application: Application) : AndroidViewModel(application) {
    private val db = OrionDatabase.getInstance(application)
    private val dao = db.orionDao()
    private val repository = OrionRepository(dao)
    private val security = SecurityManager(application)
    private val orchestrator = LocalAgentOrchestrator(application, dao, repository)

    private val _endpoint = MutableStateFlow(security.getTailscaleEndpoint())
    val endpoint: StateFlow<String> = _endpoint.asStateFlow()

    private val _rustState = MutableStateFlow<RustConnectionState>(RustConnectionState.Idle)
    val rustState: StateFlow<RustConnectionState> = _rustState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val nodes: StateFlow<List<PoolNodeEntity>> = repository.nodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agentRules: StateFlow<List<AgentRuleEntity>> = repository.agentRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agentEvents: StateFlow<List<AgentEventEntity>> = repository.agentEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payouts: StateFlow<List<PayoutLedgerEntity>> = repository.payouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val s = Session.state.value
            repository.ensureSeeded(
                workerId = s.workerId.ifBlank { security.getWorkerId().ifBlank { "MI_NODO" } },
                endpoint = _endpoint.value,
                wallet = s.walletAddress.ifBlank { security.getWalletAddress() }
            )
        }
    }

    fun updateEndpointDraft(value: String) {
        _endpoint.value = value
    }

    fun saveAndSyncRustServer(rawEndpoint: String = _endpoint.value) {
        viewModelScope.launch {
            val normalized = TailscalePoolClient.normalizeBaseUrl(rawEndpoint)
            if (!TailscalePoolClient.isValidEndpoint(normalized)) {
                _rustState.value = RustConnectionState.LocalFallback("URL o IP Tailscale inválida")
                _statusBanner.value = "Dirección inválida. Usa formato http://100.x.y.z:8080"
                return@launch
            }
            _endpoint.value = normalized
            security.saveTailscaleEndpoint(normalized)
            Session.update { it.copy(tailscaleEndpoint = normalized) }

            _rustState.value = RustConnectionState.Checking
            _isBusy.value = true
            val res = repository.syncWithRustServer(normalized)
            _isBusy.value = false

            res.onSuccess { info ->
                _rustState.value = RustConnectionState.Online(info)
                _statusBanner.value = "Rust Core conectado (${info.latencyMs} ms · ${info.arch})"
            }.onFailure { err ->
                _rustState.value = RustConnectionState.LocalFallback(err.localizedMessage ?: "Sin respuesta")
                _statusBanner.value = "Modo Local-First activo (Room SQLite). Servidor Rust offline."
            }
        }
    }

    fun addOrUpdateNode(
        id: String,
        label: String,
        tailscaleIp: String,
        region: String,
        wallet: String,
        powerLimit: Int
    ) {
        val cleanId = id.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "_")
        if (cleanId.isBlank()) {
            _statusBanner.value = "El ID del nodo no puede estar vacío."
            return
        }
        viewModelScope.launch {
            val shortWallet = if (wallet.length > 10) "${wallet.take(4)}...${wallet.takeLast(4)}" else wallet.ifBlank { "Local" }
            val entity = PoolNodeEntity(
                id = cleanId,
                label = label.trim().ifBlank { cleanId },
                tailscaleIp = tailscaleIp.trim().ifBlank { "100.64.0.x" },
                status = "ONLINE",
                hashRateHs = 0,
                sharesAccepted = 0,
                batteryPercent = 100,
                tempCelsius = 34,
                powerLimitPercent = powerLimit.coerceIn(10, 100),
                walletShort = shortWallet,
                region = region.trim().ifBlank { "LATAM" },
                termsAccepted = true,
                isLocal = false,
                lastSeenMs = System.currentTimeMillis()
            )
            val synced = repository.upsertNode(entity, _endpoint.value)
            _statusBanner.value = if (synced) {
                "Nodo $cleanId guardado en Room y sincronizado con Rust Core."
            } else {
                "Nodo $cleanId guardado en Room local (se sincronizará al conectar Rust)."
            }
        }
    }

    fun toggleNodeThrottle(node: PoolNodeEntity) {
        viewModelScope.launch {
            val nextStatus = if (node.status == "THROTTLED") "ONLINE" else "THROTTLED"
            val nextPower = if (nextStatus == "THROTTLED") 40 else 75
            val nextHash = if (nextStatus == "THROTTLED") (node.hashRateHs * 0.6).toInt() else (node.hashRateHs * 1.35).toInt().coerceAtLeast(node.hashRateHs)
            repository.toggleNodeControl(node, nextStatus, nextPower, nextHash)
            _statusBanner.value = "${node.id}: $nextStatus ($nextPower%)"
        }
    }

    fun toggleNodePower(node: PoolNodeEntity) {
        viewModelScope.launch {
            val nextStatus = if (node.status == "OFFLINE") "ONLINE" else "OFFLINE"
            val nextHash = if (nextStatus == "OFFLINE") 0 else node.hashRateHs.coerceAtLeast(280)
            repository.toggleNodeControl(node, nextStatus, node.powerLimitPercent, nextHash)
            _statusBanner.value = "${node.id}: $nextStatus"
        }
    }

    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            val remoteOk = repository.deleteNode(nodeId, _endpoint.value)
            _statusBanner.value = if (remoteOk) "Nodo $nodeId eliminado (local y Rust)." else "Nodo $nodeId eliminado de Room local."
        }
    }

    fun updateAgentRule(rule: AgentRuleEntity) {
        viewModelScope.launch {
            repository.updateAgentRule(rule)
        }
    }

    fun dispatchCommand(command: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val msg = orchestrator.dispatchCommand(command, _endpoint.value, security.getPoolFeePercent())
            _isBusy.value = false
            _statusBanner.value = msg
        }
    }

    fun clearEvents() {
        viewModelScope.launch {
            repository.clearEvents()
            _statusBanner.value = "Registro local limpiado."
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
