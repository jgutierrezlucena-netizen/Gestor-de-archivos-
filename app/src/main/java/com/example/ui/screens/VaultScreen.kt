package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FileEntryEntity
import com.example.ui.components.FileEntryListRow
import com.example.ui.theme.DarkAbyss
import com.example.ui.theme.FolderAmber
import com.example.ui.viewmodel.ClipboardState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    allFiles: List<FileEntryEntity>,
    vaultItems: List<FileEntryEntity>,
    hiddenFolders: List<FileEntryEntity>,
    currentVaultFolderId: String?,
    clipboard: ClipboardState?,
    hasVaultPinConfigured: Boolean,
    onConfigurePinClick: () -> Unit,
    onNavigateVaultFolder: (String?) -> Unit,
    onOpenVaultFolder: (FileEntryEntity) -> Unit,
    onOpenHiddenFolderInExplorer: (FileEntryEntity) -> Unit,
    onUnhideFolder: (FileEntryEntity) -> Unit,
    onOpenFile: (FileEntryEntity) -> Unit,
    onCreateFolderClick: () -> Unit,
    onNewNoteClick: () -> Unit,
    onImportMediaClick: () -> Unit,
    onImportDocsClick: () -> Unit,
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onPasteHere: () -> Unit,
    onShareEntries: (List<FileEntryEntity>) -> Unit,
    onToggleFavorite: (FileEntryEntity) -> Unit,
    onColorTagClick: (FileEntryEntity) -> Unit,
    onEditText: (FileEntryEntity) -> Unit,
    onEncryptOrDecrypt: (FileEntryEntity) -> Unit,
    onRestoreBackupEntry: (FileEntryEntity) -> Unit,
    onRenameEntry: (FileEntryEntity) -> Unit,
    onCopyIds: (List<String>) -> Unit,
    onMoveIds: (List<String>) -> Unit,
    onRestoreFromVault: (FileEntryEntity) -> Unit,
    onLockToggleFolder: (FileEntryEntity) -> Unit,
    onHideToggleFolder: (FileEntryEntity) -> Unit,
    onCompressIds: (List<String>) -> Unit,
    onExtractZip: (FileEntryEntity) -> Unit,
    onDetailsEntry: (FileEntryEntity) -> Unit,
    onDeleteIds: (List<String>) -> Unit,
    onLockVaultClick: () -> Unit
) {
    val byId = remember(allFiles) { allFiles.associateBy { it.id } }

    BackHandler(enabled = currentVaultFolderId != null) {
        val parentId = currentVaultFolderId?.let { byId[it]?.parentId }
        onNavigateVaultFolder(parentId)
    }

    val breadcrumbs = remember(currentVaultFolderId, allFiles) {
        val list = mutableListOf<FileEntryEntity>()
        var cur = currentVaultFolderId
        var guard = 0
        while (cur != null && guard < 32) {
            val f = byId[cur] ?: break
            list.add(0, f)
            cur = f.parentId
            guard++
        }
        list
    }

    val childCountMap = remember(allFiles) {
        allFiles.filter { !it.inTrash && it.inVault }
            .groupBy { it.parentId }
            .mapValues { it.value.size }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Card
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_vault_hero_1798132499805)
            } else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_vault_hero_1798132499805,
                    contentDescription = "Bóveda privada MiGestor",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    DarkAbyss.copy(alpha = 0.94f),
                                    DarkAbyss.copy(alpha = 0.78f),
                                    DarkAbyss.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bóveda Privada", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasVaultPinConfigured) {
                            "PIN activo • Archivos aislados, notas cifradas y carpetas ocultas."
                        } else {
                            "Sin PIN configurado • Añade un PIN para bloquear el acceso."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onLockVaultClick,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("vault_lock_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cerrar bóveda", color = Color.White, maxLines = 1)
                        }
                        Button(
                            onClick = onConfigurePinClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("vault_configure_pin_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasVaultPinConfigured) "Seguridad / Cambiar PIN" else "Configurar PIN",
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Actions Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onNewNoteClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nota")
                }
                OutlinedButton(onClick = onCreateFolderClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Carpeta")
                }
                OutlinedButton(onClick = onImportMediaClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Fotos")
                }
                OutlinedButton(onClick = onImportDocsClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Archivo")
                }
            }
        }

        // Encrypted Backup (.mgbak) Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportBackupClick,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("vault_export_backup_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Exportar .mgbak", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onRestoreBackupClick,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("vault_restore_backup_button")
                ) {
                    Icon(Icons.Default.RestorePage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restaurar .mgbak", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Clipboard Paste Banner into Vault
        if (clipboard != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(clipboard.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Button(onClick = onPasteHere, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mover/Pegar aquí")
                        }
                    }
                }
            }
        }

        // Breadcrumbs inside Vault
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (currentVaultFolderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clickable { onNavigateVaultFolder(null) }
                ) {
                    Text("Bóveda", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
                breadcrumbs.forEach { folder ->
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (folder.id == currentVaultFolderId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.clickable { onNavigateVaultFolder(folder.id) }
                    ) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Vault Files
        if (vaultItems.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "No hay archivos en esta ubicación de la Bóveda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(vaultItems, key = { it.id }) { entry ->
                FileEntryListRow(
                    entry = entry,
                    childCount = if (entry.isFolder) childCountMap[entry.id] ?: 0 else null,
                    isSelected = false,
                    selectionMode = false,
                    onClick = {
                        if (entry.isFolder) onOpenVaultFolder(entry) else onOpenFile(entry)
                    },
                    onLongClick = {},
                    onShareClick = { onShareEntries(listOf(entry)) },
                    onRenameClick = { onRenameEntry(entry) },
                    onCopyClick = { onCopyIds(listOf(entry.id)) },
                    onMoveClick = { onMoveIds(listOf(entry.id)) },
                    onToggleFavoriteClick = { onToggleFavorite(entry) },
                    onColorTagClick = { onColorTagClick(entry) },
                    onEditTextClick = { onEditText(entry) },
                    onEncryptOrDecryptClick = { onEncryptOrDecrypt(entry) },
                    onRestoreBackupClick = { onRestoreBackupEntry(entry) },
                    onLockToggleClick = { onLockToggleFolder(entry) },
                    onHideToggleClick = { onHideToggleFolder(entry) },
                    onZipClick = { onCompressIds(listOf(entry.id)) },
                    onExtractZipClick = { onExtractZip(entry) },
                    onRestoreFromVaultClick = { onRestoreFromVault(entry) },
                    onDetailsClick = { onDetailsEntry(entry) },
                    onDeleteClick = { onDeleteIds(listOf(entry.id)) }
                )
            }
        }

        // Hidden Items (Folders & Files) Section (never shown in decoy mode)
        if (hiddenFolders.isNotEmpty() && currentVaultFolderId == null) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Elementos ocultos (${hiddenFolders.size})", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = "Ocultos del Explorador y del buscador mientras permanezcan protegidos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(hiddenFolders, key = { "hidden_${it.id}" }) { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable {
                            if (entry.isFolder) onOpenHiddenFolderInExplorer(entry) else onOpenFile(entry)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (entry.isFolder) FolderAmber else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleMedium)
                            Text("Oculto • Toca para abrir", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onUnhideFolder(entry) }) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mostrar")
                        }
                    }
                }
            }
        }
    }
}
