package com.example.ui.screens.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LogLevel
import com.example.model.PoolLogEntry
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

@Composable
fun AdminLogsTab(
    logs: List<PoolLogEntry>,
    onQuickAction: (String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<LogLevel?>(null) }

    val filteredLogs = remember(logs, selectedFilter) {
        if (selectedFilter == null) logs else logs.filter { it.level == selectedFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("TODOS (${logs.size})", fontSize = 11.sp) },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
            LogLevel.entries.forEach { level ->
                val count = logs.count { it.level == level }
                FilterChip(
                    selected = selectedFilter == level,
                    onClick = { selectedFilter = level },
                    label = { Text("${level.name} ($count)", fontSize = 11.sp) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        // Quick Actions Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val actions = listOf(
                "PING_POOL" to Icons.Default.NetworkPing,
                "SYNC_NOW" to Icons.Default.Sync,
                "THERMAL_AUDIT" to Icons.Default.Thermostat,
                "CLEAR_LOGS" to Icons.Default.DeleteSweep
            )
            actions.forEach { (cmd, icon) ->
                AssistChip(
                    onClick = { onQuickAction(cmd) },
                    label = { Text(cmd, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = TechCyan) },
                    leadingIcon = { Icon(icon, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("log_cmd_$cmd"),
                    colors = AssistChipDefaults.assistChipColors(containerColor = SurfaceElevated),
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = GlassBorderSubtle)
                )
            }
        }

        // Log Stream Card
        GlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            accentColor = TechCyan
        ) {
            if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No hay eventos para este filtro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        val levelColor = when (entry.level) {
                            LogLevel.INFO -> TechCyan
                            LogLevel.SYNC -> NeonGreen
                            LogLevel.WARN -> AmberGold
                            LogLevel.ERROR -> RedAlert
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = levelColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = entry.tag,
                                    color = levelColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.message,
                                    color = TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = entry.time,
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
    }
}
