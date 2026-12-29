package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AgentEventEntity
import com.example.data.local.AgentRuleEntity
import com.example.data.local.PoolNodeEntity
import com.example.miner.MiningEngine
import com.example.ui.components.GlassCard
import com.example.ui.components.OracleAnimatedCore
import com.example.ui.theme.*
import com.example.ui.viewmodel.CommandCenterViewModel
import com.example.ui.viewmodel.RustConnectionState
import com.example.utils.PermissionsHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CommandCenterScreen(
    vm: CommandCenterViewModel = viewModel()
) {
    val context = LocalContext.current
    val nodes by vm.nodes.collectAsStateWithLifecycle()
    val rules by vm.agentRules.collectAsStateWithLifecycle()
    val events by vm.agentEvents.collectAsStateWithLifecycle()
    val endpoint by vm.endpoint.collectAsStateWithLifecycle()
    val rustState by vm.rustState.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val localStats by MiningEngine.stats.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddNodeDialog by remember { mutableStateOf(false) }

    val totalHash = nodes.filter { it.status != "OFFLINE" }.sumOf { it.hashRateHs } + localStats.hashrate
    val activeNodes = nodes.count { it.status == "ONLINE" } + if (localStats.isConnected) 1 else 0
    val activeAgents = rules.count { it.enabled }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DarkBackground, Color(0xFF061B26), DarkBackground)))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Hero Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                OracleAnimatedCore(
                    size = 44.dp,
                    isActive = rustState is RustConnectionState.Online || localStats.isConnected
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "CENTRO DE MANDO",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Rust Core · Local-First Room · Tailscale",
                        style = MaterialTheme.typography.bodySmall,
                        color = TechCyan
                    )
                }
            }
            FilledIconButton(
                onClick = { showAddNodeDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("command_add_node_fab"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = NeonGreen,
                    contentColor = DarkBackground
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = "Agregar nodo")
            }
        }

        // Status Toast Banner
        if (banner != null) {
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = TechCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(banner!!, color = TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.clearBanner() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // KPI Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommandKpi(
                modifier = Modifier.weight(1f),
                label = "POOL H/S",
                value = String.format(Locale.US, "%.2fk", totalHash / 1000.0),
                accent = NeonGreen
            )
            CommandKpi(
                modifier = Modifier.weight(1f),
                label = "NODOS",
                value = "$activeNodes/${nodes.size}",
                accent = TechCyan
            )
            CommandKpi(
                modifier = Modifier.weight(1f),
                label = "AGENTES",
                value = "$activeAgents/${rules.size}",
                accent = AmberGold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = DarkBackground.copy(alpha = 0.65f),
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
                "CONTROL" to Icons.Default.Dashboard,
                "AGENTES" to Icons.Default.AutoAwesome,
                "RUST & API" to Icons.Default.Dns,
                "PERMISOS" to Icons.Default.AdminPanelSettings
            )
            tabs.forEachIndexed { idx, (label, icon) ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                    text = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    selectedContentColor = NeonGreen,
                    unselectedContentColor = TextSecondary,
                    modifier = Modifier.testTag("command_tab_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> ControlNodesTab(
                nodes = nodes,
                isBusy = isBusy,
                onSyncRust = { vm.saveAndSyncRustServer() },
                onCommand = { vm.dispatchCommand(it) },
                onThrottle = { vm.toggleNodeThrottle(it) },
                onPowerToggle = { vm.toggleNodePower(it) },
                onDelete = { vm.deleteNode(it.id) }
            )
            1 -> AgentsTab(
                rules = rules,
                events = events,
                isBusy = isBusy,
                onRunAudit = { vm.dispatchCommand("THERMAL_AUDIT") },
                onUpdateRule = { vm.updateAgentRule(it) },
                onClearEvents = { vm.clearEvents() }
            )
            2 -> RustBridgeTab(
                context = context,
                endpoint = endpoint,
                rustState = rustState,
                isBusy = isBusy,
                onEndpointChange = { vm.updateEndpointDraft(it) },
                onConnect = { vm.saveAndSyncRustServer(it) }
            )
            3 -> PermissionsCenterTab(context = context)
        }
    }

    if (showAddNodeDialog) {
        AddNodeDialog(
            onDismiss = { showAddNodeDialog = false },
            onConfirm = { id, label, ip, region, wallet, power ->
                vm.addOrUpdateNode(id, label, ip, region, wallet, power)
                showAddNodeDialog = false
            }
        )
    }
}

