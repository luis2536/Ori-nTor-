package com.example.ui.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ServerSyncState
import com.example.network.TailscalePoolClient
import com.example.security.BiometricHelper
import com.example.security.SecurityManager
import com.example.ui.components.GlassCard
import com.example.ui.screens.orionTextFieldColors
import com.example.ui.theme.*
import com.example.utils.DeviceTelemetry
import java.util.Locale

@Composable
fun AdminSystemTab(
    endpoint: String,
    syncState: ServerSyncState,
    biometricEnabled: Boolean,
    onEndpointChange: (String) -> Unit,
    onTestAndSaveEndpoint: (String) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onKeyRotated: () -> Unit
) {
    val context = LocalContext.current
    val security = remember { SecurityManager(context) }
    val snap = remember { DeviceTelemetry.capture(context) }
    val isTailscale = TailscalePoolClient.isTailscaleAddress(endpoint)
    val canUseBiometric = remember { BiometricHelper.isBiometricAvailable(context) }

    var showRotateKeyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Canaima Debian 13 + Tailscale Endpoint Config
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = TechCyan, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SERVIDOR CANAIMA (DEBIAN 13)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isTailscale) NeonGreen.copy(alpha = 0.16f) else AmberGold.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isTailscale) "TAILSCALE" else "LAN/URL",
                                color = if (isTailscale) NeonGreen else AmberGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = onEndpointChange,
                        label = { Text("IP Tailscale o MagicDNS") },
                        placeholder = { Text("http://100.x.y.z:8080") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_endpoint_input"),
                        colors = orionTextFieldColors()
                    )

                    Button(
                        onClick = { onTestAndSaveEndpoint(endpoint) },
                        enabled = syncState !is ServerSyncState.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_test_endpoint_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkBackground
                        )
                    ) {
                        if (syncState is ServerSyncState.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = DarkBackground,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GUARDAR Y PROBAR /api/pool/stats", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    if (syncState is ServerSyncState.Connected) {
                        Text(
                            text = "Conectado (${syncState.latencyMs} ms) · Nodos remotos: ${syncState.remoteActiveCount} · Minado: ${String.format(Locale.US, "%.6f", syncState.remoteTotalMinedXmr)} XMR",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonGreen
                        )
                    } else if (syncState is ServerSyncState.Unreachable) {
                        Text(
                            text = "Sin respuesta: ${syncState.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold
                        )
                    }
                }
            }
        }

        // Local Admin Device Telemetry
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = NeonGreen) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TELEMETRÍA DEL DISPOSITIVO ADMINISTRADOR",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonGreen
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SystemStat("CPU CORES", "${snap.cpuCores}", TechCyan)
                        SystemStat("RAM USO", String.format(Locale.US, "%.0f%%", snap.ramUsedPercent), NeonGreen)
                        SystemStat("BATERÍA", "${snap.batteryPercent}%", if (snap.batteryPercent <= 20) AmberGold else NeonGreen)
                        SystemStat("TEMP", String.format(Locale.US, "%.1f°C", snap.batteryTempCelsius), if (snap.batteryTempCelsius >= 43f) RedAlert else TextPrimary)
                    }
                }
            }
        }

        // Security Vault Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BÓVEDA MAESTRA & SEGURIDAD",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    // Biometric Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Acceso Biométrico",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (canUseBiometric) "Permite desbloquear la bóveda oculta con huella o rostro." else "No disponible en este dispositivo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = biometricEnabled && canUseBiometric,
                            enabled = canUseBiometric,
                            onCheckedChange = onBiometricToggle,
                            modifier = Modifier.testTag("admin_biometric_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DarkBackground,
                                checkedTrackColor = NeonGreen
                            )
                        )
                    }

                    HorizontalDivider(color = GlassBorderSubtle)

                    // Rotate Admin Key button
                    OutlinedButton(
                        onClick = { showRotateKeyDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_rotate_key_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ROTAR CLAVE MAESTRA", color = AmberGold, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = GlassBorderSubtle)

                    // Security Safeguards Checklist
                    SecurityCheckRow("Almacenamiento cifrado Keystore AES-256 activo")
                    SecurityCheckRow("Clave maestra protegida con PBKDF2-HMAC-SHA256")
                    SecurityCheckRow("Bloqueo automático tras 5 intentos fallidos (60s)")
                    SecurityCheckRow("Consentimiento legal v${SecurityManager.CURRENT_TERMS_VERSION} auditado")
                }
            }
        }
    }

    if (showRotateKeyDialog) {
        RotateMasterKeyDialog(
            security = security,
            onDismiss = { showRotateKeyDialog = false },
            onSuccess = {
                showRotateKeyDialog = false
                onKeyRotated()
            }
        )
    }
}

@Composable
private fun SystemStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SecurityCheckRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = NeonGreen,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun RotateMasterKeyDialog(
    security: SecurityManager,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var currentKey by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    var confirmKey by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LockReset, contentDescription = null, tint = AmberGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rotar Clave Maestra", color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentKey,
                    onValueChange = { currentKey = it; errorMsg = null },
                    label = { Text("Clave actual") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = orionTextFieldColors()
                )
                OutlinedTextField(
                    value = newKey,
                    onValueChange = { newKey = it; errorMsg = null },
                    label = { Text("Nueva clave (mín. ${SecurityManager.MIN_ADMIN_KEY_LENGTH})") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = orionTextFieldColors()
                )
                OutlinedTextField(
                    value = confirmKey,
                    onValueChange = { confirmKey = it; errorMsg = null },
                    label = { Text("Confirmar nueva clave") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = orionTextFieldColors()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = RedAlert, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        newKey.length < SecurityManager.MIN_ADMIN_KEY_LENGTH ->
                            errorMsg = "La nueva clave debe tener al menos ${SecurityManager.MIN_ADMIN_KEY_LENGTH} caracteres."
                        newKey != confirmKey ->
                            errorMsg = "Las claves nuevas no coinciden."
                        security.rotateAdminKey(currentKey, newKey) ->
                            onSuccess()
                        else ->
                            errorMsg = "Clave actual incorrecta o bloqueo temporal activo."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = DarkBackground)
            ) {
                Text("ACTUALIZAR", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = TextSecondary)
            }
        }
    )
}
