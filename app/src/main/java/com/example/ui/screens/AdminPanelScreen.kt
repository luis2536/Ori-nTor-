package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.miner.MiningEngine
import com.example.model.*
import com.example.network.TailscalePoolClient
import com.example.security.SecurityManager
import com.example.ui.components.OracleAnimatedCore
import com.example.ui.screens.admin.AdminLogsTab
import com.example.ui.screens.admin.AdminNodesTab
import com.example.ui.screens.admin.AdminPplnsTab
import com.example.ui.screens.admin.AdminSystemTab
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

@Composable
fun AdminPanelScreen(onLogout: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val security = remember { SecurityManager(context) }
    val sessionState by Session.state.collectAsState()
    val minerStats by MiningEngine.stats.collectAsState()
    val enginePayouts by MiningEngine.payoutHistory.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var endpoint by remember { mutableStateOf(security.getTailscaleEndpoint()) }
    var poolFeePercent by remember { mutableFloatStateOf(security.getPoolFeePercent()) }
    var biometricEnabled by remember { mutableStateOf(security.isBiometricEnabled()) }
    var syncState by remember { mutableStateOf<ServerSyncState>(ServerSyncState.Idle) }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    var nextLogId by remember { mutableLongStateOf(10L) }

    val logs = remember {
        mutableStateListOf(
            PoolLogEntry(1L, timeFmt.format(Date()), "SYS", "Bóveda Maestra iniciada con cifrado Keystore AES-256.", LogLevel.INFO),
            PoolLogEntry(2L, timeFmt.format(Date()), "NET", "Endpoint configurado: ${security.getTailscaleEndpoint()}", LogLevel.SYNC),
            PoolLogEntry(3L, timeFmt.format(Date()), "LEGAL", "Consentimiento cooperativo v${SecurityManager.CURRENT_TERMS_VERSION} verificado.", LogLevel.INFO)
        )
    }

    fun appendLog(tag: String, message: String, level: LogLevel = LogLevel.INFO) {
        nextLogId++
        logs.add(0, PoolLogEntry(nextLogId, timeFmt.format(Date()), tag, message, level))
        if (logs.size > 120) logs.removeAt(logs.lastIndex)
    }

    // Cooperative fleet roster (includes live local node if mining)
    val fleetNodes = remember {
        mutableStateListOf(
            PoolNode(
                id = "CANAIMA_HOST",
                tailscaleIp = "100.64.0.10",
                status = NodeStatus.ONLINE,
                hashRateHs = 640,
                sharesAccepted = 68,
                batteryPercent = 100,
                tempCelsius = 38,
                walletShort = "Pool Core",
                region = "VE-CENTRAL",
                termsAccepted = true,
                powerLimitPercent = 80
            ),
            PoolNode(
                id = "NODO_COOP_02",
                tailscaleIp = "100.64.0.24",
                status = NodeStatus.ONLINE,
                hashRateHs = 410,
                sharesAccepted = 44,
                batteryPercent = 76,
                tempCelsius = 39,
                walletShort = "49aB...7kQ2",
                region = "LATAM",
                termsAccepted = true,
                powerLimitPercent = 65
            ),
            PoolNode(
                id = "NODO_COOP_03",
                tailscaleIp = "100.64.0.31",
                status = NodeStatus.THROTTLED,
                hashRateHs = 220,
                sharesAccepted = 36,
                batteryPercent = 19,
                tempCelsius = 43,
                walletShort = "44xM...9pL1",
                region = "LATAM",
                termsAccepted = true,
                powerLimitPercent = 40
            )
        )
    }

    // Merge real local worker node into fleet view
    val combinedNodes = remember(fleetNodes.toList(), minerStats, sessionState.workerId, sessionState.walletAddress) {
        val localShort = sessionState.walletAddress.let { w ->
            if (w.length > 10) "${w.take(4)}...${w.takeLast(4)}" else w.ifBlank { "Local" }
        }
        val localNode = PoolNode(
            id = sessionState.workerId.ifBlank { "MI_NODO" },
            tailscaleIp = "Local/VPN",
            status = when {
                !minerStats.isConnected -> NodeStatus.OFFLINE
                minerStats.isThermalThrottled -> NodeStatus.THROTTLED
                else -> NodeStatus.ONLINE
            },
            hashRateHs = minerStats.hashrate,
            sharesAccepted = minerStats.sharesAccepted,
            batteryPercent = minerStats.batteryPercent,
            tempCelsius = minerStats.cpuTemp,
            walletShort = localShort,
            region = "ESTE EQUIPO",
            termsAccepted = sessionState.termsAccepted,
            powerLimitPercent = if (minerStats.isThermalThrottled) 45 else 70
        )
        listOf(localNode) + fleetNodes.toList()
    }

    // Cooperative payout approvals (combines real engine requests + seed ledger)
    val adminPayoutOverrides = remember { mutableStateMapOf<String, PayoutStatus>() }
    val cooperativePayouts = remember {
        mutableStateListOf(
            PayoutRecord(
                id = "COOP-102",
                dateLabel = "Ayer · 20:15",
                amountXmr = 0.001420,
                sharePercent = 29.7,
                txHashShort = "tx_8c41f2",
                status = PayoutStatus.PAID,
                destinationWallet = "49aB...7kQ2"
            ),
            PayoutRecord(
                id = "COOP-103",
                dateLabel = "Hoy · 09:40",
                amountXmr = 0.000890,
                sharePercent = 24.3,
                txHashShort = "tx_3a19d7",
                status = PayoutStatus.PENDING,
                destinationWallet = "44xM...9pL1"
            )
        )
    }

    val mergedPayouts = remember(enginePayouts, cooperativePayouts.toList(), adminPayoutOverrides.toMap()) {
        (enginePayouts + cooperativePayouts.toList()).map { record ->
            val override = adminPayoutOverrides[record.id]
            if (override != null) record.copy(status = override) else record
        }
    }

    val poolBalanceXmr = when (syncState) {
        is ServerSyncState.Connected -> (syncState as ServerSyncState.Connected).remoteTotalMinedXmr.coerceAtLeast(0.004250)
        else -> 0.004250 + minerStats.pendingXmr + minerStats.totalPaidXmr
    }

    fun runPoolSync(targetEndpoint: String, saveFirst: Boolean = false) {
        scope.launch {
            val normalized = TailscalePoolClient.normalizeBaseUrl(targetEndpoint)
            if (saveFirst && TailscalePoolClient.isValidEndpoint(normalized)) {
                security.saveTailscaleEndpoint(normalized)
                Session.update { it.copy(tailscaleEndpoint = normalized) }
            }
            syncState = ServerSyncState.Checking
            appendLog("SYNC", "Consultando $normalized/api/pool/stats ...", LogLevel.SYNC)
            val result = TailscalePoolClient.checkServerHealth(normalized)
            syncState = result
            when (result) {
                is ServerSyncState.Connected -> appendLog(
                    "SYNC",
                    "Conectado a ${result.serverName} (${result.latencyMs} ms) · ${result.remoteActiveCount} activos.",
                    LogLevel.SYNC
                )
                is ServerSyncState.Unreachable -> appendLog(
                    "WARN",
                    "Servidor no accesible vía Tailscale: ${result.reason}",
                    LogLevel.WARN
                )
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DarkBackground, SurfaceElevated, DarkBackground))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                OracleAnimatedCore(
                    size = 46.dp,
                    isActive = syncState is ServerSyncState.Connected || minerStats.isConnected
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "PANEL MAESTRO",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Canaima Debian 13 · Control Total",
                        style = MaterialTheme.typography.bodySmall,
                        color = TechCyan
                    )
                }
            }
            IconButton(
                onClick = onLogout,
                modifier = Modifier.testTag("admin_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Cerrar sesión de administrador",
                    tint = RedAlert
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Material 3 Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = DarkBackground.copy(alpha = 0.6f),
            contentColor = TechCyan,
            edgePadding = 0.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = NeonGreen
                )
            }
        ) {
            val tabs = listOf(
                "RED & NODOS" to Icons.Default.Hub,
                "PPLNS & PAGOS" to Icons.Default.Payments,
                "CANAIMA & SEG" to Icons.Default.Security,
                "LOGS" to Icons.Default.Terminal
            )
            tabs.forEachIndexed { index, (title, icon) ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    icon = { Icon(icon, contentDescription = title, modifier = Modifier.size(18.dp)) },
                    text = { Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    selectedContentColor = NeonGreen,
                    unselectedContentColor = TextSecondary,
                    modifier = Modifier.testTag("admin_tab_$index")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> AdminNodesTab(
                nodes = combinedNodes,
                syncState = syncState,
                onPingPool = {
                    appendLog("NET", "PING enviado a ${combinedNodes.count { it.status != NodeStatus.OFFLINE }} nodos activos.", LogLevel.INFO)
                    runPoolSync(endpoint)
                },
                onSyncNow = { runPoolSync(endpoint) },
                onToggleThrottle = { nodeId ->
                    val idx = fleetNodes.indexOfFirst { it.id == nodeId }
                    if (idx >= 0) {
                        val n = fleetNodes[idx]
                        val next = if (n.status == NodeStatus.THROTTLED) {
                            n.copy(status = NodeStatus.ONLINE, powerLimitPercent = 75, hashRateHs = (n.hashRateHs * 1.4).toInt().coerceAtLeast(280))
                        } else {
                            n.copy(status = NodeStatus.THROTTLED, powerLimitPercent = 40, hashRateHs = (n.hashRateHs * 0.6).toInt().coerceAtLeast(120))
                        }
                        fleetNodes[idx] = next
                        appendLog("CTRL", "$nodeId cambiado a ${next.status.name} (${next.powerLimitPercent}%).", LogLevel.INFO)
                    } else {
                        appendLog("INFO", "Ajusta el límite térmico de tu propio nodo desde la pestaña Nodo.", LogLevel.INFO)
                    }
                },
                onToggleDisconnect = { nodeId ->
                    val idx = fleetNodes.indexOfFirst { it.id == nodeId }
                    if (idx >= 0) {
                        val n = fleetNodes[idx]
                        val next = if (n.status == NodeStatus.OFFLINE) {
                            n.copy(status = NodeStatus.ONLINE, hashRateHs = Random.nextInt(260, 480))
                        } else {
                            n.copy(status = NodeStatus.OFFLINE, hashRateHs = 0)
                        }
                        fleetNodes[idx] = next
                        appendLog("CTRL", "$nodeId -> ${next.status.name}.", LogLevel.WARN)
                    }
                },
                onAddTestNode = {
                    val num = Random.nextInt(10, 99)
                    val node = PoolNode(
                        id = "NODO_COOP_$num",
                        tailscaleIp = "100.64.0.${Random.nextInt(40, 220)}",
                        status = NodeStatus.ONLINE,
                        hashRateHs = Random.nextInt(250, 520),
                        sharesAccepted = Random.nextInt(5, 25),
                        batteryPercent = Random.nextInt(45, 98),
                        tempCelsius = Random.nextInt(33, 41),
                        walletShort = "48zK...${Random.nextInt(1000, 9999)}",
                        region = "LATAM",
                        termsAccepted = true,
                        powerLimitPercent = 70
                    )
                    fleetNodes.add(node)
                    appendLog("NET", "Nuevo nodo registrado: ${node.id} (${node.tailscaleIp}).", LogLevel.SYNC)
                }
            )

            1 -> AdminPplnsTab(
                nodes = combinedNodes,
                poolFeePercent = poolFeePercent,
                poolBalanceXmr = poolBalanceXmr,
                payouts = mergedPayouts,
                onFeeChange = { newFee ->
                    poolFeePercent = newFee
                    security.savePoolFeePercent(newFee)
                },
                onApprovePayout = { payoutId ->
                    adminPayoutOverrides[payoutId] = PayoutStatus.PAID
                    appendLog("PAY", "Pago $payoutId aprobado para liquidación proporcional.", LogLevel.SYNC)
                }
            )

            2 -> AdminSystemTab(
                endpoint = endpoint,
                syncState = syncState,
                biometricEnabled = biometricEnabled,
                onEndpointChange = { endpoint = it },
                onTestAndSaveEndpoint = { runPoolSync(it, saveFirst = true) },
                onBiometricToggle = { enabled ->
                    biometricEnabled = enabled
                    security.setBiometricEnabled(enabled)
                    appendLog("SEC", "Acceso biométrico ${if (enabled) "activado" else "desactivado"}.", LogLevel.INFO)
                },
                onKeyRotated = {
                    appendLog("SEC", "Clave maestra rotada con nueva sal PBKDF2-HMAC-SHA256.", LogLevel.SYNC)
                }
            )

            3 -> AdminLogsTab(
                logs = logs,
                onQuickAction = { cmd ->
                    when (cmd) {
                        "PING_POOL" -> runPoolSync(endpoint)
                        "SYNC_NOW" -> runPoolSync(endpoint)
                        "THERMAL_AUDIT" -> {
                            val hot = combinedNodes.filter { it.tempCelsius >= 43 }
                            if (hot.isEmpty()) {
                                appendLog("TEMP", "Auditoría térmica OK: todos los nodos bajo 43°C.", LogLevel.INFO)
                            } else {
                                appendLog("WARN", "Nodos con alerta térmica: ${hot.joinToString { "${it.id} (${it.tempCelsius}°C)" }}", LogLevel.WARN)
                            }
                        }
                        "CLEAR_LOGS" -> {
                            logs.clear()
                            appendLog("SYS", "Registro purgado por el administrador.", LogLevel.INFO)
                        }
                    }
                }
            )
        }
    }
}
