package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

@Composable
fun LoginScreen(navController: NavController) {
    var selectedRole by remember { mutableIntStateOf(0) } // 0: Administrador, 1: Minero Esclavo
    var accessKey by remember { mutableStateOf("") }
    var workerAlias by remember { mutableStateOf("NODO_MINERO_01") }
    var canaimaServerIp by remember { mutableStateOf("192.168.1.100:8080") }
    var minerWallet by remember { mutableStateOf("4ABrvvRuNXzKk7LNXAuDAadmt4zuoCEVu5KWVypxLnN5Wvoc5nLvmB4K86uwaM9GXjg1Vjh4Syn6C7FJVfwBZ94nJbX3hoB") }

    // Simple pulse animation for "scanning network" effect
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.Center
    ) {
        // Mock network scan background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(2.dp, if (selectedRole == 0) RedAlert.copy(alpha = alpha) else NeonGreen.copy(alpha = alpha), RoundedCornerShape(16.dp))
                .padding(16.dp)
        )

        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                com.example.ui.components.OracleAnimatedCore(
                    modifier = Modifier.padding(bottom = 12.dp),
                    size = 100.dp,
                    isActive = false
                )
                Text(
                    text = "ORION THOR • CEREBRO",
                    color = if (selectedRole == 0) RedAlert else NeonGreen,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = if (selectedRole == 0) "CENTRALIZADOR & POOL MASTER" else "TERMINAL MINERO ESCLAVO",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Selector de Rol (Administrador vs Minero)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassBorder.copy(alpha = 0.3f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selectedRole == 0) RedAlert.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { selectedRole = 0 }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = if (selectedRole == 0) RedAlert else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ADMIN (POOL)", color = if (selectedRole == 0) RedAlert else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selectedRole == 1) NeonGreen.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { selectedRole = 1 }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = if (selectedRole == 1) NeonGreen else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("MINERO CLIENTE", color = if (selectedRole == 1) NeonGreen else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (selectedRole == 0) {
                    // Formulario de Administrador
                    OutlinedTextField(
                        value = accessKey,
                        onValueChange = { accessKey = it },
                        label = { Text("Clave Maestra de Administrador", color = TextSecondary, fontSize = 12.sp) },
                        placeholder = { Text("Ingrese clave maestra (ej: admin)", color = TextSecondary.copy(alpha = 0.5f), fontSize = 12.sp) },
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RedAlert,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = RedAlert
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Acceso a: Pool Canaima Debian 13, partición de ganancias, monitoreo de esclavos y C&C.",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            com.example.model.Session.isAdmin = accessKey == "admin" || accessKey.isNotBlank()
                            com.example.model.Session.currentKey = accessKey
                            navController.navigate("terms")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RedAlert)
                    ) {
                        Text("AUTENTICAR COMO ADMINISTRADOR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    // Formulario de Minero Esclavo
                    OutlinedTextField(
                        value = workerAlias,
                        onValueChange = { workerAlias = it },
                        label = { Text("Identificador de Minero (Worker ID)", color = TextSecondary, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonGreen,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = NeonGreen
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = canaimaServerIp,
                        onValueChange = { canaimaServerIp = it },
                        label = { Text("Servidor Pool Canaima (IP:Puerto)", color = TextSecondary, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TechCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = TechCyan
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            com.example.model.Session.isAdmin = false
                            com.example.model.Session.currentKey = workerAlias
                            navController.navigate("miner")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                    ) {
                        Text("CONECTAR A LA POOL Y MINAR", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
