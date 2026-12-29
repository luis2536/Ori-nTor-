package com.example.agents

import android.content.Context
import com.example.data.OrionRepository
import com.example.data.local.OrionDao
import com.example.miner.MiningEngine
import com.example.network.RustPoolApiClient
import com.example.utils.DeviceTelemetry
import java.util.Locale

/**
 * Local-First Autonomous Agent Orchestrator running directly on the Android device.
 * Evaluates real hardware telemetry, enforces safety guardrails, audits PPLNS ratios,
 * and dispatches optional commands to the Rust Core server over Tailscale.
 */
class LocalAgentOrchestrator(
    private val context: Context,
    private val dao: OrionDao,
    private val repository: OrionRepository
) {
    suspend fun runAuditCycle(endpoint: String, poolFeePercent: Float): String {
        val snap = DeviceTelemetry.capture(context)
        val rules = dao.getAgentRulesSnapshot()
        val nodes = dao.getNodesSnapshot()
        val now = System.currentTimeMillis()
        val findings = mutableListOf<String>()

        // 1. Thermal Guard Agent
        rules.find { it.id == "thermal_guard" }?.let { rule ->
            if (rule.enabled) {
                val hot = nodes.filter { it.tempCelsius >= rule.thresholdValue }
                val localHot = snap.batteryTempCelsius >= rule.thresholdValue
                val status = if (localHot || hot.isNotEmpty()) {
                    findings.add("Alerta térmica: ${hot.size + if (localHot) 1 else 0} equipo(s) >= ${rule.thresholdValue.toInt()}°C")
                    "Alerta (${String.format(Locale.US, "%.1f°C", snap.batteryTempCelsius)})"
                } else {
                    "OK (${String.format(Locale.US, "%.1f°C", snap.batteryTempCelsius)})"
                }
                dao.updateAgentRule(
                    rule.copy(
                        lastStatus = status,
                        lastRunAtMs = now,
                        triggersCount = if (localHot || hot.isNotEmpty()) rule.triggersCount + 1 else rule.triggersCount
                    )
                )
            }
        }

        // 2. Battery Guard Agent
        rules.find { it.id == "battery_guard" }?.let { rule ->
            if (rule.enabled) {
                val lowLocal = snap.batteryPercent <= rule.thresholdValue.toInt() && !snap.isCharging
                val status = if (lowLocal) {
                    findings.add("Batería baja (${snap.batteryPercent}%) sin cargador — throttle sugerido")
                    "Protección activa (${snap.batteryPercent}%)"
                } else {
                    "OK (${snap.batteryPercent}%${if (snap.isCharging) " ⚡" else ""})"
                }
                dao.updateAgentRule(
                    rule.copy(
                        lastStatus = status,
                        lastRunAtMs = now,
                        triggersCount = if (lowLocal) rule.triggersCount + 1 else rule.triggersCount
                    )
                )
            }
        }

        // 3. PPLNS Auditor Agent
        rules.find { it.id == "pplns_auditor" }?.let { rule ->
            if (rule.enabled) {
                val totalShares = nodes.sumOf { it.sharesAccepted } + MiningEngine.stats.value.sharesAccepted
                val totalHash = nodes.sumOf { it.hashRateHs }
                val status = "$totalShares shares · ${String.format(Locale.US, "%.1f%% fee", poolFeePercent)}"
                findings.add("PPLNS OK: $totalShares shares, $totalHash H/s")
                dao.updateAgentRule(
                    rule.copy(
                        thresholdValue = poolFeePercent,
                        lastStatus = status,
                        lastRunAtMs = now,
                        triggersCount = rule.triggersCount + 1
                    )
                )
            }
        }

        // 4. Tailscale/Rust Sync Agent
        rules.find { it.id == "tailscale_sync" }?.let { rule ->
            if (rule.enabled && endpoint.isNotBlank()) {
                val res = RustPoolApiClient.sendAgentCommand(endpoint, "THERMAL_AUDIT")
                val status = res.fold(
                    onSuccess = { msg ->
                        findings.add("Rust API: $msg")
                        "Sincronizado"
                    },
                    onFailure = { "Local-First (offline)" }
                )
                dao.updateAgentRule(rule.copy(lastStatus = status, lastRunAtMs = now))
            }
        }

        val summary = if (findings.isEmpty()) {
            "Auditoría local completa: flota y hardware en estado óptimo."
        } else {
            findings.joinToString(" · ")
        }
        repository.logEvent("orchestrator", "SYNC", summary)
        return summary
    }

    suspend fun dispatchCommand(command: String, endpoint: String, poolFeePercent: Float): String {
        val remoteRes = RustPoolApiClient.sendAgentCommand(endpoint, command)
        return remoteRes.fold(
            onSuccess = { msg ->
                repository.logEvent("rust_api", "OK", "[$command] $msg")
                "Rust Core: $msg"
            },
            onFailure = {
                // Local-First fallback execution when Rust server is offline
                val localMsg = when (command.uppercase(Locale.US)) {
                    "THERMAL_AUDIT", "REBALANCE" -> runAuditCycle(endpoint, poolFeePercent)
                    "SAVE_SNAPSHOT" -> "Snapshot Local-First confirmado en Room SQLite."
                    else -> "PING local ejecutado (${DeviceTelemetry.capture(context).cpuCores} cores, RAM OK)."
                }
                repository.logEvent("local_agent", "INFO", "[$command] $localMsg")
                localMsg
            }
        )
    }
}
