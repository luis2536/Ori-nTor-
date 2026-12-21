package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.miner.MinerWorker
import com.example.miner.MiningEngine
import com.example.model.PayoutRecord
import com.example.model.PayoutStatus
import com.example.model.Session
import com.example.ui.components.GlassCard
import com.example.ui.components.OracleAnimatedCore
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun GlassGauge(
    progress: Float,
    label: String,
    valueLabel: String,
    primaryColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "gauge_$label"
    )

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(86.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 7.dp.toPx()
            val innerRadius = (size.minDimension - strokeWidth) / 2f
            val centerOffset = Offset(size.width / 2f, size.height / 2f)

            drawArc(
                color = GlassBorderSubtle,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(centerOffset.x - innerRadius, centerOffset.y - innerRadius),
                size = Size(innerRadius * 2f, innerRadius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(listOf(primaryColor.copy(alpha = 0.45f), primaryColor)),
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = Offset(centerOffset.x - innerRadius, centerOffset.y - innerRadius),
                size = Size(innerRadius * 2f, innerRadius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueLabel,
                color = primaryColor,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 14.sp
            )
            Text(
                text = label,
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
fun RealTimeChart(
    data: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = NeonGreen
) {
    Canvas(modifier = modifier) {
        if (data.isEmpty()) return@Canvas

        val maxVal = (data.maxOrNull() ?: 500f).coerceAtLeast(100f) * 1.15f
        val maxItems = 24
        val stepX = size.width / (maxItems - 1).coerceAtLeast(1)

        // Subtle horizontal grid lines
        for (i in 1..3) {
            val gy = size.height * (i / 4f)
            drawLine(
                color = GlassBorderSubtle,
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 1.dp.toPx()
            )
        }

        val normalizedData = if (data.size < maxItems) {
            List(maxItems - data.size) { 0f } + data
        } else {
            data.takeLast(maxItems)
        }

        val path = Path()
        val fillPath = Path()

        normalizedData.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - ((value / maxVal) * size.height).coerceIn(0f, size.height)

            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (index == normalizedData.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun MinerClientScreen(
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val session by Session.state.collectAsState()
    val stats by MiningEngine.stats.collectAsState()
    val payoutHistory by MiningEngine.payoutHistory.collectAsState()

    var isMining by remember { mutableStateOf(stats.isConnected) }
    var miningPower by remember { mutableFloatStateOf(65f) }
    val hashrateHistory = remember { mutableStateListOf<Float>() }
    var showPayoutConfirm by remember { mutableStateOf(false) }
    var lastPayoutBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(miningPower) {
        MiningEngine.updatePower(miningPower)
    }

    LaunchedEffect(isMining) {
        if (isMining) {
            MiningEngine.startEngine(
                context = context,
                power = miningPower,
                workerId = session.workerId,
                endpoint = session.tailscaleEndpoint,
                wallet = session.walletAddress,
                termsAccepted = session.termsAccepted
            )
        } else {
            MiningEngine.stopEngine()
        }
    }

    LaunchedEffect(stats.hashrate, isMining) {
        hashrateHistory.add(if (isMining) stats.hashrate.toFloat() else 0f)
        if (hashrateHistory.size > 24) {
            hashrateHistory.removeAt(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DarkBackground, SurfaceElevated, DarkBackground))
            )
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Clean Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MI NODO",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonGreen
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (stats.isConnected) NeonGreen else TextTertiary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${session.workerId} · ${stats.lastSyncLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = {
                    isMining = false
                    MiningEngine.stopEngine()
                    WorkManager.getInstance(context).cancelAllWork()
                    onLogout()
                },
                modifier = Modifier.testTag("miner_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Cerrar sesión",
                    tint = TechCyan
                )
            }
        }

        // Hero Control & Connection Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentColor = if (isMining) NeonGreen else GlassBorder
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isMining) "PARTICIPACIÓN ACTIVA" else "EN ESPERA",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isMining) NeonGreen else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${stats.hashrate} H/s",
                            style = MaterialTheme.typography.displayLarge,
                            color = TextPrimary,
                            fontSize = 32.sp
                        )
                        Text(
                            text = "${stats.sharesAccepted} shares válidos · ${String.format(Locale.US, "%.2f", stats.sharePoolPercent)}% del pool",
                            style = MaterialTheme.typography.bodySmall,
                            color = TechCyan
                        )
                    }
                    OracleAnimatedCore(size = 76.dp, isActive = isMining)
                }

                AnimatedVisibility(visible = stats.isThermalThrottled) {
                    Surface(
                        color = RedAlert.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RedAlert.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Thermostat, contentDescription = null, tint = RedAlert, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Protección térmica activa: potencia reducida para cuidar tu equipo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "LÍMITE DE POTENCIA",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "${miningPower.toInt()}% (${stats.cpuCores} núcleos)",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGreen
                        )
                    }
                    Slider(
                        value = miningPower,
                        onValueChange = { miningPower = it },
                        valueRange = 10f..100f,
                        modifier = Modifier.testTag("mining_power_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = NeonGreen,
                            inactiveTrackColor = DeepCyan
                        )
                    )
                }

                Button(
                    onClick = {
                        if (isMining) {
                            isMining = false
                            WorkManager.getInstance(context).cancelAllWork()
                        } else {
                            isMining = true
                            val workRequest = OneTimeWorkRequestBuilder<MinerWorker>().build()
                            WorkManager.getInstance(context).enqueue(workRequest)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("toggle_mining_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMining) RedAlert.copy(alpha = 0.2f) else NeonGreen,
                        contentColor = if (isMining) RedAlert else DarkBackground
                    ),
                    border = if (isMining) androidx.compose.foundation.BorderStroke(1.dp, RedAlert) else null
                ) {
                    Icon(
                        imageVector = if (isMining) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isMining) "DETENER MI NODO" else "INICIAR PARTICIPACIÓN",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Hardware Telemetry Card (Real RAM, Battery, Temp)
        GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = TechCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ESTADO DEL EQUIPO", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                    }
                    Text(
                        text = "${stats.cpuTemp}°C ${if (stats.isCharging) "⚡" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stats.cpuTemp > 65) RedAlert else AmberGold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GlassGauge(
                        progress = stats.cpuUsage / 100f,
                        label = "CPU",
                        valueLabel = "${stats.cpuUsage.toInt()}%",
                        primaryColor = NeonGreen
                    )
                    GlassGauge(
                        progress = stats.ramUsage / 100f,
                        label = "RAM REAL",
                        valueLabel = "${stats.ramUsage.toInt()}%",
                        primaryColor = TechCyan
                    )
                    GlassGauge(
                        progress = stats.batteryPercent / 100f,
                        label = "BATERÍA",
                        valueLabel = "${stats.batteryPercent}%",
                        primaryColor = if (stats.batteryPercent < 20) RedAlert else AmberGold
                    )
                }

                Text(
                    text = "TASA DE HASH EN TIEMPO REAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                RealTimeChart(
                    data = hashrateHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    lineColor = NeonGreen
                )
            }
        }

        // Earnings & Payout Request Card
        GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("MIS GANANCIAS", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("Disponible por cobrar", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            text = "${String.format(Locale.US, "%.6f", stats.pendingXmr)} XMR",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AmberGold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total cobrado", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            text = "${String.format(Locale.US, "%.6f", stats.totalPaidXmr)} XMR",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonGreen
                        )
                    }
                }

                AnimatedVisibility(visible = lastPayoutBanner != null) {
                    Text(
                        text = lastPayoutBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonGreen
                    )
                }

                Button(
                    onClick = { showPayoutConfirm = true },
                    enabled = stats.pendingXmr > 0.000001,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_payout_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = DarkBackground,
                        disabledContainerColor = DeepCyan.copy(alpha = 0.5f),
                        disabledContentColor = TextTertiary
                    )
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SOLICITAR COBRO", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Payout History Section
        GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = GlassBorder) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = TechCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("HISTORIAL DE PAGOS", style = MaterialTheme.typography.labelMedium, color = TechCyan)
                    }
                    Text(
                        text = "${payoutHistory.size} mov.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                if (payoutHistory.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Aún no tienes pagos registrados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "Inicia tu nodo y solicita un cobro cuando acumules balance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                } else {
                    payoutHistory.forEach { record ->
                        PayoutHistoryRow(record)
                        HorizontalDivider(color = GlassBorderSubtle)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPayoutConfirm) {
        AlertDialog(
            onDismissRequest = { showPayoutConfirm = false },
            containerColor = SurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Confirmar Solicitud de Cobro", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Se enviará una solicitud por ${String.format(Locale.US, "%.6f", stats.pendingXmr)} XMR hacia:\n${session.walletAddress.ifBlank { "Cuenta interna del pool (configura tu wallet al conectar)" }}",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rec = MiningEngine.requestPayout(session.walletAddress)
                        if (rec != null) {
                            lastPayoutBanner = "Solicitud ${rec.id} registrada correctamente."
                        }
                        showPayoutConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = DarkBackground)
                ) {
                    Text("CONFIRMAR")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPayoutConfirm = false }) {
                    Text("CANCELAR", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PayoutHistoryRow(record: PayoutRecord) {
    val statusColor = when (record.status) {
        PayoutStatus.PAID -> NeonGreen
        PayoutStatus.PROCESSING -> TechCyan
        PayoutStatus.PENDING -> AmberGold
    }
    val statusLabel = when (record.status) {
        PayoutStatus.PAID -> "PAGADO"
        PayoutStatus.PROCESSING -> "PROCESANDO"
        PayoutStatus.PENDING -> "PENDIENTE"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "${String.format(Locale.US, "%.6f", record.amountXmr)} XMR",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "${record.dateLabel} · ${record.destinationWallet}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                color = statusColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = statusLabel,
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${String.format(Locale.US, "%.1f", record.sharePercent)}% pool",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}
