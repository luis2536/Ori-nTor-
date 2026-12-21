package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import com.example.model.ServerSyncState
import com.example.model.Session
import com.example.network.TailscalePoolClient
import com.example.security.BiometricHelper
import com.example.security.SecurityManager
import com.example.ui.components.GlassCard
import com.example.ui.components.OracleAnimatedCore
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(navController: NavController) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val security = remember { SecurityManager(context) }

    var workerAlias by remember { mutableStateOf(security.getWorkerId().ifBlank { "NODO_MINERO_01" }) }
    var tailscaleEndpoint by remember { mutableStateOf(security.getTailscaleEndpoint()) }
    var personalWallet by remember { mutableStateOf(security.getWalletAddress()) }
    var syncState by remember { mutableStateOf<ServerSyncState>(ServerSyncState.Idle) }

    // Hidden Admin Vault Gate (5 rapid taps on the Orion Thor core)
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastTapTimestamp by remember { mutableLongStateOf(0L) }
    var showAdminVaultDialog by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "bg_glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        DarkBackground,
                        Color(0xFF061A24),
                        DarkBackground
                    )
                )
            )
    ) {
        // Subtle ambient aura behind hero core
        Box(
            modifier = Modifier
                .size(340.dp)
                .align(Alignment.TopCenter)
                .offset(y = (-40).dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NeonGreen.copy(alpha = glowAlpha),
                            TechCyan.copy(alpha = glowAlpha * 0.4f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Secret-tap Orion Thor Core (5 taps unlocks protected Admin Vault)
            Box(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTimestamp > 1800L) {
                            secretTapCount = 1
                        } else {
                            secretTapCount++
                        }
                        lastTapTimestamp = now
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        if (secretTapCount >= 5) {
                            secretTapCount = 0
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            showAdminVaultDialog = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                OracleAnimatedCore(
                    size = 128.dp,
                    isActive = syncState is ServerSyncState.Connected
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "ORION THOR",
                style = MaterialTheme.typography.displayLarge,
                color = NeonGreen,
                letterSpacing = 2.sp
            )
            Text(
                text = "RED COOPERATIVA DE CÓMPUTO SOCIAL",
                style = MaterialTheme.typography.labelMedium,
                color = TechCyan,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtle Tailscale VPN badge
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = DeepCyan.copy(alpha = 0.7f),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VpnLock,
                        contentDescription = "Malla Tailscale",
                        tint = NeonGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (TailscalePoolClient.isTailscaleAddress(tailscaleEndpoint)) {
                            "TAILSCALE MESH DETECTADO"
                        } else {
                            "CONEXIÓN DIRECTA / LAN"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Public Miner Connection Card (Zero admin clutter!)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = NeonGreen
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Portal del Participante",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Conecta tu nodo al pool cooperativo",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = "Nodo Minero",
                            tint = NeonGreen,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    OutlinedTextField(
                        value = workerAlias,
                        onValueChange = { workerAlias = it.take(28) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("worker_id_input"),
                        label = { Text("Nombre de tu Nodo (Worker ID)") },
                        leadingIcon = {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = TechCyan)
                        },
                        singleLine = true,
                        colors = orionTextFieldColors()
                    )

                    OutlinedTextField(
                        value = tailscaleEndpoint,
                        onValueChange = {
                            tailscaleEndpoint = it
                            syncState = ServerSyncState.Idle
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tailscale_endpoint_input"),
                        label = { Text("Dirección Tailscale / Canaima") },
                        placeholder = { Text("100.64.0.10:8080") },
                        leadingIcon = {
                            Icon(Icons.Default.Hub, contentDescription = null, tint = TechCyan)
                        },
                        singleLine = true,
                        colors = orionTextFieldColors()
                    )

                    OutlinedTextField(
                        value = personalWallet,
                        onValueChange = { personalWallet = it.trim() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miner_wallet_input"),
                        label = { Text("Tu Billetera de Cobro (Opcional)") },
                        placeholder = { Text("Dirección XMR para tus pagos") },
                        leadingIcon = {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = AmberGold)
                        },
                        singleLine = true,
                        colors = orionTextFieldColors()
                    )

                    // Real Tailscale Health Check row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (dotColor, statusLabel) = when (val s = syncState) {
                            ServerSyncState.Idle -> TextTertiary to "Sin verificar conexión"
                            ServerSyncState.Checking -> AmberGold to "Probando enlace..."
                            is ServerSyncState.Connected -> NeonGreen to "${s.serverName} · ${s.latencyMs}ms"
                            is ServerSyncState.Unreachable -> AmberGold to "Offline (modo local listo)"
                        }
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
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = dotColor
                            )
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    syncState = ServerSyncState.Checking
                                    syncState = TailscalePoolClient.checkServerHealth(tailscaleEndpoint)
                                }
                            },
                            modifier = Modifier.testTag("test_tailscale_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NetworkCheck,
                                contentDescription = null,
                                tint = TechCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PROBAR", color = TechCyan, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Button(
                        onClick = {
                            val cleanWorker = workerAlias.trim().ifBlank { "NODO_MINERO_01" }
                            val cleanEndpoint = tailscaleEndpoint.trim().ifBlank { SecurityManager.DEFAULT_TAILSCALE_ENDPOINT }
                            security.saveWorkerId(cleanWorker)
                            security.saveTailscaleEndpoint(cleanEndpoint)
                            security.saveWalletAddress(personalWallet.trim())

                            Session.update {
                                it.copy(
                                    isAdmin = false,
                                    isAuthenticated = true,
                                    workerId = cleanWorker,
                                    tailscaleEndpoint = cleanEndpoint,
                                    walletAddress = personalWallet.trim(),
                                    termsAccepted = security.hasAcceptedTerms()
                                )
                            }

                            if (security.hasAcceptedTerms()) {
                                navController.navigate("miner") {
                                    popUpTo("login") { inclusive = false }
                                }
                            } else {
                                navController.navigate("terms")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("connect_miner_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkBackground
                        )
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CONECTAR Y PARTICIPAR",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Subtle legal footer & version tag
            Text(
                text = "Participación voluntaria • Sin ejecución oculta • Datos cifrados en Keystore",
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Orion Thor v2.1 • Syntropy Delta Ecosystem",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }

    if (showAdminVaultDialog) {
        AdminVaultDialog(
            security = security,
            onDismiss = { showAdminVaultDialog = false },
            onAuthenticated = {
                showAdminVaultDialog = false
                Session.update {
                    it.copy(
                        isAdmin = true,
                        isAuthenticated = true,
                        tailscaleEndpoint = security.getTailscaleEndpoint(),
                        workerId = "ADMIN_MASTER",
                        termsAccepted = security.hasAcceptedTerms()
                    )
                }
                if (security.hasAcceptedTerms()) {
                    navController.navigate("admin") {
                        popUpTo("login") { inclusive = true }
                    }
                } else {
                    navController.navigate("terms")
                }
            }
        )
    }
}

@Composable
private fun AdminVaultDialog(
    security: SecurityManager,
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val isFirstRunSetup = remember { !security.isAdminConfigured() }
    val biometricAvailable = remember { BiometricHelper.isBiometricAvailable(context) }

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableLongStateOf(security.getLockoutRemainingSeconds()) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000)
            lockoutSeconds = security.getLockoutRemainingSeconds()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                imageVector = if (isFirstRunSetup) Icons.Default.Shield else Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = if (isFirstRunSetup) NeonGreen else RedAlert,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (isFirstRunSetup) "Configuración Única Maestro" else "Bóveda de Administración",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isFirstRunSetup) {
                        "Define por única vez tu Clave Maestra. Se almacenará cifrada con PBKDF2-SHA256 en el Keystore del dispositivo."
                    } else {
                        "Área protegida exclusiva del administrador de la pool Tailscale."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMsg = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_vault_password_input"),
                    label = { Text(if (isFirstRunSetup) "Nueva Clave Maestra" else "Clave Maestra") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = lockoutSeconds == 0L,
                    colors = orionTextFieldColors()
                )

                if (isFirstRunSetup) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMsg = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirmar Clave Maestra") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = orionTextFieldColors()
                    )
                }

                AnimatedVisibility(visible = lockoutSeconds > 0L, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = "Bloqueo de seguridad activo: ${lockoutSeconds}s",
                        color = RedAlert,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                AnimatedVisibility(visible = errorMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = RedAlert,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (!isFirstRunSetup && biometricAvailable && activity != null && lockoutSeconds == 0L) {
                    OutlinedButton(
                        onClick = {
                            BiometricHelper.promptBiometric(
                                activity = activity,
                                title = "Acceso Administrador",
                                subtitle = "Verifica tu identidad para abrir la bóveda",
                                onSuccess = onAuthenticated,
                                onError = { errorMsg = it }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_biometric_button"),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechCyan)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = TechCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("USAR HUELLA / BIOMETRÍA", color = TechCyan, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isFirstRunSetup) {
                        when {
                            password.length < SecurityManager.MIN_ADMIN_KEY_LENGTH -> {
                                errorMsg = "Mínimo ${SecurityManager.MIN_ADMIN_KEY_LENGTH} caracteres."
                            }
                            password != confirmPassword -> {
                                errorMsg = "Las claves no coinciden."
                            }
                            security.configureAdminKey(password) -> {
                                onAuthenticated()
                            }
                            else -> {
                                errorMsg = "No se pudo guardar la clave."
                            }
                        }
                    } else {
                        when (val res = security.verifyAdminKey(password)) {
                            SecurityManager.AdminAuthResult.Success -> onAuthenticated()
                            SecurityManager.AdminAuthResult.NotConfigured -> errorMsg = "Bóveda no inicializada."
                            is SecurityManager.AdminAuthResult.InvalidKey -> {
                                errorMsg = "Clave incorrecta. Intentos restantes: ${res.attemptsRemaining}"
                            }
                            is SecurityManager.AdminAuthResult.LockedOut -> {
                                lockoutSeconds = res.secondsRemaining
                                errorMsg = "Demasiados intentos. Espera ${res.secondsRemaining}s."
                            }
                        }
                    }
                },
                enabled = lockoutSeconds == 0L,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFirstRunSetup) NeonGreen else RedAlert,
                    contentColor = if (isFirstRunSetup) DarkBackground else TextPrimary
                ),
                modifier = Modifier.testTag("admin_vault_confirm_button")
            ) {
                Text(if (isFirstRunSetup) "CREAR Y ENTRAR" else "DESBLOQUEAR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = TextSecondary)
            }
        }
    )
}

@Composable
fun orionTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonGreen,
    unfocusedBorderColor = GlassBorder,
    focusedLabelColor = NeonGreen,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = NeonGreen,
    focusedContainerColor = DarkBackground.copy(alpha = 0.55f),
    unfocusedContainerColor = DarkBackground.copy(alpha = 0.35f)
)
