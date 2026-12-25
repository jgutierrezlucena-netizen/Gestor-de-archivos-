package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ArchiveExtractMode
import com.example.data.model.ArchiveInspectionResult
import com.example.data.model.FileEntryEntity
import com.example.services.ArchiveService
import com.example.ui.theme.Amber500
import com.example.ui.theme.Rose500
import com.example.ui.util.formatFileSize
import com.example.ui.util.rememberImeBringIntoViewModifier

@Composable
fun ArchiveExplorerModal(
    archiveFiles: List<FileEntryEntity>,
    allFolders: List<FileEntryEntity>,
    targetEntry: FileEntryEntity?,
    inspection: ArchiveInspectionResult?,
    isInspecting: Boolean,
    progress: Float?,
    errorMessage: String?,
    allowVaultDestination: Boolean,
    onSelectArchive: (FileEntryEntity, String?) -> Unit,
    onBackToArchiveList: () -> Unit,
    onExtractArchive: (
        entry: FileEntryEntity,
        mode: ArchiveExtractMode,
        customParentId: String?,
        customInVault: Boolean,
        selectedPaths: Set<String>?,
        password: String?
    ) -> Unit,
    onCompressFolderOrExplorer: () -> Unit,
    onCancelExtraction: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var passwordInput by remember(targetEntry?.id) { mutableStateOf("") }
    var selectedPaths by remember(targetEntry?.id, inspection) { mutableStateOf<Set<String>>(emptySet()) }
    var showDestinationPicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .imePadding()
        ) {
            // Top accent bar matching app theme
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (targetEntry != null) onBackToArchiveList() else onDismiss()
                        },
                        modifier = Modifier.testTag("archive_modal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetEntry?.name ?: "Comprimido • Visor Universal",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (targetEntry != null) {
                                val fmt = inspection?.formatLabel ?: ArchiveService.detectArchiveFormatLabel(targetEntry.name)
                                "$fmt • ${formatFileSize(targetEntry.sizeBytes)}"
                            } else {
                                "ZIP, RAR, 7Z, TAR, GZ, BZ2, XZ, ISO, APK"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (targetEntry == null) {
                        TextButton(onClick = onDismiss) {
                            Text("Cerrar", color = Color.White)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("Salir", color = Color.White)
                        }
                    }
                }
            }

            if (progress != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Extrayendo archivos...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onCancelExtraction,
                                modifier = Modifier.testTag("cancel_extraction_modal_button")
                            ) {
                                Text("Cancelar")
                            }
                        }
                    }
                }
            }

            if (targetEntry == null) {
                // List all compressed archives found in the workspace
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Crear nuevo archivo .zip", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Soporta compresión rápida/máxima y clave AES-256",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(
                                    onClick = onCompressFolderOrExplorer,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Explorar")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Archivos comprimidos detectados (${archiveFiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (archiveFiles.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            ) {
                                Text(
                                    text = "No se encontraron archivos comprimidos (.zip, .tar.gz, .7z, .rar...). Importa uno o comprime archivos desde Explorar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(archiveFiles, key = { it.id }) { arch ->
                            val fmt = ArchiveService.detectArchiveFormatLabel(arch.name)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .clickable { onSelectArchive(arch, null) }
                                    .testTag("archive_list_item_${arch.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Amber500.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.FolderZip, contentDescription = null, tint = Amber500)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(arch.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = fmt,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = formatFileSize(arch.sizeBytes),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(Icons.Default.FolderOpen, contentDescription = "Abrir", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                // Inspecting & Extracting specific archive
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (inspection?.isPasswordProtected == true || errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = Amber500, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Contraseña del archivo comprimido", style = MaterialTheme.typography.titleSmall)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = passwordInput,
                                        onValueChange = { passwordInput = it },
                                        label = { Text("Clave (si está protegido)") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(rememberImeBringIntoViewModifier(extraBottomMargin = 48.dp))
                                    )
                                    Button(
                                        onClick = { onSelectArchive(targetEntry, passwordInput.ifBlank { null }) },
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Text("Abrir")
                                    }
                                }
                                if (errorMessage != null) {
                                    Text(errorMessage, color = Rose500, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    inspection?.note?.let { note ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Amber500.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Amber500.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Action Buttons Row
                    val canExtract = inspection != null && !inspection.requiresNativeEngine
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onExtractArchive(
                                        targetEntry,
                                        ArchiveExtractMode.SAME_FOLDER,
                                        null,
                                        false,
                                        selectedPaths.ifEmpty { null },
                                        passwordInput.ifBlank { null }
                                    )
                                },
                                enabled = canExtract && progress == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("archive_extract_here_button")
                            ) {
                                Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedPaths.isEmpty()) "Extraer aquí" else "Extraer (${selectedPaths.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onExtractArchive(
                                        targetEntry,
                                        ArchiveExtractMode.SUBFOLDER,
                                        null,
                                        false,
                                        selectedPaths.ifEmpty { null },
                                        passwordInput.ifBlank { null }
                                    )
                                },
                                enabled = canExtract && progress == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("archive_extract_subfolder_button")
                            ) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("En una carpeta", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = { showDestinationPicker = true },
                            enabled = canExtract && progress == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("archive_choose_destination_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Elegir carpeta de destino...")
                        }
                    }

                    // Entry browser header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val fileEntries = inspection?.entries.orEmpty()
                        Text(
                            text = "Contenido (${fileEntries.size} elementos)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (fileEntries.any { !it.isDirectory }) {
                            val selectablePaths = fileEntries.filter { !it.isDirectory }.map { it.path }.toSet()
                            TextButton(
                                onClick = {
                                    selectedPaths = if (selectedPaths.size == selectablePaths.size) emptySet() else selectablePaths
                                }
                            ) {
                                Text(if (selectedPaths.size == selectablePaths.size) "Desmarcar" else "Seleccionar todo")
                            }
                        }
                    }

                    if (isInspecting) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Analizando contenido del comprimido...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        val entries = inspection?.entries.orEmpty()
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(entries, key = { it.path }) { item ->
                                val isChecked = item.path in selectedPaths
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = !item.isDirectory) {
                                            selectedPaths = if (isChecked) selectedPaths - item.path else selectedPaths + item.path
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!item.isDirectory) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = {
                                                    selectedPaths = if (it) selectedPaths + item.path else selectedPaths - item.path
                                                }
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.width(12.dp))
                                        }
                                        Icon(
                                            imageVector = if (item.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                            contentDescription = null,
                                            tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.name.ifBlank { item.path }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (item.path != item.name) {
                                                Text(item.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (!item.isDirectory) {
                                            Text(
                                                text = formatFileSize(item.sizeBytes),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (item.isEncrypted) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Default.Lock, contentDescription = "Cifrado", tint = Amber500, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDestinationPicker && targetEntry != null) {
        DestinationPickerDialog(
            title = "Elegir carpeta destino",
            folders = allFolders,
            allowVault = allowVaultDestination,
            onSelectDestination = { parentId, inVault ->
                showDestinationPicker = false
                onExtractArchive(
                    targetEntry,
                    ArchiveExtractMode.CUSTOM_DESTINATION,
                    parentId,
                    inVault,
                    selectedPaths.ifEmpty { null },
                    passwordInput.ifBlank { null }
                )
            },
            onDismiss = { showDestinationPicker = false }
        )
    }
}

@Composable
fun ExtractionProgressDialog(
    label: String,
    progress: Float,
    onCancel: () -> Unit = {}
) {
    val pct = (progress.coerceIn(0f, 1f) * 100).toInt()
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("extraction_progress_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Unarchive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Procesando archivo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_extraction_button")
                    ) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}

