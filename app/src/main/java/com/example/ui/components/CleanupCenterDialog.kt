package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CleanupScanResult
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Rose500
import com.example.ui.util.formatFileSize

@Composable
fun CleanupCenterDialog(
    scanResult: CleanupScanResult?,
    isScanning: Boolean,
    largeThresholdBytes: Long,
    onChangeThreshold: (Long) -> Unit,
    onSendToTrash: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val thresholds = listOf(
        10L * 1024 * 1024 to "> 10 MB",
        50L * 1024 * 1024 to "> 50 MB",
        100L * 1024 * 1024 to "> 100 MB"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Limpieza y Control de Espacio", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Escaneo SHA-256 de duplicados y archivos pesados",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isScanning || scanResult == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Analizando hashes SHA-256...")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Duplicates Section
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Archivos duplicados (${scanResult.duplicateGroups.size} grupos)", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = if (scanResult.duplicateGroups.isEmpty()) {
                                                    "No se detectaron duplicados exactos"
                                                } else {
                                                    "Espacio recuperable: ${formatFileSize(scanResult.totalReclaimableDuplicateBytes)}"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (scanResult.duplicateGroups.isEmpty()) Emerald500 else Amber500
                                            )
                                        }
                                        if (scanResult.duplicateGroups.isNotEmpty()) {
                                            val redundantIds = scanResult.duplicateGroups.flatMap { it.items.drop(1).map { f -> f.id } }
                                            Button(
                                                onClick = { onSendToTrash(redundantIds) },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("cleanup_duplicates_button")
                                            ) {
                                                Text("Limpiar copias")
                                            }
                                        }
                                    }
                                    if (scanResult.duplicateGroups.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        scanResult.duplicateGroups.forEach { group ->
                                            Text(
                                                text = "• ${group.items.first().name} (${group.items.size} copias • ${formatFileSize(group.sizeBytes)})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Large Files Threshold Selector
                        item {
                            Text("Archivos grandes", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                thresholds.forEach { (bytes, label) ->
                                    FilterChip(
                                        selected = largeThresholdBytes == bytes,
                                        onClick = { onChangeThreshold(bytes) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            if (scanResult.largeFiles.isEmpty()) {
                                Text(
                                    text = "Ningún archivo supera el umbral seleccionado.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }

                        items(scanResult.largeFiles, key = { "large_${it.id}" }) { file ->
                            CleanupItemRow(
                                name = file.name,
                                subtitle = formatFileSize(file.sizeBytes),
                                onCleanClick = { onSendToTrash(listOf(file.id)) }
                            )
                        }

                        // Empty Folders
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Carpetas vacías (${scanResult.emptyFolders.size})", style = MaterialTheme.typography.titleMedium)
                                if (scanResult.emptyFolders.isNotEmpty()) {
                                    TextButton(onClick = { onSendToTrash(scanResult.emptyFolders.map { it.id }) }) {
                                        Text("Limpiar todas")
                                    }
                                }
                            }
                        }
                        items(scanResult.emptyFolders, key = { "empty_${it.id}" }) { folder ->
                            CleanupItemRow(
                                name = folder.name,
                                subtitle = "Carpeta sin contenido",
                                onCleanClick = { onSendToTrash(listOf(folder.id)) }
                            )
                        }

                        // Old APKs
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Instaladores APK (${scanResult.oldApks.size})", style = MaterialTheme.typography.titleMedium)
                                if (scanResult.oldApks.isNotEmpty()) {
                                    TextButton(onClick = { onSendToTrash(scanResult.oldApks.map { it.id }) }) {
                                        Text("Enviar a Papelera")
                                    }
                                }
                            }
                        }
                        items(scanResult.oldApks, key = { "apk_${it.id}" }) { apk ->
                            CleanupItemRow(
                                name = apk.name,
                                subtitle = "APK • ${formatFileSize(apk.sizeBytes)}",
                                onCleanClick = { onSendToTrash(listOf(apk.id)) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}

@Composable
private fun CleanupItemRow(
    name: String,
    subtitle: String,
    onCleanClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                onClick = onCleanClick,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Rose500, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Papelera", color = Rose500)
            }
        }
    }
}
