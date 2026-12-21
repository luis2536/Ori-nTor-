package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.miner.MiningEngine
import com.example.model.ServerSyncState
import com.example.model.Session
import com.example.network.TailscalePoolClient
import com.example.security.SecurityManager
import com.example.ui.components.GlassCard
import com.example.ui.components.OracleAnimatedCore
import com.example.ui.theme.*
import com.example.utils.DeviceTelemetry
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TerminalMessage(val time: String, val text: String, val isUser: Boolean, val isError: Boolean = false)

@Composable
fun AITerminalScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionState by Session.state.collectAsState()
    val stats by MiningEngine.stats.collectAsState()
    val security = remember { SecurityManager(context) }

    var input by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val messages = remember {
        mutableStateListOf(
            TerminalMessage(timeFmt.format(Date()), "[SYS] Consola de Diagnóstico Orion Thor lista.", false),
            TerminalMessage(timeFmt.format(Date()), "[NET] Pool Tailscale: ${security.getTailscaleEndpoint()}", false),
            TerminalMessage(timeFmt.format(Date()), "[TIP] Usa ESTADO, PING_POOL, TELEMETRIA o CLEAR.", false)
        )
    }

    fun runCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        if (cmd.isEmpty() || isBusy) return
        messages.add(TerminalMessage(timeFmt.format(Date()), cmd, true))
        isBusy = true

        scope.launch {
            val response = when (cmd.uppercase(Locale.US)) {
                "ESTADO" -> {
                    val mode = if (stats.isConnected) "ACTIVO (${stats.hashrate} H/s)" else "EN ESPERA"
                    TerminalMessage(
                        timeFmt.format(Date()),
                        "[NODE] ${sessionState.workerId} · $mode · Shares: ${stats.sharesAccepted} · Términos: ${if (sessionState.termsAccepted) "OK" else "Pendiente"}",
                        false
                    )
                }
                "TELEMETRIA" -> {
                    val snap = DeviceTelemetry.capture(context)
                    TerminalMessage(
                        timeFmt.format(Date()),
                        String.format(
                            Locale.US,
                            "[HW] Cores: %d · RAM: %.0f%% · Batería: %d%% (%.1f°C)",
                            snap.cpuCores, snap.ramUsedPercent, snap.batteryPercent, snap.batteryTempCelsius
                        ),
                        false
                    )
                }
                "PING_POOL" -> {
                    val endpoint = security.getTailscaleEndpoint()
                    when (val result = TailscalePoolClient.checkServerHealth(endpoint)) {
                        is ServerSyncState.Connected -> TerminalMessage(
                            timeFmt.format(Date()),
                            "[SYNC] OK · ${result.serverName} · ${result.latencyMs} ms · ${result.remoteActiveCount} nodos activos.",
                            false
                        )
                        is ServerSyncState.Unreachable -> TerminalMessage(
                            timeFmt.format(Date()),
                            "[WARN] Sin respuesta desde $endpoint (${result.reason}).",
                            false,
                            isError = true
                        )
                        else -> TerminalMessage(timeFmt.format(Date()), "[INFO] Comprobación finalizada.", false)
                    }
                }
                "CLEAR" -> {
                    messages.clear()
                    TerminalMessage(timeFmt.format(Date()), "[SYS] Consola limpiada.", false)
                }
                else -> TerminalMessage(
                    timeFmt.format(Date()),
                    "[INFO] Comando local desconocido. Habilita Firebase AI Logic para consultas abiertas con IA Gemini.",
                    false
                )
            }
            messages.add(response)
            isBusy = false
        }
    }

    val quickCommands = listOf("ESTADO", "PING_POOL", "TELEMETRIA", "CLEAR")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DarkBackground, SurfaceElevated, DarkBackground))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DIAGNÓSTICO & IA",
                    style = MaterialTheme.typography.titleLarge,
                    color = TechCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Telemetría real local · Tailscale Canaima",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            OracleAnimatedCore(size = 44.dp, isActive = !isBusy)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Honest banner about AI Logic activation status
        GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Asistente IA en espera de activación: acepta la configuración de Firebase AI Logic para habilitar análisis inteligente de tu pool y logs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        GlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            accentColor = TechCyan
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(messages) { msg ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "[${msg.time}] ",
                            color = TextTertiary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                        Text(
                            text = if (msg.isUser) "> ${msg.text}" else msg.text,
                            color = when {
                                msg.isUser -> NeonGreen
                                msg.isError -> RedAlert
                                else -> TextPrimary
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickCommands.forEach { cmd ->
                AssistChip(
                    onClick = { runCommand(cmd) },
                    label = { Text(cmd, color = TechCyan, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diag_cmd_$cmd"),
                    colors = AssistChipDefaults.assistChipColors(containerColor = SurfaceElevated),
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = GlassBorderSubtle)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_input"),
                placeholder = { Text("Comando de diagnóstico...", color = TextTertiary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                colors = orionTextFieldColors(),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val toRun = input
                    input = ""
                    runCommand(toRun)
                },
                enabled = !isBusy,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("terminal_send_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = DeepCyan,
                    contentColor = NeonGreen
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ejecutar comando")
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}
