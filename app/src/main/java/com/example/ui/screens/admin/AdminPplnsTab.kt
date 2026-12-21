package com.example.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PayoutRecord
import com.example.model.PayoutStatus
import com.example.model.PoolNode
import com.example.ui.components.AnimatedPieChart
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun AdminPplnsTab(
    nodes: List<PoolNode>,
    poolFeePercent: Float,
    poolBalanceXmr: Double,
    payouts: List<PayoutRecord>,
    onFeeChange: (Float) -> Unit,
    onApprovePayout: (String) -> Unit
) {
    val activeContributors = nodes.filter { it.sharesAccepted > 0 }
    val totalShares = activeContributors.sumOf { it.sharesAccepted }.coerceAtLeast(1)
    val feeAmountXmr = poolBalanceXmr * (poolFeePercent / 100.0)
    val distributableXmr = (poolBalanceXmr - feeAmountXmr).coerceAtLeast(0.0)

    val chartColors = listOf(NeonGreen, TechCyan, AmberGold, NeonMagenta, Color(0xFF56CCF2), Color(0xFFBB6BD9))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Pool Balance & Editable Fee
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "FONDO COOPERATIVO PPLNS",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                            Text(
                                text = String.format(Locale.US, "%.6f XMR", poolBalanceXmr),
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DeepCyan
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("COMISIÓN", color = TechCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format(Locale.US, "%.1f%%", poolFeePercent),
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Slider(
                        value = poolFeePercent,
                        onValueChange = onFeeChange,
                        valueRange = 0f..15f,
                        steps = 29,
                        modifier = Modifier.testTag("admin_pool_fee_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = NeonGreen,
                            inactiveTrackColor = GlassBorderSubtle
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "A repartir: ${String.format(Locale.US, "%.6f XMR", distributableXmr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonGreen
                        )
                        Text(
                            text = "Mantenimiento: ${String.format(Locale.US, "%.6f XMR", feeAmountXmr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Pie Chart Breakdown
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "DISTRIBUCIÓN PROPORCIONAL POR SHARES",
                        style = MaterialTheme.typography.labelMedium,
                        color = TechCyan
                    )

                    if (activeContributors.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimatedPieChart(
                                modifier = Modifier.size(120.dp),
                                values = activeContributors.map { it.sharesAccepted.toFloat() },
                                colors = chartColors,
                                animated = false
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeContributors.forEachIndexed { idx, node ->
                                    val shareRatio = node.sharesAccepted.toDouble() / totalShares.toDouble()
                                    val estXmr = distributableXmr * shareRatio
                                    val dotColor = chartColors.getOrElse(idx) { TechCyan }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = node.id,
                                                color = TextPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = String.format(Locale.US, "%.1f%%", shareRatio * 100.0),
                                                color = dotColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.5f", estXmr),
                                                color = TextTertiary,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Aún no hay shares registrados en la ronda actual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Payout Approval Queue
        item {
            Text(
                text = "SOLICITUDES Y HISTORIAL DE PAGOS (${payouts.size})",
                style = MaterialTheme.typography.labelMedium,
                color = AmberGold
            )
        }

        if (payouts.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No hay solicitudes de cobro pendientes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(payouts, key = { it.id }) { record ->
                PayoutApprovalRow(
                    record = record,
                    onApprove = { onApprovePayout(record.id) }
                )
            }
        }
    }
}

@Composable
private fun PayoutApprovalRow(
    record: PayoutRecord,
    onApprove: () -> Unit
) {
    val statusColor = when (record.status) {
        PayoutStatus.PAID -> NeonGreen
        PayoutStatus.PROCESSING -> TechCyan
        PayoutStatus.PENDING -> AmberGold
    }
    val statusLabel = when (record.status) {
        PayoutStatus.PAID -> "PAGADO"
        PayoutStatus.PROCESSING -> "EN PROCESO"
        PayoutStatus.PENDING -> "PENDIENTE"
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = statusColor.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "%.6f XMR", record.amountXmr),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${record.id} · ${record.dateLabel} · ${String.format(Locale.US, "%.1f%%", record.sharePercent)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    text = "Destino: ${record.destinationWallet}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    fontSize = 10.sp
                )
            }

            if (record.status != PayoutStatus.PAID) {
                FilledTonalButton(
                    onClick = onApprove,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("approve_payout_${record.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = NeonGreen.copy(alpha = 0.18f),
                        contentColor = NeonGreen
                    )
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("APROBAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "Pago aprobado",
                    tint = NeonGreen,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(24.dp)
                )
            }
        }
    }
}
