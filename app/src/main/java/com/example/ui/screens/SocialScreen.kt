package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Session
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

data class SocialMessage(val id: String, val sender: String, val text: String, val isMe: Boolean)

@Composable
fun SocialScreen() {
    val sessionState by Session.state.collectAsState()
    var input by remember { mutableStateOf("") }
    val messages = remember {
        mutableStateListOf(
            SocialMessage("1", "CANAIMA_HOST", "Pool cooperativa activa vía Tailscale. Recuerden limitar la potencia si superan 42°C.", false),
            SocialMessage("2", "NODO_COOP_02", "Todo estable aquí en 65% con cargador conectado. Shares sincronizando bien.", false),
            SocialMessage("3", "NODO_COOP_03", "Activado el freno térmico automático en 43°C. Excelente la actualización.", false)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DarkBackground, SurfaceElevated, DarkBackground))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = "Comunidad cooperativa",
                tint = NeonGreen,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "COMUNIDAD ORION THOR",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Canal cooperativo · Proyecto de cómputo social",
                    style = MaterialTheme.typography.bodySmall,
                    color = TechCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Social Impact Goal Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentColor = AmberGold
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VolunteerActivism,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "META COOPERATIVA MENSUAL",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = NeonGreen.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "PPLNS",
                            color = NeonGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "El cómputo voluntario respalda infraestructura abierta y mantenimiento del servidor Canaima Debian 13, repartiendo ganancias proporcionalmente entre todos los nodos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                LinearProgressIndicator(
                    progress = { 0.62f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = NeonGreen,
                    trackColor = GlassBorderSubtle
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Progreso de ronda: 62%", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("Reparto transparente", color = TextTertiary, fontSize = 11.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Messages Feed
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isMe) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 280.dp),
                            horizontalAlignment = if (msg.isMe) Alignment.End else Alignment.Start
                        ) {
                            Text(
                                text = if (msg.isMe) sessionState.workerId.ifBlank { "Tú" } else msg.sender,
                                color = if (msg.isMe) NeonGreen else TechCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = if (msg.isMe) 12.dp else 4.dp,
                                    bottomEnd = if (msg.isMe) 4.dp else 12.dp
                                ),
                                color = if (msg.isMe) DeepCyan else SurfaceElevated
                            ) {
                                Text(
                                    text = msg.text,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("social_message_input"),
                placeholder = { Text("Escribe a la cooperativa...", color = TextTertiary) },
                colors = orionTextFieldColors(),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val trimmed = input.trim()
                    if (trimmed.isNotEmpty()) {
                        messages.add(SocialMessage(System.currentTimeMillis().toString(), "Tú", trimmed, true))
                        input = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("social_send_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = NeonGreen,
                    contentColor = DarkBackground
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar mensaje")
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}
