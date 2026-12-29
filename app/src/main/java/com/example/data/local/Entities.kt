package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pool_nodes")
data class PoolNodeEntity(
    @PrimaryKey val id: String,
    val label: String,
    val tailscaleIp: String,
    val status: String, // ONLINE, THROTTLED, OFFLINE
    val hashRateHs: Int,
    val sharesAccepted: Int,
    val batteryPercent: Int,
    val tempCelsius: Int,
    val powerLimitPercent: Int,
    val walletShort: String,
    val region: String,
    val termsAccepted: Boolean,
    val isLocal: Boolean,
    val lastSeenMs: Long
)

@Entity(tableName = "agent_rules")
data class AgentRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean,
    val thresholdValue: Float,
    val thresholdUnit: String,
    val minThreshold: Float,
    val maxThreshold: Float,
    val lastStatus: String,
    val lastRunAtMs: Long,
    val triggersCount: Int
)

@Entity(tableName = "agent_events")
data class AgentEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val agentId: String,
    val severity: String, // INFO, SYNC, WARN, ALERT, OK
    val message: String,
    val timestampMs: Long
)

@Entity(tableName = "payout_ledger")
data class PayoutLedgerEntity(
    @PrimaryKey val id: String,
    val dateLabel: String,
    val amountXmr: Double,
    val sharePercent: Double,
    val txHashShort: String,
    val status: String, // PAID, PENDING, PROCESSING
    val destinationWallet: String,
    val createdAtMs: Long
)
