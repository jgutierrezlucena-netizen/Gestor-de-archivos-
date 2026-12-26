package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AuthMethod
import com.example.ui.theme.Rose500
import com.example.ui.util.rememberImeBringIntoViewModifier
import kotlinx.coroutines.launch

private enum class VaultPinStep {
    VERIFY_CURRENT,
    ENTER_NEW,
    CONFIRM_NEW
}

@Composable
fun VaultPinSetupDialog(
    hasExistingCredential: Boolean,
    vaultProtectionEnabled: Boolean,
    currentMethod: AuthMethod,
    onVerifyCurrentSecret: suspend (String) -> Boolean,
    onSavePin: (secret: String, method: AuthMethod) -> Unit,
    onDisableVaultPin: () -> Unit,
    onDismiss: () -> Unit,
    titleOverride: String? = null,
    showDisableButton: Boolean = true
) {
    val scope = rememberCoroutineScope()
    val requiresCurrentCheck = hasExistingCredential

    var step by remember(requiresCurrentCheck) {
        mutableStateOf(if (requiresCurrentCheck) VaultPinStep.VERIFY_CURRENT else VaultPinStep.ENTER_NEW)
    }
    var selectedMethod by remember(currentMethod) {
        mutableStateOf(if (currentMethod == AuthMethod.PIN_6) AuthMethod.PIN_6 else AuthMethod.PIN_4)
    }
    var currentInput by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showCurrentPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    val pinLen = selectedMethod.pinLength ?: 4
    val isCurrentPasswordMode = step == VaultPinStep.VERIFY_CURRENT && currentMethod == AuthMethod.PASSWORD
    val currentPinLen = currentMethod.pinLength ?: 4

    fun verifyCurrent(secret: String) {
        if (isVerifying || secret.isEmpty()) return
        isVerifying = true
        errorMessage = null
        scope.launch {
            val ok = onVerifyCurrentSecret(secret)
            isVerifying = false
            if (ok) {
                currentInput = ""
                errorMessage = null
                step = VaultPinStep.ENTER_NEW
            } else {
                currentInput = ""
                errorMessage = "PIN o contraseña actual incorrectos"
            }
        }
    }

    fun handleSave() {
        when (step) {
            VaultPinStep.VERIFY_CURRENT -> {
                if (isCurrentPasswordMode) {
                    if (currentInput.isBlank()) {
                        errorMessage = "Introduce tu contraseña actual"
                    } else {
                        verifyCurrent(currentInput)
                    }
                } else {
                    if (currentInput.length != currentPinLen) {
                        errorMessage = "Introduce tu PIN actual de $currentPinLen dígitos"
                    } else {
                        verifyCurrent(currentInput)
                    }
                }
            }
            VaultPinStep.ENTER_NEW -> {
                if (newPin.length != pinLen) {
                    errorMessage = "Introduce un PIN de $pinLen dígitos"
                } else {
                    errorMessage = null
                    step = VaultPinStep.CONFIRM_NEW
                }
            }
            VaultPinStep.CONFIRM_NEW -> {
                when {
                    confirmPin.length != pinLen -> {
                        errorMessage = "Confirma los $pinLen dígitos del nuevo PIN"
                    }
                    confirmPin != newPin -> {
                        errorMessage = "Los PIN no coinciden. Inténtalo de nuevo."
                        confirmPin = ""
                    }
                    else -> {
                        onSavePin(newPin, selectedMethod)
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .imePadding()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .testTag("vault_pin_setup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (step == VaultPinStep.VERIFY_CURRENT) Icons.Default.Lock else Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val heading = titleOverride ?: when {
                    step == VaultPinStep.VERIFY_CURRENT -> "Verificar PIN actual"
                    hasExistingCredential -> "Cambiar PIN de la Bóveda"
                    else -> "Configurar PIN de la Bóveda"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                val subtitle = when (step) {
                    VaultPinStep.VERIFY_CURRENT -> "Ingresa tu credencial actual para cambiar o desactivar el PIN"
                    VaultPinStep.ENTER_NEW -> "Elige un PIN de $pinLen dígitos (guardado cifrado con SHA-256)"
                    VaultPinStep.CONFIRM_NEW -> "Vuelve a escribir los $pinLen dígitos para confirmar"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (step != VaultPinStep.VERIFY_CURRENT) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(AuthMethod.PIN_4, AuthMethod.PIN_6).forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = {
                                    selectedMethod = method
                                    newPin = ""
                                    confirmPin = ""
                                    step = VaultPinStep.ENTER_NEW
                                    errorMessage = null
                                },
                                label = {
                                    Text(
                                        text = if (method == AuthMethod.PIN_4) "4 dígitos" else "6 dígitos",
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vault_pin_len_${method.name}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isCurrentPasswordMode) {
                    OutlinedTextField(
                        value = currentInput,
                        onValueChange = { currentInput = it; errorMessage = null },
                        label = { Text("Contraseña actual") },
                        singleLine = true,
                        visualTransformation = if (showCurrentPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showCurrentPassword = !showCurrentPassword }) {
                                Icon(
                                    imageVector = if (showCurrentPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar u ocultar contraseña"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(rememberImeBringIntoViewModifier(extraBottomMargin = 72.dp))
                            .testTag("vault_current_password_input")
                    )
                } else {
                    val activeLen = if (step == VaultPinStep.VERIFY_CURRENT) currentPinLen else pinLen
                    val activeBuffer = when (step) {
                        VaultPinStep.VERIFY_CURRENT -> currentInput
                        VaultPinStep.ENTER_NEW -> newPin
                        VaultPinStep.CONFIRM_NEW -> confirmPin
                    }

                    PinDotsRow(
                        pinLength = activeLen,
                        enteredCount = activeBuffer.length,
                        hasError = errorMessage != null
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Rose500,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    PinKeypad(
                        onDigitClick = { digit ->
                            if (isVerifying) return@PinKeypad
                            errorMessage = null
                            when (step) {
                                VaultPinStep.VERIFY_CURRENT -> {
                                    if (currentInput.length < currentPinLen) {
                                        val next = currentInput + digit
                                        currentInput = next
                                        if (next.length == currentPinLen) {
                                            verifyCurrent(next)
                                        }
                                    }
                                }
                                VaultPinStep.ENTER_NEW -> {
                                    if (newPin.length < pinLen) {
                                        val next = newPin + digit
                                        newPin = next
                                        if (next.length == pinLen) {
                                            step = VaultPinStep.CONFIRM_NEW
                                        }
                                    }
                                }
                                VaultPinStep.CONFIRM_NEW -> {
                                    if (confirmPin.length < pinLen) {
                                        confirmPin += digit
                                    }
                                }
                            }
                        },
                        onBackspaceClick = {
                            if (isVerifying) return@PinKeypad
                            errorMessage = null
                            when (step) {
                                VaultPinStep.VERIFY_CURRENT -> {
                                    if (currentInput.isNotEmpty()) currentInput = currentInput.dropLast(1)
                                }
                                VaultPinStep.ENTER_NEW -> {
                                    if (newPin.isNotEmpty()) newPin = newPin.dropLast(1)
                                }
                                VaultPinStep.CONFIRM_NEW -> {
                                    if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                                    else step = VaultPinStep.ENTER_NEW
                                }
                            }
                        },
                        showBiometricButton = false,
                        onBiometricClick = {}
                    )
                }

                if (isCurrentPasswordMode && errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Rose500,
                        textAlign = TextAlign.Center
                    )
                }

                if (showDisableButton && hasExistingCredential && vaultProtectionEnabled && step != VaultPinStep.VERIFY_CURRENT) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDisableVaultPin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vault_pin_disable_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, tint = Rose500, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Desactivar PIN de la Bóveda", color = Rose500)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("vault_pin_cancel_button")
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = { handleSave() },
                        enabled = !isVerifying,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("vault_pin_save_button")
                    ) {
                        Text(
                            text = when (step) {
                                VaultPinStep.VERIFY_CURRENT -> if (isVerifying) "Verificando..." else "Verificar"
                                VaultPinStep.ENTER_NEW -> "Continuar"
                                VaultPinStep.CONFIRM_NEW -> "Guardar"
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
