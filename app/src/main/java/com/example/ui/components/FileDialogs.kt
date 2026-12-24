package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthMethod
import com.example.data.model.ColorTag
import com.example.data.model.FileEntryEntity
import com.example.data.model.IntegrityCheckResult
import com.example.data.model.ZipCompressionLevel
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose500
import com.example.ui.util.formatDateTime
import com.example.ui.util.formatFileSize
import com.example.ui.util.rememberImeBringIntoViewModifier

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String = "Aceptar",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialog_text_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun CompressZipDialog(
    initialName: String,
    onConfirm: (zipName: String, level: ZipCompressionLevel, password: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var zipName by remember { mutableStateOf(initialName) }
    var level by remember { mutableStateOf(ZipCompressionLevel.NORMAL) }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Comprimir en ZIP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = zipName,
                    onValueChange = { zipName = it },
                    label = { Text("Nombre del archivo .zip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Nivel de compresión", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZipCompressionLevel.entries.forEach { opt ->
                        FilterChip(
                            selected = level == opt,
                            onClick = { level = opt },
                            label = { Text(opt.labelEs) }
                        )
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña AES-256 (opcional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (zipName.isNotBlank()) {
                        onConfirm(zipName.trim(), level, password.ifBlank { null })
                    }
                },
                enabled = zipName.isNotBlank(),
                modifier = Modifier.testTag("compress_zip_confirm_button")
            ) {
                Text("Comprimir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun PasswordPromptDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña AES-256-GCM") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (password.length >= 4) onConfirm(password) },
                enabled = password.length >= 4,
                modifier = Modifier.testTag("dialog_password_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ColorTagPickerDialog(
    currentTag: String?,
    onSelectTag: (ColorTag?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Etiqueta de color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorTag.entries.forEach { tag ->
                    val selected = currentTag == tag.name
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(tag.hex).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTag(tag) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(tag.hex))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(tag.labelEs, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                TextButton(
                    onClick = { onSelectTag(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Quitar etiqueta", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    count: Int,
    itemName: String?,
    onMoveToTrash: () -> Unit,
    onPermanentDeleteConfirmed: () -> Unit,
    onDismiss: () -> Unit
) {
    var deleteDirect by remember { mutableStateOf(false) }
    var secondStepConfirm by remember { mutableStateOf(false) }

    if (!secondStepConfirm) {
        val label = itemName?.let { "\"$it\"" } ?: "$count elemento(s)"
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Eliminar $label") },
            text = {
                Column {
                    Text(
                        text = if (deleteDirect) {
                            "Se sobrescribirán los datos y se borrarán de forma irreversible."
                        } else {
                            "Los elementos se moverán a la Papelera Segura para poder restaurarlos si lo necesitas."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteDirect = !deleteDirect }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = deleteDirect,
                            onCheckedChange = { deleteDirect = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Eliminar directamente (sin papelera)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (deleteDirect) secondStepConfirm = true else onMoveToTrash()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (deleteDirect) Rose500 else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("delete_first_confirm_button")
                ) {
                    Text(if (deleteDirect) "Continuar" else "Mover a Papelera")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        )
    } else {
        DoubleConfirmPermanentDeleteDialog(
            title = "Confirmación definitiva (2/2)",
            message = "Esta acción sobrescribirá los archivos en el almacenamiento y no se podrá deshacer. ¿Confirmas el borrado permanente?",
            onConfirm = onPermanentDeleteConfirmed,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun DoubleConfirmPermanentDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var stepTwo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (!stepTwo) title else "Última verificación",
                color = Rose500
            )
        },
        text = {
            Text(
                text = if (!stepTwo) message else "Pulsa «Destruir definitivamente» para ejecutar la sobrescritura segura ahora.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!stepTwo) stepTwo = true else onConfirm()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Rose500),
                modifier = Modifier.testTag("double_confirm_delete_button")
            ) {
                Text(if (!stepTwo) "Sí, continuar" else "Destruir definitivamente")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun FolderLockConfigDialog(
    folder: FileEntryEntity,
    onConfirmLock: (useCustom: Boolean, customSecret: String?, customMethod: AuthMethod?) -> Unit,
    onDismiss: () -> Unit
) {
    var useCustom by remember { mutableStateOf(false) }
    var customMethod by remember { mutableStateOf(AuthMethod.PIN_4) }
    var customSecret by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Bloquear \"${folder.name}\"") },
        text = {
            Column {
                Text(
                    text = "Las carpetas bloqueadas ocultan su conteo y exigen autenticación para abrir, mover, renombrar o compartir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { useCustom = false }
                        .padding(vertical = 4.dp)
                ) {
                    RadioButton(selected = !useCustom, onClick = { useCustom = false })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Usar PIN o huella principal", style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { useCustom = true }
                        .padding(vertical = 4.dp)
                ) {
                    RadioButton(selected = useCustom, onClick = { useCustom = true })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Asignar PIN o contraseña independiente", style = MaterialTheme.typography.bodyLarge)
                }

                if (useCustom) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuthMethod.entries.forEach { method ->
                            FilterChip(
                                selected = customMethod == method,
                                onClick = { customMethod = method; customSecret = ""; error = null },
                                label = {
                                    Text(
                                        when (method) {
                                            AuthMethod.PIN_4 -> "PIN 4"
                                            AuthMethod.PIN_6 -> "PIN 6"
                                            AuthMethod.PASSWORD -> "Clave"
                                        }
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customSecret,
                        onValueChange = {
                            val pinLen = customMethod.pinLength
                            customSecret = if (pinLen != null) {
                                it.filter { ch -> ch.isDigit() }.take(pinLen)
                            } else it
                            error = null
                        },
                        label = {
                            Text(
                                customMethod.pinLength?.let { "PIN de $it dígitos" }
                                    ?: "Contraseña independiente"
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("folder_custom_secret_input")
                    )
                    if (error != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(error!!, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (useCustom) {
                        val pinLen = customMethod.pinLength
                        if (pinLen != null && customSecret.length != pinLen) {
                            error = "El PIN debe tener $pinLen dígitos"
                            return@Button
                        }
                        if (pinLen == null && customSecret.length < 4) {
                            error = "Usa al menos 4 caracteres"
                            return@Button
                        }
                        onConfirmLock(true, customSecret, customMethod)
                    } else {
                        onConfirmLock(false, null, null)
                    }
                },
                modifier = Modifier.testTag("folder_lock_confirm_button")
            ) {
                Text("Bloquear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun FileDetailsDialog(
    entry: FileEntryEntity,
    readablePath: String,
    integrityResult: IntegrityCheckResult?,
    onVerifyIntegrity: (password: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val isPkg = entry.isEncryptedPackage ||
        entry.name.endsWith(".mgenc", true) ||
        entry.name.endsWith(".mgbak", true)
    var gcmPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Detalles e Integridad") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Nombre", entry.name)
                DetailRow("Ubicación", readablePath)
                DetailRow("Tipo", if (entry.isFolder) "Carpeta" else entry.mimeType)
                if (!entry.isFolder) {
                    DetailRow("Tamaño", formatFileSize(entry.sizeBytes))
                }
                DetailRow("Creado", formatDateTime(entry.createdAt))
                DetailRow("Modificado", formatDateTime(entry.modifiedAt))
                if (entry.sha256.isNotBlank()) {
                    Text("SHA-256 registrado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = entry.sha256,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!entry.isFolder) {
                    Spacer(modifier = Modifier.height(6.dp))
                    if (isPkg) {
                        OutlinedTextField(
                            value = gcmPassword,
                            onValueChange = { gcmPassword = it },
                            label = { Text("Contraseña para verificar tag GCM") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(rememberImeBringIntoViewModifier(extraBottomMargin = 56.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = { onVerifyIntegrity(gcmPassword.ifBlank { null }) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("details_verify_integrity_button")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verificar integridad")
                    }

                    if (integrityResult != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (integrityResult.isValid) Emerald500.copy(alpha = 0.14f) else Rose500.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (integrityResult.isValid) Emerald500.copy(alpha = 0.5f) else Rose500.copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (integrityResult.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (integrityResult.isValid) Emerald500 else Rose500
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = integrityResult.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DestinationPickerDialog(
    title: String,
    folders: List<FileEntryEntity>,
    allowVault: Boolean,
    onSelectDestination: (parentId: String?, inVault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDestination(null, false) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Raíz de Explorar (Inicio)")
                        }
                    }
                }
                if (allowVault) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDestination(null, true) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Bóveda Privada (Raíz)")
                            }
                        }
                    }
                }
                items(folders, key = { it.id }) { folder ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { onSelectDestination(folder.id, folder.inVault) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (folder.inVault) "Bóveda / ${folder.name}" else folder.name,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
                confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun BulkRenameDialog(
    count: Int,
    onConfirm: (baseName: String, prefix: String, suffix: String) -> Unit,
    onDismiss: () -> Unit
) {
    var baseName by remember { mutableStateOf("Archivo") }
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }

    val previewSample = "${prefix.trim()}${baseName.trim().ifBlank { "Archivo" }}_01${suffix.trim()}.ext"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Renombrado masivo ($count)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Asigna un nombre base, prefijo o sufijo con numeración secuencial automática.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    label = { Text("Nombre base (vacío conserva el original)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bulk_rename_base_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it },
                        label = { Text("Prefijo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = suffix,
                        onValueChange = { suffix = it },
                        label = { Text("Sufijo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Vista previa: $previewSample",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(baseName, prefix, suffix) },
                modifier = Modifier.testTag("bulk_rename_confirm_button")
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ImagesToPdfDialog(
    imageCount: Int,
    onConfirm: (pdfName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var pdfName by remember { mutableStateOf("Documento_Imagenes.pdf") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Convertir $imageCount imagen(es) a PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Generará un documento PDF real en esta carpeta con una página A4 por cada imagen seleccionada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pdfName,
                    onValueChange = { pdfName = it },
                    label = { Text("Nombre del archivo PDF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("images_to_pdf_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (pdfName.isNotBlank()) onConfirm(pdfName.trim()) },
                enabled = pdfName.isNotBlank(),
                modifier = Modifier.testTag("images_to_pdf_confirm_button")
            ) {
                Text("Crear PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