@Composable
private fun CommandKpi(modifier: Modifier, label: String, value: String, accent: Color) {
    GlassCard(modifier = modifier, accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ControlNodesTab(
    nodes: List<PoolNodeEntity>,
    isBusy: Boolean,
    onSyncRust: () -> Unit,
    onCommand: (String) -> Unit,
    onThrottle: (PoolNodeEntity) -> Unit,
    onPowerToggle: (PoolNodeEntity) -> Unit,
    onDelete: (PoolNodeEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPill("SYNC RUST", Icons.Default.Sync, NeonGreen, !isBusy) { onSyncRust() }
                ActionPill("AUDITAR", Icons.Default.Thermostat, AmberGold, !isBusy) { onCommand("THERMAL_AUDIT") }
                ActionPill("PPLNS", Icons.Default.Balance, TechCyan, !isBusy) { onCommand("REBALANCE") }
                ActionPill("GUARDAR", Icons.Default.Save, NeonMagenta, !isBusy) { onCommand("SAVE_SNAPSHOT") }
            }
        }

        item {
            Text(
                text = "NODOS LOCALES Y TAILSCALE (${nodes.size})",
                style = MaterialTheme.typography.labelMedium,
                color = TechCyan
            )
        }

        items(nodes, key = { it.id }) { node ->
            val accent = when (node.status) {
                "ONLINE" -> NeonGreen
                "THROTTLED" -> AmberGold
                else -> RedAlert
            }
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = accent.copy(alpha = 0.7f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${node.id}${if (node.isLocal) " (LOCAL)" else ""}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${node.label} · ${node.tailscaleIp} · ${node.region}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = node.status,
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MiniStat("HASH", "${node.hashRateHs} H/s", NeonGreen)
                        MiniStat("SHARES", "${node.sharesAccepted}", TechCyan)
                        MiniStat("TEMP", "${node.tempCelsius}°C", if (node.tempCelsius >= 43) RedAlert else TextPrimary)
                        MiniStat("LIM", "${node.powerLimitPercent}%", AmberGold)
                        MiniStat("WALLET", node.walletShort, TextSecondary)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onThrottle(node) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = if (node.status == "THROTTLED") "LIBERAR" else "LIMITAR",
                                color = AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = { onPowerToggle(node) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = if (node.status == "OFFLINE") "ACTIVAR" else "PAUSAR",
                                color = if (node.status == "OFFLINE") NeonGreen else TechCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!node.isLocal) {
                            IconButton(
                                onClick = { onDelete(node) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar nodo", tint = RedAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentsTab(
    rules: List<AgentRuleEntity>,
    events: List<AgentEventEntity>,
    isBusy: Boolean,
    onRunAudit: () -> Unit,
    onUpdateRule: (AgentRuleEntity) -> Unit,
    onClearEvents: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Button(
                onClick = onRunAudit,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_agents_audit_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = DarkBackground)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("EJECUTAR CICLO DE AGENTES", fontWeight = FontWeight.Bold)
            }
        }

        items(rules, key = { it.id }) { rule ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (rule.enabled) NeonGreen else TextTertiary
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(rule.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onUpdateRule(rule.copy(enabled = it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DarkBackground,
                                checkedTrackColor = NeonGreen
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Umbral: ${rule.thresholdValue.toInt()} ${rule.thresholdUnit}",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${rule.lastStatus} · ${rule.triggersCount} evt",
                            color = TechCyan,
                            fontSize = 10.sp
                        )
                    }
                    Slider(
                        value = rule.thresholdValue.coerceIn(rule.minThreshold, rule.maxThreshold),
                        onValueChange = { onUpdateRule(rule.copy(thresholdValue = it)) },
                        valueRange = rule.minThreshold..rule.maxThreshold,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = NeonGreen,
                            inactiveTrackColor = GlassBorderSubtle
                        )
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HISTORIAL DE INTELIGENCIA (${events.size})", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                TextButton(onClick = onClearEvents, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("LIMPIAR", color = RedAlert, fontSize = 11.sp)
                }
            }
        }

        items(events.take(25), key = { it.id }) { ev ->
            val color = when (ev.severity) {
                "OK" -> NeonGreen
                "SYNC" -> TechCyan
                "WARN" -> AmberGold
                "ALERT" -> RedAlert
                else -> TextSecondary
            }
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = color.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(shape = RoundedCornerShape(4.dp), color = color.copy(alpha = 0.16f)) {
                        Text(
                            ev.severity,
                            color = color,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.message, color = TextPrimary, fontSize = 11.sp)
                        Text(
                            "${ev.agentId} · ${timeFmt.format(Date(ev.timestampMs))}",
                            color = TextTertiary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RustBridgeTab(
    context: Context,
    endpoint: String,
    rustState: RustConnectionState,
    isBusy: Boolean,
    onEndpointChange: (String) -> Unit,
    onConnect: (String) -> Unit
) {
    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val launchCmd = "cd orion_rust_core && chmod +x build_rust.sh && ./build_rust.sh && ORION_BIND=0.0.0.0:8080 ./target/release/orion-thor-core"
    var copied by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = NeonGreen) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SERVIDOR RUST CORE (TAILSCALE)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = onEndpointChange,
                        label = { Text("Endpoint Tailscale / LAN") },
                        placeholder = { Text("http://100.64.0.10:8080") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rust_endpoint_input"),
                        colors = orionTextFieldColors()
                    )
                    Button(
                        onClick = { onConnect(endpoint) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rust_connect_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = DarkBackground)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBusy) "SINCRONIZANDO..." else "CONECTAR Y SINCRONIZAR", fontWeight = FontWeight.Bold)
                    }

                    when (rustState) {
                        is RustConnectionState.Online -> {
                            val i = rustState.info
                            Text(
                                "En línea: ${i.engine} v${i.version} (${i.os}/${i.arch}) · ${i.latencyMs} ms · Uptime ${i.uptimeSecs}s · Agentes activos: ${i.activeAgents}",
                                color = NeonGreen,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is RustConnectionState.LocalFallback -> Text(
                            "Modo Local-First activo (${rustState.reason})",
                            color = AmberGold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        is RustConnectionState.Checking -> LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = TechCyan,
                            trackColor = GlassBorderSubtle
                        )
                        RustConnectionState.Idle -> Text(
                            "Conecta tu Canaima Debian 13 o Termux con orion-thor-core vía Tailscale.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("APIs REST INTEGRALES (tokio + axum)", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                    listOf(
                        "GET  /api/rust/health" to "Estado, arquitectura, uptime",
                        "GET  /api/pool/stats" to "Hashrate masivo, shares y comisión",
                        "CRUD /api/nodes" to "Registrar, listar y eliminar nodos",
                        "POST /api/telemetry" to "Ingesta en vivo desde la APK",
                        "POST /api/agents/command" to "Auditoría, balanceo y snapshot"
                    ).forEach { (ep, desc) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ep, color = NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            Text(desc, color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DESPLIEGUE EN TERMUX / CANAIMA DEBIAN 13", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                    Surface(color = DarkBackground, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = launchCmd,
                            color = TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Orion Rust", launchCmd))
                            copied = true
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, contentDescription = null, tint = AmberGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copied) "COMANDO COPIADO" else "COPIAR COMANDO RUST", color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsCenterTab(context: Context) {
    var status by remember { mutableStateOf(PermissionsHelper.checkStatus(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionsHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        status = PermissionsHelper.checkStatus(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = NeonGreen) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PERMISOS BAJO TU CONTROL", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Orion Thor solo solicita permisos mínimos necesarios para monitoreo en vivo, protección térmica y conexión segura Tailscale.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    PermControlRow(
                        icon = Icons.Default.NotificationsActive,
                        title = "Notificaciones de Estado",
                        subtitle = "Alertas térmicas y estado activo del nodo.",
                        granted = status.notificationsGranted,
                        actionLabel = "CONCEDER",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    PermControlRow(
                        icon = Icons.Default.BatteryChargingFull,
                        title = "Ejecución sin Restricciones",
                        subtitle = "Evita cortes de sincronización Tailscale/Rust.",
                        granted = status.batteryUnrestricted,
                        actionLabel = "CONFIGURAR",
                        onAction = { PermissionsHelper.requestIgnoreBatteryOptimizations(context) }
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    PermControlRow(
                        icon = Icons.Default.VpnLock,
                        title = "Túnel Tailscale VPN",
                        subtitle = if (status.isVpnActive) "Túnel activo en el equipo." else "Abre Tailscale o Ajustes VPN.",
                        granted = status.isVpnActive,
                        actionLabel = "ABRIR VPN",
                        onAction = { PermissionsHelper.openTailscaleOrVpnSettings(context) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermControlRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (granted) NeonGreen else TechCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
            }
        }
        if (granted) {
            Icon(Icons.Default.CheckCircle, contentDescription = "Activo", tint = NeonGreen, modifier = Modifier.padding(horizontal = 12.dp))
        } else {
            TextButton(onClick = onAction, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(actionLabel, color = AmberGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ActionPill(label: String, icon: ImageVector, color: Color, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = color.copy(alpha = 0.16f),
            contentColor = color
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddNodeDialog(
    onDismiss: () -> Unit,
    onConfirm: (id: String, label: String, ip: String, region: String, wallet: String, power: Int) -> Unit
) {
    var id by remember { mutableStateOf("NODO_TERMUX_01") }
    var label by remember { mutableStateOf("Termux ARM64") }
    var ip by remember { mutableStateOf("100.64.0.45") }
    var region by remember { mutableStateOf("LATAM") }
    var wallet by remember { mutableStateOf("") }
    var power by remember { mutableFloatStateOf(70f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Registrar Nodo en Pool Local-First", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = id, onValueChange = { id = it }, label = { Text("ID Nodo") }, singleLine = true, colors = orionTextFieldColors())
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Descripción") }, singleLine = true, colors = orionTextFieldColors())
                OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("IP Tailscale") }, singleLine = true, colors = orionTextFieldColors())
                OutlinedTextField(value = region, onValueChange = { region = it }, label = { Text("Región") }, singleLine = true, colors = orionTextFieldColors())
                OutlinedTextField(value = wallet, onValueChange = { wallet = it }, label = { Text("Wallet (opcional)") }, singleLine = true, colors = orionTextFieldColors())
                Text("Límite potencia: ${power.toInt()}%", color = AmberGold, fontSize = 12.sp)
                Slider(value = power, onValueChange = { power = it }, valueRange = 10f..100f)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(id, label, ip, region, wallet, power.toInt()) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = DarkBackground)
            ) {
                Text("GUARDAR", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = TextSecondary)
            }
        }
    )
}
