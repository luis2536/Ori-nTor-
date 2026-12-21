package com.example.utils

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.roundToInt

/**
 * Reads genuine device hardware telemetry using standard Android system APIs.
 */
data class DeviceSnapshot(
    val batteryPercent: Int,
    val batteryTempCelsius: Float,
    val isCharging: Boolean,
    val ramUsedPercent: Float,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val cpuCores: Int
)

object DeviceTelemetry {

    fun capture(context: Context): DeviceSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) {
            ((level / scale.toFloat()) * 100f).roundToInt()
        } else {
            100
        }
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val tempC = rawTemp / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager?.getMemoryInfo(memInfo)

        val totalGb = (memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat().coerceAtLeast(1f)
        val availGb = (memInfo.availMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
        val usedGb = (totalGb - availGb).coerceAtLeast(0f)
        val usedPct = ((usedGb / totalGb) * 100f).coerceIn(0f, 100f)

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        return DeviceSnapshot(
            batteryPercent = batteryPct,
            batteryTempCelsius = tempC,
            isCharging = isCharging,
            ramUsedPercent = usedPct,
            ramUsedGb = usedGb,
            ramTotalGb = totalGb,
            cpuCores = cores
        )
    }
}
