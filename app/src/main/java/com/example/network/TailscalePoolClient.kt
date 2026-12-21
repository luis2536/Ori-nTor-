package com.example.network

import com.example.model.ServerSyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Tailscale-ready HTTP client connecting Orion Thor nodes to the Canaima Debian 13 Node.js pool.
 * Supports MagicDNS (*.ts.net), Tailscale CGNAT IPs (100.64.0.0/10), and LAN endpoints.
 */
object TailscalePoolClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun normalizeBaseUrl(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    fun isValidEndpoint(rawInput: String): Boolean {
        val normalized = normalizeBaseUrl(rawInput)
        return normalized.matches(Regex("^https?://[a-zA-Z0-9._-]+(:\\d{1,5})?(/.*)?$"))
    }

    fun isTailscaleAddress(rawInput: String): Boolean {
        val lower = rawInput.lowercase()
        return lower.contains(".ts.net") ||
            Regex("(?:^|//)100\\.(?:6[4-9]|[7-9]\\d|1[01]\\d|12[0-7])\\.\\d{1,3}\\.\\d{1,3}").containsMatchIn(lower)
    }

    suspend fun checkServerHealth(rawEndpoint: String): ServerSyncState = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(rawEndpoint)
        if (!isValidEndpoint(baseUrl)) {
            return@withContext ServerSyncState.Unreachable("URL o IP Tailscale inválida")
        }

        val startMs = System.currentTimeMillis()
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/pool/stats")
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (!response.isSuccessful) {
                    return@withContext ServerSyncState.Unreachable("HTTP ${response.code} desde el servidor")
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                ServerSyncState.Connected(
                    latencyMs = latency,
                    serverName = json.optString("server", "Canaima Debian 13"),
                    remoteActiveCount = json.optInt("activeCount", 0),
                    remoteTotalHashrate = json.optInt("totalHashrate", 0),
                    remoteTotalMinedXmr = json.optDouble("totalMined", 0.0)
                )
            }
        } catch (e: Exception) {
            ServerSyncState.Unreachable(
                e.localizedMessage ?: "No se pudo conectar vía Tailscale"
            )
        }
    }

    suspend fun pushTelemetry(
        rawEndpoint: String,
        minerId: String,
        hashrate: Int,
        newShares: Int,
        tempCelsius: Int,
        batteryPercent: Int,
        wallet: String,
        termsAccepted: Boolean,
        powerLimitPercent: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(rawEndpoint)
        if (!isValidEndpoint(baseUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Endpoint Tailscale inválido"))
        }

        try {
            val payload = JSONObject().apply {
                put("minerId", minerId)
                put("hashrate", hashrate)
                put("newShares", newShares)
                put("temp", tempCelsius)
                put("battery", batteryPercent)
                put("wallet", wallet)
                put("termsAccepted", termsAccepted)
                put("powerLimit", powerLimitPercent)
                put("timestamp", System.currentTimeMillis())
            }

            val request = Request.Builder()
                .url("$baseUrl/api/telemetry")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(response.body?.string().orEmpty())
                } else {
                    Result.failure(RuntimeException("Error HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
