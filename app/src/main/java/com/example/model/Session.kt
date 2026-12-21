package com.example.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared reactive domain models for Orion Thor cooperative mining ecosystem.
 */
data class PoolNode(
    val id: String,
    val tailscaleIp: String,
    val status: NodeStatus,
    val hashRateHs: Int,
    val sharesAccepted: Int,
    val batteryPercent: Int,
    val tempCelsius: Int,
    val walletShort: String,
    val region: String,
    val termsAccepted: Boolean = true,
    val powerLimitPercent: Int = 70,
    val lastSeenLabel: String = "Ahora"
)

enum class NodeStatus {
    ONLINE, THROTTLED, OFFLINE
}

data class PayoutRecord(
    val id: String,
    val dateLabel: String,
    val amountXmr: Double,
    val sharePercent: Double,
    val txHashShort: String,
    val status: PayoutStatus,
    val destinationWallet: String
)

enum class PayoutStatus {
    PAID, PENDING, PROCESSING
}

data class PoolLogEntry(
    val id: Long,
    val time: String,
    val tag: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO
)

enum class LogLevel {
    INFO, SYNC, WARN, ERROR
}

sealed interface ServerSyncState {
    data object Idle : ServerSyncState
    data object Checking : ServerSyncState
    data class Connected(
        val latencyMs: Long,
        val serverName: String,
        val remoteActiveCount: Int,
        val remoteTotalHashrate: Int,
        val remoteTotalMinedXmr: Double
    ) : ServerSyncState
    data class Unreachable(val reason: String) : ServerSyncState
}

/**
 * In-memory reactive session state synchronized with SecurityManager.
 */
data class OrionSessionState(
    val isAdmin: Boolean = false,
    val isAuthenticated: Boolean = false,
    val termsAccepted: Boolean = false,
    val workerId: String = "NODO_MINERO_01",
    val tailscaleEndpoint: String = "http://100.64.0.10:8080",
    val walletAddress: String = ""
)

object Session {
    private val _state = MutableStateFlow(OrionSessionState())
    val state: StateFlow<OrionSessionState> = _state.asStateFlow()

    var isAdmin: Boolean
        get() = _state.value.isAdmin
        set(value) {
            _state.value = _state.value.copy(isAdmin = value)
        }

    var currentKey: String
        get() = _state.value.workerId
        set(value) {
            _state.value = _state.value.copy(workerId = value)
        }

    fun update(transform: (OrionSessionState) -> OrionSessionState) {
        _state.value = transform(_state.value)
    }

    fun logout() {
        val current = _state.value
        _state.value = OrionSessionState(
            isAdmin = false,
            isAuthenticated = false,
            termsAccepted = current.termsAccepted,
            workerId = current.workerId,
            tailscaleEndpoint = current.tailscaleEndpoint,
            walletAddress = current.walletAddress
        )
    }
}
