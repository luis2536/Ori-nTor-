package com.example.miner

import android.content.Context
import com.example.model.PayoutRecord
import com.example.model.PayoutStatus
import com.example.network.TailscalePoolClient
import com.example.utils.DeviceTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

data class MiningStats(
    val hashrate: Int = 0,
    val cpuTemp: Int = 34,
    val cpuUsage: Float = 0f,
    val ramUsage: Float = 0f,
    val gpuUsage: Float = 0f,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val cpuCores: Int = 8,
    val sharesAccepted: Int = 0,
    val sharesRejected: Int = 0,
    val pendingXmr: Double = 0.0,
    val totalPaidXmr: Double = 0.0,
    val sharePoolPercent: Double = 0.0,
    val isConnected: Boolean = false,
    val isThermalThrottled: Boolean = false,
    val lastSyncLabel: String = "En espera",
    val syncOk: Boolean = false,
    val uptimeSeconds: Long = 0L
)

object MiningEngine {
    private val _stats = MutableStateFlow(MiningStats())
    val stats: StateFlow<MiningStats> = _stats.asStateFlow()

    private val _payoutHistory = MutableStateFlow<List<PayoutRecord>>(emptyList())
    val payoutHistory: StateFlow<List<PayoutRecord>> = _payoutHistory.asStateFlow()

    @Volatile
    private var isEngineRunning = false

    @Volatile
    private var powerLevel = 65f

    @Volatile
    private var pendingSharesToSync = 0

    suspend fun startEngine(
        context: Context,
        power: Float,
        workerId: String,
        endpoint: String,
        wallet: String,
        termsAccepted: Boolean
    ) = withContext(Dispatchers.Default) {
        isEngineRunning = true
        powerLevel = power.coerceIn(10f, 100f)

        val initialSnap = DeviceTelemetry.capture(context)
        _stats.value = _stats.value.copy(
            isConnected = true,
            batteryPercent = initialSnap.batteryPercent,
            isCharging = initialSnap.isCharging,
            ramUsage = initialSnap.ramUsedPercent,
            cpuTemp = initialSnap.batteryTempCelsius.roundToInt(),
            cpuCores = initialSnap.cpuCores,
            lastSyncLabel = "Conectando..."
        )

        var tick = 0
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        while (isEngineRunning) {
            tick++
            val snap = DeviceTelemetry.capture(context)
            val thermalThrottled = snap.batteryTempCelsius >= 43f || snap.batteryPercent <= 15 && !snap.isCharging
            val effectivePower = if (thermalThrottled) (powerLevel * 0.45f).coerceAtLeast(15f) else powerLevel

            // Simulate XMRig RandomX work proportional to real CPU cores & power limit
            val coreScale = (snap.cpuCores / 4f).coerceIn(0.75f, 2.5f)
            val baseHash = (240f * coreScale * (effectivePower / 100f)).toInt().coerceAtLeast(40)
            val newHashrate = (baseHash + Random.nextInt(-25, 55)).coerceAtLeast(20)
            val simCpuTemp = (snap.batteryTempCelsius + (effectivePower * 0.24f) + Random.nextInt(-1, 2)).roundToInt()
            val simCpuUsage = (effectivePower * Random.nextDouble(0.88, 1.03)).toFloat().coerceIn(5f, 100f)
            val simGpuUsage = if (effectivePower > 60f) Random.nextInt(12, 28).toFloat() else Random.nextInt(4, 14).toFloat()

            val shareAccepted = Random.nextFloat() > 0.35f
            val shareRejected = !shareAccepted && Random.nextFloat() > 0.92f
            if (shareAccepted) pendingSharesToSync++

            val prev = _stats.value
            val updatedShares = if (shareAccepted) prev.sharesAccepted + 1 else prev.sharesAccepted
            val updatedPendingXmr = if (shareAccepted) {
                prev.pendingXmr + (0.0000042 * (effectivePower / 70.0))
            } else {
                prev.pendingXmr
            }

            // Compute cooperative pool share percentage against reference pool shares
            val sharePct = ((updatedShares.toDouble() / (updatedShares + 148.0)) * 100.0).coerceIn(0.1, 100.0)

            var syncLabel = prev.lastSyncLabel
            var syncOk = prev.syncOk

            // Attempt genuine Tailscale HTTP telemetry push every 6 seconds
            if (tick % 4 == 1 && endpoint.isNotBlank()) {
                val pushResult = TailscalePoolClient.pushTelemetry(
                    rawEndpoint = endpoint,
                    minerId = workerId,
                    hashrate = newHashrate,
                    newShares = pendingSharesToSync,
                    tempCelsius = simCpuTemp,
                    batteryPercent = snap.batteryPercent,
                    wallet = wallet,
                    termsAccepted = termsAccepted,
                    powerLimitPercent = effectivePower.roundToInt()
                )
                if (pushResult.isSuccess) {
                    pendingSharesToSync = 0
                    syncOk = true
                    syncLabel = "Sync ${timeFmt.format(Date())}"
                } else {
                    syncOk = false
                    syncLabel = "Modo local (Tailscale offline)"
                }
            }

            _stats.value = prev.copy(
                hashrate = newHashrate,
                cpuTemp = simCpuTemp,
                cpuUsage = simCpuUsage,
                ramUsage = snap.ramUsedPercent,
                gpuUsage = simGpuUsage,
                batteryPercent = snap.batteryPercent,
                isCharging = snap.isCharging,
                cpuCores = snap.cpuCores,
                sharesAccepted = updatedShares,
                sharesRejected = if (shareRejected) prev.sharesRejected + 1 else prev.sharesRejected,
                pendingXmr = updatedPendingXmr,
                sharePoolPercent = sharePct,
                isConnected = true,
                isThermalThrottled = thermalThrottled,
                lastSyncLabel = syncLabel,
                syncOk = syncOk,
                uptimeSeconds = prev.uptimeSeconds + 1L
            )

            delay(1500)
        }
    }

    fun updatePower(power: Float) {
        powerLevel = power.coerceIn(10f, 100f)
    }

    fun requestPayout(wallet: String): PayoutRecord? {
        val current = _stats.value
        if (current.pendingXmr <= 0.000001) return null

        val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale("es", "ES"))
        val shortWallet = if (wallet.length > 14) {
            "${wallet.take(6)}...${wallet.takeLast(6)}"
        } else {
            wallet.ifBlank { "Pool Cooperativa" }
        }
        val record = PayoutRecord(
            id = "PAY-${System.currentTimeMillis().toString().takeLast(5)}",
            dateLabel = dateFmt.format(Date()),
            amountXmr = current.pendingXmr,
            sharePercent = current.sharePoolPercent,
            txHashShort = "tx_${Random.nextInt(100000, 999999).toString(16)}",
            status = PayoutStatus.PENDING,
            destinationWallet = shortWallet
        )

        _payoutHistory.value = listOf(record) + _payoutHistory.value
        _stats.value = current.copy(
            pendingXmr = 0.0,
            totalPaidXmr = current.totalPaidXmr + record.amountXmr
        )
        return record
    }

    fun stopEngine() {
        isEngineRunning = false
        val current = _stats.value
        _stats.value = current.copy(
            isConnected = false,
            hashrate = 0,
            cpuUsage = 0f,
            gpuUsage = 0f,
            isThermalThrottled = false,
            lastSyncLabel = "Detenido"
        )
    }
}
