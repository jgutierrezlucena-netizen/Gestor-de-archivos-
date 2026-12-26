package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ColorTag
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.services.ArchiveService
import com.example.ui.theme.Amber500
import com.example.ui.theme.Cyan500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.FolderAmber
import com.example.ui.theme.Rose500
import com.example.ui.theme.ToolPurple
import com.example.ui.theme.ToolYellow
import com.example.ui.util.formatFileSize
import com.example.ui.util.formatShortDate
import java.io.File

@Composable
fun fileIconAndColor(entry: FileEntryEntity): Pair<ImageVector, Color> {
    val primary = MaterialTheme.colorScheme.primary
    if (entry.isFolder) {
        return Icons.Default.Folder to primary
    }
    if (entry.isEncryptedPackage || entry.name.endsWith(".mgenc", true) || entry.name.endsWith(".mgbak", true)) {
        return Icons.Default.EnhancedEncryption to primary
    }
    return when (entry.category) {
        FileCategory.IMAGES.name -> Icons.Default.Image to primary.copy(alpha = 0.88f)
        FileCategory.VIDEOS.name -> Icons.Default.VideoFile to primary.copy(alpha = 0.94f)
        FileCategory.AUDIO.name -> Icons.Default.AudioFile to primary.copy(alpha = 0.82f)
        FileCategory.APKS.name -> Icons.Default.Android to primary
        FileCategory.ARCHIVES.name -> Icons.Default.FolderZip to primary.copy(alpha = 0.86f)
        FileCategory.DOCUMENTS.name -> Icons.Default.Description to primary
        else -> Icons.Default.InsertDriveFile to primary.copy(alpha = 0.72f)
    }
}

