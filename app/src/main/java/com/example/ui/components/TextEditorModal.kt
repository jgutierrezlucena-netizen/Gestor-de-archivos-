package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Rose500
import com.example.ui.util.rememberImeBringIntoViewModifier
import com.example.ui.viewmodel.TextEditorTarget

@Composable
fun TextEditorModal(
    target: TextEditorTarget,
    onSave: (name: String, content: String, encryptAsMgenc: Boolean, password: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var fileName by remember(target) { mutableStateOf(target.initialName) }
    var content by remember(target) { mutableStateOf(target.initialContent) }
    var encryptOnSave by remember(target) { mutableStateOf(false) }
    var encPassword by remember { mutableStateOf("") }
    var showUnsavedConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = fileName != target.initialName || content != target.initialContent

    fun requestClose() {
        if (hasUnsavedChanges) showUnsavedConfirm = true else onDismiss()
    }

    BackHandler(onBack = ::requestClose)

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = ::requestClose,
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar editor")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (target.existingEntry == null) "Nueva nota / texto" else "Editar archivo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    val lineCount = if (content.isEmpty()) 0 else content.count { it == '\n' } + 1
                    Text(
                        text = "${content.length} caracteres • $lineCount líneas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        if (fileName.isBlank()) {
                            errorMsg = "Escribe un nombre de archivo"
                            return@Button
                        }
                        if (encryptOnSave && encPassword.length < 4) {
                            errorMsg = "Contraseña mínima de 4 caracteres para cifrar"
                            return@Button
                        }
                        onSave(fileName.trim(), content, encryptOnSave, encPassword.ifBlank { null })
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it; errorMsg = null },
                    label = { Text("Nombre del archivo (.txt, .json, .md)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 32.dp))
                        .testTag("editor_filename_input")
                )

                if (target.isProtectedContext) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Guardar además paquete .mgenc (AES-256-GCM)", style = MaterialTheme.typography.titleMedium)
                                        Text("Cifrado adicional con contraseña", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Switch(
                                    checked = encryptOnSave,
                                    onCheckedChange = { encryptOnSave = it; errorMsg = null }
                                )
                            }
                            if (encryptOnSave) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = encPassword,
                                    onValueChange = { encPassword = it; errorMsg = null },
                                    label = { Text("Contraseña de cifrado .mgenc") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 32.dp))
                                )
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Contenido") },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("editor_content_input")
                )
            }
        }
    }

    if (showUnsavedConfirm) {
        AlertDialog(
            onDismissRequest = { showUnsavedConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Cambios sin guardar") },
            text = { Text("Tienes cambios pendientes en el editor. ¿Deseas salir sin guardar?") },
            confirmButton = {
                Button(onClick = { showUnsavedConfirm = false; onDismiss() }) {
                    Text("Descartar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnsavedConfirm = false }) {
                    Text("Seguir editando")
                }
            }
        )
    }
}
