package com.example.network

import com.example.data.local.PayoutLedgerEntity
import com.example.data.local.PoolNodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RustHealthInfo(
    val ok: Boolean,
    val engine: String,
    val version: String,
    val arch: String,
    val os: String,
    val uptimeSecs: Long,
    val activeNodes: Int,
    val totalNodes: Int,
    val activeAgents: Int,
    val latencyMs: Long,
    val snapshotPath: String
)

/**
 * Full REST API client bridging the Orion Thor APK to the Rust Local-First Core
 * (orion_rust_core) over Tailscale (100.x.y.z:8080 / *.ts.net:8080) or LAN.
 */
object RustPoolApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .writeTimeout(7, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun baseUrlOf(rawEndpoint: String): String? {
        val normalized = TailscalePoolClient.normalizeBaseUrl(rawEndpoint)
        return if (TailscalePoolClient.isValidEndpoint(normalized)) normalized else null
    }

    suspend fun fetchHealth(rawEndpoint: String): Result<RustHealthInfo> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint Tailscale/Rust inválido"))
        val start = System.currentTimeMillis()
        try {
            val req = Request.Builder()
                .url("$base/api/rust/health")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("HTTP ${resp.code} en /api/rust/health"))
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                Result.success(
                    RustHealthInfo(
                        ok = json.optBoolean("ok", true),
                        engine = json.optString("engine", "Orion Thor Rust Core"),
                        version = json.optString("version", "3.0.0"),
                        arch = json.optString("arch", "unknown"),
                        os = json.optString("os", "linux"),
                        uptimeSecs = json.optLong("uptime_secs", 0L),
                        activeNodes = json.optInt("active_nodes", 0),
                        totalNodes = json.optInt("total_nodes", 0),
                        activeAgents = json.optInt("active_agents", 0),
                        latencyMs = latency,
                        snapshotPath = json.optString("snapshot_path", "orion_state.json")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteNodes(rawEndpoint: String): Result<List<PoolNodeEntity>> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint inválido"))
        try {
            val req = Request.Builder().url("$base/api/nodes").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("HTTP ${resp.code} en /api/nodes"))
                }
                val arr = JSONArray(resp.body?.string().orEmpty())
                val nodes = mutableListOf<PoolNodeEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val wallet = o.optString("wallet", "")
                    val shortWallet = if (wallet.length > 10) "${wallet.take(4)}...${wallet.takeLast(4)}" else wallet.ifBlank { "Local" }
                    nodes.add(
                        PoolNodeEntity(
                            id = o.getString("id"),
                            label = o.optString("label", o.getString("id")),
                            tailscaleIp = o.optString("tailscale_ip", "Tailscale/VPN"),
                            status = o.optString("status", "ONLINE"),
                            hashRateHs = o.optInt("hash_rate_hs", 0),
                            sharesAccepted = o.optInt("shares_accepted", 0),
                            batteryPercent = o.optInt("battery_percent", 0),
                            tempCelsius = o.optDouble("temp_celsius", 0.0).toInt(),
                            powerLimitPercent = o.optInt("power_limit_percent", 70),
                            walletShort = shortWallet,
                            region = o.optString("region", "LATAM"),
                            termsAccepted = o.optBoolean("terms_accepted", true),
                            isLocal = false,
                            lastSeenMs = o.optLong("last_seen_ms", System.currentTimeMillis())
                        )
                    )
                }
                Result.success(nodes)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertRemoteNode(rawEndpoint: String, node: PoolNodeEntity): Result<String> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint inválido"))
        try {
            val payload = JSONObject().apply {
                put("id", node.id)
                put("label", node.label)
                put("tailscale_ip", node.tailscaleIp)
                put("status", node.status)
                put("hash_rate_hs", node.hashRateHs)
                put("shares_accepted", node.sharesAccepted)
                put("battery_percent", node.batteryPercent)
                put("temp_celsius", node.tempCelsius)
                put("power_limit_percent", node.powerLimitPercent)
                put("wallet", node.walletShort)
                put("region", node.region)
                put("terms_accepted", node.termsAccepted)
                put("last_seen_ms", node.lastSeenMs)
            }
            val req = Request.Builder()
                .url("$base/api/nodes")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(resp.body?.string().orEmpty())
                else Result.failure(RuntimeException("HTTP ${resp.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteNode(rawEndpoint: String, nodeId: String): Result<String> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint inválido"))
        try {
            val req = Request.Builder().url("$base/api/nodes/$nodeId").delete().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) Result.success(resp.body?.string().orEmpty())
                else Result.failure(RuntimeException("HTTP ${resp.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendAgentCommand(
        rawEndpoint: String,
        command: String,
        targetNode: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint inválido"))
        try {
            val payload = JSONObject().apply {
                put("command", command)
                if (!targetNode.isNullOrBlank()) put("target_node", targetNode)
            }
            val req = Request.Builder()
                .url("$base/api/agents/command")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message", raw) }.getOrDefault(raw)
                    Result.success(msg)
                } else {
                    Result.failure(RuntimeException("HTTP ${resp.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRemotePayouts(rawEndpoint: String): Result<List<PayoutLedgerEntity>> = withContext(Dispatchers.IO) {
        val base = baseUrlOf(rawEndpoint)
            ?: return@withContext Result.failure(IllegalArgumentException("Endpoint inválido"))
        try {
            val req = Request.Builder().url("$base/api/payouts").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("HTTP ${resp.code}"))
                }
                val arr = JSONArray(resp.body?.string().orEmpty())
                val list = mutableListOf<PayoutLedgerEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        PayoutLedgerEntity(
                            id = o.getString("id"),
                            dateLabel = "Sync Rust",
                            amountXmr = o.optDouble("amount_xmr", 0.0),
                            sharePercent = o.optDouble("share_percent", 0.0),
                            txHashShort = "rust_${o.optString("id", "").takeLast(5)}",
                            status = o.optString("status", "PENDING"),
                            destinationWallet = o.optString("destination_wallet", "Local"),
                            createdAtMs = o.optLong("created_at_ms", System.currentTimeMillis())
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
