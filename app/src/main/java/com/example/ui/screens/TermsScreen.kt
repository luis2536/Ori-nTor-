package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.example.model.Session
import com.example.security.SecurityManager
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import com.example.utils.PermissionsHelper

@Composable
fun TermsScreen(navController: NavController) {
    val context = LocalContext.current
    val security = remember { SecurityManager(context) }
    val sessionState by Session.state.collectAsState()

    var accepted by remember { mutableStateOf(false) }
    var permStatus by remember { mutableStateOf(PermissionsHelper.checkStatus(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permStatus = PermissionsHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permStatus = PermissionsHelper.checkStatus(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DarkBackground, SurfaceElevated, DarkBackground)
                )
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = "Acuerdo Legal",
                tint = NeonGreen,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Acuerdo de Red Cooperativa",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Versión ${SecurityManager.CURRENT_TERMS_VERSION} · Consentimiento Informado",
                    style = MaterialTheme.typography.labelSmall,
                    color = TechCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = TechCyan) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegalClause(
                        number = "1",
                        title = "Participación Voluntaria y Transparente",
                        body = "Autorizas de forma voluntaria que este dispositivo aporte capacidad de cómputo al proyecto cooperativo Orion Thor únicamente cuando tú actives el motor. No existe ejecución oculta ni cambios sin tu aprobación."
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    LegalClause(
                        number = "2",
                        title = "Seguridad de Hardware y Freno Térmico",
                        body = "La app monitorea batería, memoria y temperatura local para proteger tu equipo. Si la temperatura supera 43°C o la batería baja del 15% sin cargar, se aplica reducción automática de potencia."
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    LegalClause(
                        number = "3",
                        title = "Red Privada Tailscale y Telemetría Mínima",
                        body = "Para coordinar la pool central (Canaima Debian 13), solo se comparten datos técnicos: Worker ID, tasa de hash, shares aceptados, batería, temperatura y tu billetera de cobro si la configuras."
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    LegalClause(
                        number = "4",
                        title = "Reparto Proporcional (PPLNS) y Comisión",
                        body = "Las recompensas se calculan de forma proporcional a los shares válidos aportados por cada participante, descontando la comisión operativa configurada por el administrador para mantenimiento del servidor."
                    )
                    HorizontalDivider(color = GlassBorderSubtle)
                    LegalClause(
                        number = "5",
                        title = "Revocación y Control Total del Usuario",
                        body = "Puedes detener tu nodo, cambiar el límite de potencia (10%-100%) o desconectarte en cualquier momento sin penalizaciones. Tus datos locales se protegen con cifrado Keystore AES-256."
                    )
                }
            }

            // Runtime Permissions Setup Module
            GlassCard(modifier = Modifier.fillMaxWidth(), accentColor = AmberGold) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Permisos para Rendimiento Óptimo",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    PermissionRow(
                        icon = Icons.Default.NotificationsActive,
                        title = "Notificaciones de Estado",
                        subtitle = "Muestra si tu nodo está activo y alertas térmicas.",
                        granted = permStatus.notificationsGranted,
                        actionLabel = "PERMITIR",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )

                    PermissionRow(
                        icon = Icons.Default.BatterySaver,
                        title = "Optimización de Batería",
                        subtitle = "Evita cortes al sincronizar con la pool Tailscale.",
                        granted = permStatus.batteryUnrestricted,
                        actionLabel = "AJUSTAR",
                        onAction = {
                            PermissionsHelper.requestIgnoreBatteryOptimizations(context)
                        }
                    )

                    PermissionRow(
                        icon = Icons.Default.VpnLock,
                        title = "Enlace Tailscale VPN",
                        subtitle = if (permStatus.isVpnActive) "Túnel VPN activo en el dispositivo." else "Opcional: activa Tailscale para enlace cifrado.",
                        granted = permStatus.isVpnActive,
                        actionLabel = "ABRIR",
                        onAction = {
                            PermissionsHelper.openTailscaleOrVpnSettings(context)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = accepted,
                onCheckedChange = { accepted = it },
                modifier = Modifier.testTag("terms_accept_checkbox"),
                colors = CheckboxDefaults.colors(
                    checkedColor = NeonGreen,
                    uncheckedColor = GlassBorder,
                    checkmarkColor = DarkBackground
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "He leído y acepto los términos cooperativos, uso transparente de recursos y políticas de reparto.",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                security.recordTermsAcceptance(sessionState.workerId)
                Session.update { it.copy(termsAccepted = true) }
                val target = if (sessionState.isAdmin) "admin" else "miner"
                navController.navigate(target) {
                    popUpTo("login") { inclusive = true }
                }
            },
            enabled = accepted,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("terms_continue_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonGreen,
                contentColor = DarkBackground,
                disabledContainerColor = GlassPanel,
                disabledContentColor = TextTertiary
            )
        ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (sessionState.isAdmin) "ACEPTAR Y ABRIR PANEL MAESTRO" else "ACEPTAR Y ENTRAR A MI NODO",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LegalClause(number: String, title: String, body: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = DeepCyan,
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, color = TechCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun PermissionRow(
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) NeonGreen else TechCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 11.sp)
            }
        }
        if (granted) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Concedido",
                tint = NeonGreen,
                modifier = Modifier.padding(horizontal = 12.dp).size(22.dp)
            )
        } else {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = AmberGold, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