fun isEditableTextFile(entry: FileEntryEntity): Boolean {
    if (entry.isFolder || entry.isEncryptedPackage) return false
    val lower = entry.name.lowercase()
    return entry.mimeType.startsWith("text/") ||
        entry.mimeType == "application/json" ||
        lower.endsWith(".txt") || lower.endsWith(".json") ||
        lower.endsWith(".md") || lower.endsWith(".log") ||
        lower.endsWith(".csv") || lower.endsWith(".xml")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileEntryListRow(
    entry: FileEntryEntity,
    childCount: Int?,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShareClick: () -> Unit,
    onRenameClick: () -> Unit,
    onCopyClick: () -> Unit,
    onMoveClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit = {},
    onColorTagClick: () -> Unit = {},
    onEditTextClick: () -> Unit = {},
    onEncryptOrDecryptClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onLockToggleClick: () -> Unit,
    onHideToggleClick: () -> Unit,
    onZipClick: () -> Unit,
    onExtractZipClick: () -> Unit,
    onExtractHereClick: () -> Unit = {},
    onExtractToFolderClick: () -> Unit = {},
    onRestoreFromVaultClick: (() -> Unit)? = null,
    onDetailsClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, tint) = fileIconAndColor(entry)
    val tagObj = remember(entry.colorTag) { ColorTag.entries.find { it.name == entry.colorTag } }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("file_row_${entry.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = if (onToggleSelect != null) 34.dp else 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    val showThumbnail = !entry.isFolder && !entry.inTrash &&
                        entry.mimeType.startsWith("image/") && entry.diskPath != null
                    val showApkIcon = !entry.isFolder && !entry.inTrash &&
                        isApkFilename(entry.name) && entry.diskPath != null
                    if (showThumbnail) {
                        AsyncImage(
                            model = File(entry.diskPath!!),
                            contentDescription = entry.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp)
                        )
                    } else if (showApkIcon) {
                        ApkIconOrFallback(
                            diskPath = entry.diskPath,
                            contentDescription = entry.name,
                            fallbackTint = tint,
                            iconSize = 44.dp,
                            cornerRadius = 10.dp
                        )
                    } else {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                    }
                    if (entry.isLocked) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Carpeta bloqueada", tint = Amber500, modifier = Modifier.size(12.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (entry.isFavorite) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Default.Star, contentDescription = "Favorito", tint = Amber500, modifier = Modifier.size(15.dp))
                        }
                        if (entry.isHidden) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Default.VisibilityOff, contentDescription = "Oculto", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (tagObj != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(tagObj.hex).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = tagObj.labelEs,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(tagObj.hex),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        val subtitle = when {
                            entry.isFolder && entry.isLocked -> "Carpeta protegida"
                            entry.isFolder -> "${childCount ?: 0} elem. • ${formatShortDate(entry.modifiedAt)}"
                            else -> "${formatFileSize(entry.sizeBytes)} • ${formatShortDate(entry.modifiedAt)}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (entry.isLocked) Amber500 else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!selectionMode) {
                    if (!entry.isFolder && !entry.inTrash) {
                        IconButton(
                            onClick = onShareClick,
                            modifier = Modifier.testTag("share_btn_${entry.id}")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Compartir ${entry.name}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("menu_btn_${entry.id}")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Opciones de ${entry.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FileContextDropdown(
                            expanded = menuExpanded,
                            entry = entry,
                            onDismiss = { menuExpanded = false },
                            onShareClick = onShareClick,
                            onRenameClick = onRenameClick,
                            onCopyClick = onCopyClick,
                            onMoveClick = onMoveClick,
                            onToggleFavoriteClick = onToggleFavoriteClick,
                            onColorTagClick = onColorTagClick,
                            onEditTextClick = onEditTextClick,
                            onEncryptOrDecryptClick = onEncryptOrDecryptClick,
                            onRestoreBackupClick = onRestoreBackupClick,
                            onLockToggleClick = onLockToggleClick,
                            onHideToggleClick = onHideToggleClick,
                            onZipClick = onZipClick,
                            onExtractZipClick = onExtractZipClick,
                            onExtractHereClick = onExtractHereClick,
                            onExtractToFolderClick = onExtractToFolderClick,
                            onRestoreFromVaultClick = onRestoreFromVaultClick,
                            onDetailsClick = onDetailsClick,
                            onDeleteClick = onDeleteClick
                        )
                    }
                }
            }

            if (onToggleSelect != null) {
                SelectionCircleIndicator(
                    selected = isSelected,
                    onClick = onToggleSelect,
                    testTag = "select_circle_${entry.id}",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileEntryGridCard(
    entry: FileEntryEntity,
    childCount: Int?,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShareClick: () -> Unit,
    onRenameClick: () -> Unit,
    onCopyClick: () -> Unit,
    onMoveClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit = {},
    onColorTagClick: () -> Unit = {},
    onEditTextClick: () -> Unit = {},
    onEncryptOrDecryptClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onLockToggleClick: () -> Unit,
    onHideToggleClick: () -> Unit,
    onZipClick: () -> Unit,
    onExtractZipClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, tint) = fileIconAndColor(entry)
    val tagObj = remember(entry.colorTag) { ColorTag.entries.find { it.name == entry.colorTag } }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("file_grid_${entry.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val showThumbnail = !entry.isFolder && !entry.inTrash &&
                            entry.mimeType.startsWith("image/") && entry.diskPath != null
                        val showApkIcon = !entry.isFolder && !entry.inTrash &&
                            isApkFilename(entry.name) && entry.diskPath != null
                        if (showThumbnail) {
                            AsyncImage(
                                model = File(entry.diskPath!!),
                                contentDescription = entry.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp)
                            )
                        } else if (showApkIcon) {
                            ApkIconOrFallback(
                                diskPath = entry.diskPath,
                                contentDescription = entry.name,
                                fallbackTint = tint,
                                iconSize = 42.dp,
                                cornerRadius = 10.dp
                            )
                        } else {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        }
                        if (entry.isLocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Bloqueado",
                                tint = Amber500,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(2.dp)
                                    .size(14.dp)
                            )
                        }
                    }

                    if (!selectionMode) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Más opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FileContextDropdown(
                                expanded = menuExpanded,
                                entry = entry,
                                onDismiss = { menuExpanded = false },
                                onShareClick = onShareClick,
                                onRenameClick = onRenameClick,
                                onCopyClick = onCopyClick,
                                onMoveClick = onMoveClick,
                                onToggleFavoriteClick = onToggleFavoriteClick,
                                onColorTagClick = onColorTagClick,
                                onEditTextClick = onEditTextClick,
                                onEncryptOrDecryptClick = onEncryptOrDecryptClick,
                                onRestoreBackupClick = onRestoreBackupClick,
                                onLockToggleClick = onLockToggleClick,
                                onHideToggleClick = onHideToggleClick,
                                onZipClick = onZipClick,
                                onExtractZipClick = onExtractZipClick,
                                onDetailsClick = onDetailsClick,
                                onDeleteClick = onDeleteClick
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (entry.isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = "Favorito", tint = Amber500, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(end = if (onToggleSelect != null) 28.dp else 0.dp)
                ) {
                    if (tagObj != null) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(tagObj.hex))
                        )
                    }
                    Text(
                        text = when {
                            entry.isFolder && entry.isLocked -> "Protegida"
                            entry.isFolder -> "${childCount ?: 0} elem."
                            else -> formatFileSize(entry.sizeBytes)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (entry.isLocked) Amber500 else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onToggleSelect != null) {
                SelectionCircleIndicator(
                    selected = isSelected,
                    onClick = onToggleSelect,
                    testTag = "select_circle_${entry.id}",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectionCircleIndicator(
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(22.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            )
            .border(
                width = 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.9f),
                shape = CircleShape
            )
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Seleccionado",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun FileContextDropdown(
    expanded: Boolean,
    entry: FileEntryEntity,
    onDismiss: () -> Unit,
    onShareClick: () -> Unit,
    onRenameClick: () -> Unit,
    onCopyClick: () -> Unit,
    onMoveClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    onColorTagClick: () -> Unit,
    onEditTextClick: () -> Unit,
    onEncryptOrDecryptClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onLockToggleClick: () -> Unit,
    onHideToggleClick: () -> Unit,
    onZipClick: () -> Unit,
    onExtractZipClick: () -> Unit,
    onExtractHereClick: () -> Unit = {},
    onExtractToFolderClick: () -> Unit = {},
    onRestoreFromVaultClick: (() -> Unit)? = null,
    onDetailsClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        if (!entry.isFolder) {
            DropdownMenuItem(
                text = { Text("Compartir") },
                onClick = { onDismiss(); onShareClick() }
            )
            if (isEditableTextFile(entry)) {
                DropdownMenuItem(
                    text = { Text("Editar texto") },
                    onClick = { onDismiss(); onEditTextClick() }
                )
            }
            if (entry.name.endsWith(".mgbak", ignoreCase = true)) {
                DropdownMenuItem(
                    text = { Text("Restaurar respaldo (.mgbak)") },
                    onClick = { onDismiss(); onRestoreBackupClick() }
                )
            } else {
                DropdownMenuItem(
                    text = { Text(if (entry.name.endsWith(".mgenc", true)) "Descifrar paquete (.mgenc)" else "Cifrar AES-256-GCM (.mgenc)") },
                    onClick = { onDismiss(); onEncryptOrDecryptClick() }
                )
            }
        }
        DropdownMenuItem(
            text = { Text(if (entry.isFavorite) "Quitar de Favoritos" else "Marcar como Favorito") },
            onClick = { onDismiss(); onToggleFavoriteClick() }
        )
        DropdownMenuItem(
            text = { Text("Etiqueta de color") },
            onClick = { onDismiss(); onColorTagClick() }
        )
        DropdownMenuItem(
            text = { Text("Renombrar") },
            onClick = { onDismiss(); onRenameClick() }
        )
        DropdownMenuItem(
            text = { Text("Copiar") },
            onClick = { onDismiss(); onCopyClick() }
        )
        DropdownMenuItem(
            text = { Text("Mover") },
            onClick = { onDismiss(); onMoveClick() }
        )
        if (entry.inVault && onRestoreFromVaultClick != null) {
            DropdownMenuItem(
                text = { Text("Sacar de la bóveda / Restaurar") },
                onClick = { onDismiss(); onRestoreFromVaultClick() }
            )
        }
        if (entry.isFolder) {
            DropdownMenuItem(
                text = { Text(if (entry.isLocked) "Quitar bloqueo" else "Bloquear carpeta") },
                onClick = { onDismiss(); onLockToggleClick() }
            )
            DropdownMenuItem(
                text = { Text(if (entry.isHidden) "Mostrar en Explorar" else "Ocultar carpeta") },
                onClick = { onDismiss(); onHideToggleClick() }
            )
        }
        if (!entry.isFolder && ArchiveService.isArchiveFilename(entry.name)) {
            DropdownMenuItem(
                text = { Text("Extraer aquí") },
                onClick = { onDismiss(); onExtractHereClick() }
            )
            DropdownMenuItem(
                text = { Text("Extraer en una carpeta") },
                onClick = { onDismiss(); onExtractToFolderClick() }
            )
            DropdownMenuItem(
                text = { Text("Ver contenido del comprimido") },
                onClick = { onDismiss(); onExtractZipClick() }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Comprimir en ZIP") },
                onClick = { onDismiss(); onZipClick() }
            )
        }
        DropdownMenuItem(
            text = { Text("Detalles e integridad") },
            onClick = { onDismiss(); onDetailsClick() }
        )
        DropdownMenuItem(
            text = { Text("Eliminar", color = Rose500) },
            onClick = { onDismiss(); onDeleteClick() }
        )
    }
}
