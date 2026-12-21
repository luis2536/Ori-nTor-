package com.example.ui.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NodeStatus
import com.example.model.PoolNode
import com.example.model.ServerSyncState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun AdminNodesTab(
    nodes: List<PoolNode>,
    syncState: ServerSyncState,
    onPingPool: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleThrottle: (String) -> Unit,
    onToggleDisconnect: (String) -> Unit,
    onAddTestNode: () -> Unit
) {
    val totalHashrate = nodes.filter { it.status != NodeStatus.OFFLINE }.sumOf { it.hashRateHs }
    val activeCount = nodes.count { it.status == NodeStatus.ONLINE }
    val throttledCount = nodes.count { it.status == NodeStatus.THROTTLED }
    val totalShares = nodes.sumOf { it.sharesAccepted }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // KPI Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminKpiCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Speed,
                    label = "HASHRATE POOL",
                    value = String.format(Locale.US, "%.2f kH/s", totalHashrate / 1000.0),
                    subValue = "$totalShares shares",
                    accent = NeonGreen
                )
                AdminKpiCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Hub,
                    label = "NODOS ACTIVOS",
                    value = "$activeCount / ${nodes.size}",
                    subValue = if (throttledCount > 0) "$throttledCount freno térmico" else "Flota estable",
                    accent = if (throttledCount > 0) AmberGold else TechCyan
                )
            }
        }

        // Tailscale Live Sync Status Pill
        item {
            val (badgeColor, badgeText) = when (syncState) {
                is ServerSyncState.Idle -> TextTertiary to "Sin prueba reciente — toca SINCRONIZAR"
                is ServerSyncState.Checking -> TechCyan to "Consultando servidor Canaima vía Tailscale..."
                is ServerSyncState.Connected -> NeonGreen to "En línea: ${syncState.serverName} · ${syncState.latencyMs} ms"
                is ServerSyncState.Unreachable -> AmberGold to "Modo local activo (${syncState.reason})"
            }
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = badgeColor
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (syncState) {
                            is ServerSyncState.Connected -> Icons.Default.CloudDone
                            is ServerSyncState.Checking -> Icons.Default.Sync
                            else -> Icons.Default.CloudOff
                        },
                        contentDescription = "Estado Tailscale",
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Toolbar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onPingPool,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_ping_pool_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = DeepCyan,
                        contentColor = TechCyan
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PING", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = onSyncNow,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_sync_pool_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = NeonGreen.copy(alpha = 0.16f),
                        contentColor = NeonGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SINCRONIZAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = onAddTestNode,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_add_node_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SurfaceElevated,
                        contentColor = TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Registrar nodo", modifier = Modifier.size(18.dp))
                }
            }
        }

        item {
            Text(
                text = "FLOTA COOPERATIVA (${nodes.size})",
                style = MaterialTheme.typography.labelMedium,
                color = TechCyan,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(nodes, key = { it.id }) { node ->
            PoolNodeCard(
                node = node,
                onToggleThrottle = { onToggleThrottle(node.id) },
                onToggleDisconnect = { onToggleDisconnect(node.id) }
            )
        }
    }
}

@Composable
private fun AdminKpiCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    subValue: String,
    accent: androidx.compose.ui.graphics.Color
) {
    GlassCard(modifier = modifier, accentColor = accent) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, color = accent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subValue, color = TextTertiary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PoolNodeCard(
    node: PoolNode,
    onToggleThrottle: () -> Unit,
    onToggleDisconnect: () -> Unit
) {
    val statusColor = when (node.status) {
        NodeStatus.ONLINE -> NeonGreen
        NodeStatus.THROTTLED -> AmberGold
        NodeStatus.OFFLINE -> RedAlert
    }
    val statusLabel = when (node.status) {
        NodeStatus.ONLINE -> "ACTIVO"
        NodeStatus.THROTTLED -> "LIMITADO"
        NodeStatus.OFFLINE -> "INACTIVO"
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = statusColor.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = node.id,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (node.termsAccepted) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Términos aceptados",
                                tint = NeonGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = "${node.tailscaleIp} · ${node.region} · ${node.walletShort}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                NodeMetricChip("HASH", "${node.hashRateHs} H/s", if (node.hashRateHs > 0) NeonGreen else TextTertiary)
                NodeMetricChip("SHARES", "${node.sharesAccepted}", TechCyan)
                NodeMetricChip(
                    "TEMP",
                    if (node.status == NodeStatus.OFFLINE) "--" else "${node.tempCelsius}°C",
                    if (node.tempCelsius >= 43) RedAlert else TextPrimary
                )
                NodeMetricChip(
                    "BAT",
                    if (node.status == NodeStatus.OFFLINE) "--" else "${node.batteryPercent}%",
                    if (node.batteryPercent in 1..20) AmberGold else TextPrimary
                )
                NodeMetricChip("LIM", "${node.powerLimitPercent}%", TextSecondary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (node.status != NodeStatus.OFFLINE) {
                    TextButton(
                        onClick = onToggleThrottle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("node_throttle_${node.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (node.status == NodeStatus.THROTTLED) "LIBERAR" else "LIMITAR",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                TextButton(
                    onClick = onToggleDisconnect,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("node_toggle_${node.id}")
                ) {
                    Icon(
                        imageVector = if (node.status == NodeStatus.OFFLINE) Icons.Default.PlayArrow else Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (node.status == NodeStatus.OFFLINE) NeonGreen else RedAlert,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (node.status == NodeStatus.OFFLINE) "RECONECTAR" else "DESCONECTAR",
                        color = if (node.status == NodeStatus.OFFLINE) NeonGreen else RedAlert,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeMetricChip(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
