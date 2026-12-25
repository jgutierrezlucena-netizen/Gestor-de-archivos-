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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.FileEntryEntity
import com.example.data.model.StorageSource
import com.example.services.WifiServerState
import com.example.ui.theme.Emerald500
import com.example.ui.theme.ToolMagenta
import com.example.ui.theme.ToolTeal
import com.example.ui.theme.ToolYellow
import com.example.ui.util.formatFileSize

@Composable
fun SenderToolModal(
    recentFiles: List<FileEntryEntity>,
    onShareNormal: (FileEntryEntity) -> Unit,
    onEncryptAndShareMgenc: (FileEntryEntity) -> Unit,
    onOpenExplorer: () -> Unit,
    onDismiss: () -> Unit
) {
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
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ToolYellow.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, tint = ToolYellow)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Remitente rápido", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Envío directo o empaquetado cifrado .mgenc (AES-256-GCM)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (recentFiles.isEmpty()) {
                    Text(
                        text = "No hay archivos disponibles para enviar ahora.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recentFiles.take(10), key = { it.id }) { file ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatFileSize(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        onClick = { onEncryptAndShareMgenc(file) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.EnhancedEncryption, contentDescription = "Cifrar .mgenc", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(".mgenc")
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = { onShareNormal(file) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Enviar", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { onDismiss(); onOpenExplorer() }) {
                        Text("Elegir en Explorar")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }
}

@Composable
fun NetworkToolModal(
    wifiState: WifiServerState,
    externalStorages: List<ExternalStorageStatus>,
    onOpenWifiTransfer: () -> Unit,
    onOpenReceiveDirect: () -> Unit = {},
    onSelectStorageSource: (StorageSource) -> Unit,
    onToggleSimulateStorage: (StorageSource) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ToolTeal.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Lan, contentDescription = null, tint = ToolTeal)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Red y Unidades Compartidas", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Servidor Wi-Fi LAN, carpetas compartidas y unidades externas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (wifiState.isRunning) Emerald500 else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Servidor HTTP local", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (wifiState.isRunning) wifiState.url else "Desconectado • Toca para abrir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (wifiState.isRunning) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = { onDismiss(); onOpenWifiTransfer() },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Abrir")
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Recibir archivo (Radar)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Recibe sin seleccionar archivos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = { onDismiss(); onOpenReceiveDirect() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("network_receive_direct_button")
                        ) {
                            Text("Recibir")
                        }
                    }
                }

                Text("Unidades y almacenamiento externo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                externalStorages.forEach { st ->
                    val icon = when (st.source) {
                        StorageSource.INTERNAL -> Icons.Default.PhoneAndroid
                        StorageSource.SD_CARD -> Icons.Default.SdStorage
                        StorageSource.USB_OTG -> Icons.Default.Usb
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectStorageSource(st.source); onDismiss() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.source.labelEs, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (st.isConnected) {
                                        if (st.isSimulated) "Simulado" else "Conectado"
                                    } else "No conectado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (st.isConnected) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (st.source != StorageSource.INTERNAL) {
                                OutlinedButton(
                                    onClick = { onToggleSimulateStorage(st.source) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (st.isSimulated) "Desconectar" else "Probar")
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}

@Composable
fun AllToolsModal(
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenArchiveExplorer: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .testTag("all_tools_modal")
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Todas las herramientas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "Utilidades avanzadas de respaldo cifrado, archivos comprimidos y seguridad opcional.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AllToolActionRow(
                    icon = Icons.Default.Backup,
                    tint = MaterialTheme.colorScheme.primary,
                    title = "Exportar respaldo cifrado (.mgbak)",
                    subtitle = "Guarda Bóveda, carpetas protegidas y ajustes con AES-256-GCM",
                    onClick = { onDismiss(); onExportBackup() }
                )
                AllToolActionRow(
                    icon = Icons.Default.RestorePage,
                    tint = ToolTeal,
                    title = "Restaurar desde respaldo (.mgbak)",
                    subtitle = "Importa y descifra una copia previa",
                    onClick = { onDismiss(); onRestoreBackup() }
                )
                AllToolActionRow(
                    icon = Icons.Default.FolderZip,
                    tint = ToolYellow,
                    title = "Gestor Comprimido Universal",
                    subtitle = "ZIP, RAR, 7Z, TAR, TAR.GZ, BZ2, XZ, ISO y APK",
                    onClick = { onDismiss(); onOpenArchiveExplorer() }
                )
                AllToolActionRow(
                    icon = Icons.Default.CleaningServices,
                    tint = ToolMagenta,
                    title = "Analizador de espacio y duplicados",
                    subtitle = "Escaneo SHA-256, archivos grandes y carpetas vacías",
                    onClick = { onDismiss(); onOpenCleanup() }
                )
                AllToolActionRow(
                    icon = Icons.Default.VerifiedUser,
                    tint = Emerald500,
                    title = "Red, SD y USB OTG",
                    subtitle = "Transferencia LAN y unidades externas",
                    onClick = { onDismiss(); onOpenNetwork() }
                )
                AllToolActionRow(
                    icon = Icons.Default.Shield,
                    tint = MaterialTheme.colorScheme.primary,
                    title = "Ajustes de seguridad opcional",
                    subtitle = "PIN, biometría, bloqueo de capturas y tema claro/oscuro",
                    onClick = { onDismiss(); onOpenSecuritySettings() }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}

@Composable
private fun AllToolActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
