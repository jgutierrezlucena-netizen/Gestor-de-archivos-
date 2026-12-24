package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.data.model.AuthChallenge
import com.example.data.model.AuthMethod
import com.example.data.model.SecuritySettings
import com.example.ui.theme.Rose500
import com.example.ui.util.rememberImeBringIntoViewModifier

@Composable
fun InitialSecuritySetupScreen(
    biometricAvailable: Boolean,
    onCompleteSetup: (secret: String, method: AuthMethod, enableBiometric: Boolean) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(AuthMethod.PIN_4) }
    var secret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var stepConfirm by remember { mutableStateOf(false) }
    var enableBiometric by remember { mutableStateOf(biometricAvailable) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Seguridad MiGestor",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Bienvenido a MiGestor",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Configura tu método de bloqueo inicial. Las credenciales se guardan únicamente como hash SHA-256.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuthMethod.entries.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = {
                            selectedMethod = method
                            secret = ""
                            confirmSecret = ""
                            stepConfirm = false
                            errorMsg = null
                        },
                        label = {
                            Text(
                                text = when (method) {
                                    AuthMethod.PIN_4 -> "PIN 4"
                                    AuthMethod.PIN_6 -> "PIN 6"
                                    AuthMethod.PASSWORD -> "Clave"
                                },
                                maxLines = 1
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_method_${method.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            val pinLen = selectedMethod.pinLength
            if (pinLen != null) {
                Text(
                    text = if (!stepConfirm) "Crea tu PIN de $pinLen dígitos" else "Confirma tu PIN",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                val activeText = if (!stepConfirm) secret else confirmSecret
                PinDotsRow(
                    pinLength = pinLen,
                    enteredCount = activeText.length,
                    hasError = errorMsg != null
                )
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Rose500
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                PinKeypad(
                    onDigitClick = { digit ->
                        errorMsg = null
                        if (!stepConfirm) {
                            if (secret.length < pinLen) {
                                val next = secret + digit
                                secret = next
                                if (next.length == pinLen) {
                                    stepConfirm = true
                                }
                            }
                        } else {
                            if (confirmSecret.length < pinLen) {
                                val next = confirmSecret + digit
                                confirmSecret = next
                                if (next.length == pinLen) {
                                    if (next == secret) {
                                        onCompleteSetup(secret, selectedMethod, enableBiometric)
                                    } else {
                                        errorMsg = "Los PIN no coinciden. Inténtalo de nuevo."
                                        secret = ""
                                        confirmSecret = ""
                                        stepConfirm = false
                                    }
                                }
                            }
                        }
                    },
                    onBackspaceClick = {
                        errorMsg = null
                        if (!stepConfirm) {
                            if (secret.isNotEmpty()) secret = secret.dropLast(1)
                        } else {
                            if (confirmSecret.isNotEmpty()) confirmSecret = confirmSecret.dropLast(1)
                            else stepConfirm = false
                        }
                    },
                    showBiometricButton = false,
                    onBiometricClick = {}
                )
            } else {
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it; errorMsg = null },
                    label = { Text("Contraseña alfanumérica (mín. 4 caracteres)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Mostrar u ocultar contraseña"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 72.dp))
                        .testTag("setup_password_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmSecret,
                    onValueChange = { confirmSecret = it; errorMsg = null },
                    label = { Text("Confirmar contraseña") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 72.dp))
                        .testTag("setup_password_confirm_input")
                )
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = errorMsg!!, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        when {
                            secret.length < 4 -> errorMsg = "Usa al menos 4 caracteres"
                            secret != confirmSecret -> errorMsg = "Las contraseñas no coinciden"
                            else -> onCompleteSetup(secret, AuthMethod.PASSWORD, enableBiometric)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("setup_password_save_button")
                ) {
                    Text("Guardar y comenzar")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Huella digital / Biometría", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (biometricAvailable) "Disponible en este dispositivo" else "Listo para sensores Android",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = enableBiometric,
                        onCheckedChange = { enableBiometric = it },
                        modifier = Modifier.testTag("setup_biometric_switch")
                    )
                }
            }
        }
    }
}

@Composable
fun GlobalLockScreen(
    settings: SecuritySettings,
    errorMessage: String?,
    lockoutRemainingSeconds: Int,
    biometricAvailable: Boolean,
    onSubmitSecret: (String) -> Unit,
    onLaunchBiometric: (FragmentActivity) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var pinBuffer by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val isLockedOut = lockoutRemainingSeconds > 0

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            pinBuffer = ""
        }
    }

    LaunchedEffect(settings.biometricEnabled, biometricAvailable, isLockedOut) {
        if (!isLockedOut && settings.biometricEnabled && biometricAvailable && activity != null) {
            onLaunchBiometric(activity)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "MiGestor bloqueado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "MiGestor Bloqueado",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Autentícate para acceder a tus archivos protegidos",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))
            if (isLockedOut) {
                LockoutCountdownBanner(remainingSeconds = lockoutRemainingSeconds)
                Spacer(modifier = Modifier.height(16.dp))
            }
            val pinLen = settings.authMethod.pinLength
            if (pinLen != null) {
                PinDotsRow(
                    pinLength = pinLen,
                    enteredCount = pinBuffer.length,
                    hasError = errorMessage != null || isLockedOut
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isLockedOut) {
                        "Acceso bloqueado temporalmente"
                    } else {
                        errorMessage ?: "Introduce tu ${settings.authMethod.labelEs.lowercase()}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorMessage != null || isLockedOut) Rose500 else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                PinKeypad(
                    onDigitClick = { digit ->
                        if (!isLockedOut && pinBuffer.length < pinLen) {
                            val next = pinBuffer + digit
                            pinBuffer = next
                            if (next.length == pinLen) {
                                onSubmitSecret(next)
                            }
                        }
                    },
                    onBackspaceClick = {
                        if (!isLockedOut && pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                    },
                    showBiometricButton = !isLockedOut && settings.biometricEnabled && biometricAvailable && activity != null,
                    onBiometricClick = {
                        if (!isLockedOut) activity?.let { onLaunchBiometric(it) }
                    }
                )
            } else {
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Contraseña de acceso") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Mostrar contraseña"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 72.dp))
                        .testTag("lock_password_input")
                )
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = errorMessage, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { onSubmitSecret(passwordInput) },
                    enabled = !isLockedOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("lock_password_unlock_button")
                ) {
                    Text(if (isLockedOut) "Bloqueado (${lockoutRemainingSeconds}s)" else "Desbloquear")
                }
                if (!isLockedOut && settings.biometricEnabled && biometricAvailable && activity != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onLaunchBiometric(activity) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("lock_biometric_button")
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Usar huella digital")
                    }
                }
            }
        }
    }
}

@Composable
fun AuthChallengeDialog(
    challenge: AuthChallenge,
    settings: SecuritySettings,
    errorMessage: String?,
    lockoutRemainingSeconds: Int,
    biometricAvailable: Boolean,
    onSubmitSecret: (String) -> Unit,
    onLaunchBiometric: (FragmentActivity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val effectiveMethod = challenge.customMethod ?: settings.authMethod
    var pinBuffer by remember(challenge) { mutableStateOf("") }
    var passwordInput by remember(challenge) { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val isLockedOut = lockoutRemainingSeconds > 0

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            pinBuffer = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .imePadding()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = challenge.title,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = challenge.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                if (isLockedOut) {
                    LockoutCountdownBanner(remainingSeconds = lockoutRemainingSeconds)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                val pinLen = effectiveMethod.pinLength
                if (pinLen != null) {
                    PinDotsRow(
                        pinLength = pinLen,
                        enteredCount = pinBuffer.length,
                        hasError = errorMessage != null || isLockedOut
                    )
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = errorMessage, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    PinKeypad(
                        onDigitClick = { digit ->
                            if (!isLockedOut && pinBuffer.length < pinLen) {
                                val next = pinBuffer + digit
                                pinBuffer = next
                                if (next.length == pinLen) {
                                    onSubmitSecret(next)
                                }
                            }
                        },
                        onBackspaceClick = {
                            if (!isLockedOut && pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                        },
                        showBiometricButton = !isLockedOut && challenge.allowBiometric && settings.biometricEnabled && biometricAvailable && activity != null,
                        onBiometricClick = {
                            if (!isLockedOut) activity?.let { onLaunchBiometric(it) }
                        }
                    )
                } else {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Contraseña") },
                        singleLine = true,
                        enabled = !isLockedOut,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Ver contraseña"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(rememberImeBringIntoViewModifier(extraBottomMargin = 64.dp))
                            .testTag("challenge_password_input")
                    )
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = errorMessage, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onSubmitSecret(passwordInput) },
                        enabled = !isLockedOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("challenge_confirm_button")
                    ) {
                        Text(if (isLockedOut) "Bloqueado (${lockoutRemainingSeconds}s)" else "Verificar")
                    }
                    if (!isLockedOut && challenge.allowBiometric && settings.biometricEnabled && biometricAvailable && activity != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onLaunchBiometric(activity) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Usar huella digital")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("challenge_cancel_button")
                ) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LockoutCountdownBanner(remainingSeconds: Int) {
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formatted = if (mins > 0) String.format("%d:%02d", mins, secs) else "${secs}s"
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Rose500.copy(alpha = 0.14f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Rose500.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .testTag("lockout_countdown_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Demasiados intentos fallidos",
                style = MaterialTheme.typography.titleMedium,
                color = Rose500
            )
            Text(
                text = "Espera $formatted para volver a intentarlo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
