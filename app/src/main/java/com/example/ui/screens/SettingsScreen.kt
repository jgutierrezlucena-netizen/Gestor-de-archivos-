package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PermContactCalendar
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AuthMethod
import com.example.data.model.SecuritySettings
import com.example.data.model.TrashAutoPurge
import com.example.data.model.UpdateReleaseInfo
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Rose500
import com.example.ui.util.rememberImeBringIntoViewModifier

@Composable
fun SettingsScreen(
    settings: SecuritySettings,
    currentVersion: String,
    biometricAvailable: Boolean,
    hasAllFilesAccess: Boolean = false,
    canInstallApks: Boolean = false,
    hasNotificationsPermission: Boolean = false,
    hasNearbyDevicesPermission: Boolean = false,
    hasLocationPermission: Boolean = false,
    hasPhotosVideosPermission: Boolean = false,
    hasAudioPermission: Boolean = false,
    hasCameraPermission: Boolean = false,
    hasContactsPermission: Boolean = false,
    hasPhonePermission: Boolean = false,
    updateInfo: UpdateReleaseInfo?,
    updateError: String? = null,
    isCheckingUpdate: Boolean,
    onRequestAllFilesAccess: () -> Unit = {},
    onRequestInstallApks: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    onRequestNearbyDevices: () -> Unit = {},
    onRequestLocation: () -> Unit = {},
    onRequestPhotosVideos: () -> Unit = {},
    onRequestAudio: () -> Unit = {},
    onRequestCamera: () -> Unit = {},
    onRequestContacts: () -> Unit = {},
    onRequestPhone: () -> Unit = {},
    onRequestAllMissingRuntime: () -> Unit = {},
    onOpenAppDetailsSettings: () -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onToggleLockEnabled: (Boolean) -> Unit,
    onToggleAutoLockMinimize: (Boolean) -> Unit,
    onToggleProtectVault: (Boolean) -> Unit,
    onToggleProtectTrash: (Boolean) -> Unit,
    onToggleLockoutEnabled: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleBlockScreenshots: (Boolean) -> Unit,
    onSelectTrashAutoPurge: (TrashAutoPurge) -> Unit,
    onUpdateCredential: (secret: String, method: AuthMethod) -> Unit,
    onOpenVaultPinDialog: () -> Unit = {},
    onSetPanicCredential: (secret: String, method: AuthMethod) -> Unit,
    onClearPanicCredential: () -> Unit,
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onSaveGithubRepo: (owner: String, repo: String) -> Unit,
    onCheckUpdatesNow: (owner: String, repo: String) -> Unit,
    onDownloadUpdateApk: (String) -> Unit
) {
    var showChangeCredentialDialog by remember { mutableStateOf(false) }
    var showPanicCredentialDialog by remember { mutableStateOf(false) }
    var pendingSecurityAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var githubOwner by remember(settings.githubOwner) { mutableStateOf(settings.githubOwner) }
    var githubRepo by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }

    fun ensureCredentialBeforeEnabling(enable: Boolean, action: () -> Unit) {
        if (enable && !settings.hasCredentialConfigured) {
            pendingSecurityAction = action
            showChangeCredentialDialog = true
        } else {
            action()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Apariencia, Seguridad opcional SHA-256, Papelera y Actualizaciones",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Theme Card
        item {
            SettingsCard(title = "Apariencia", icon = Icons.Default.DarkMode) {
                SettingsToggleRow(
                    title = "Tema oscuro",
                    subtitle = if (settings.darkThemeEnabled) "Modo oscuro (#0B1120) activo" else "Tema claro moderno activo (por defecto)",
                    checked = settings.darkThemeEnabled,
                    onCheckedChange = onToggleDarkTheme,
                    testTag = "settings_dark_theme_switch"
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Color de la interfaz",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Aplicado al instante en barras, selecciones, botones y progreso",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                AccentPalette.entries.chunked(3).forEachIndexed { rowIdx, rowPalettes ->
                    if (rowIdx > 0) Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPalettes.forEach { palette ->
                            val selected = settings.accentPalette == palette
                            val swatchColor = Color(palette.primaryHex)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) swatchColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatchColor else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectAccentPalette(palette) }
                                    .testTag("accent_swatch_${palette.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Seleccionado",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = palette.labelEs,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) swatchColor else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Storage Permissions Section
        item {
            SettingsCard(title = "Permisos", icon = Icons.Default.FolderOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Acceso a todos los archivos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasAllFilesAccess) {
                                "Concedido: mostrando carpetas y archivos reales del almacenamiento interno"
                            } else {
                                "Requerido para explorar todas las carpetas reales del dispositivo (/storage/emulated/0)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (hasAllFilesAccess) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Emerald500.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Emerald500,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Activo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald500
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestAllFilesAccess,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_all_files_permission_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (hasAllFilesAccess) "Administrar acceso en Ajustes" else "Conceder acceso a todos los archivos"
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Instalar apps desconocidas (APK)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (canInstallApks) {
                                "Concedido: puedes instalar archivos APK directamente desde MiGestor"
                            } else {
                                "Necesario para instalar archivos .apk y actualizaciones sin desinstalar"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (canInstallApks) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Emerald500.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Emerald500,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Activo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald500
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestInstallApks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_install_apks_permission_button")
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (canInstallApks) "Administrar instalación de APKs" else "Permitir instalar APKs"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Notificaciones",
                    subtitle = if (hasNotificationsPermission) {
                        "Activo: te avisaremos al completar extracciones y envíos directos"
                    } else {
                        "Permite recibir avisos al terminar de extraer archivos o transferir por Radar"
                    },
                    granted = hasNotificationsPermission,
                    buttonLabel = if (hasNotificationsPermission) "Notificaciones activas" else "Permitir notificaciones",
                    icon = Icons.Default.Notifications,
                    testTag = "settings_notifications_permission_button",
                    onClick = if (hasNotificationsPermission) onOpenAppDetailsSettings else onRequestNotifications
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Dispositivos cercanos",
                    subtitle = if (hasNearbyDevicesPermission) {
                        "Activo: listo para detectar dispositivos en Radar de envío directo"
                    } else {
                        "Mejora la detección Wi-Fi y Bluetooth para envíos directos sin Internet"
                    },
                    granted = hasNearbyDevicesPermission,
                    buttonLabel = if (hasNearbyDevicesPermission) "Administrar en Ajustes" else "Permitir dispositivos cercanos",
                    icon = Icons.Default.WifiTethering,
                    testTag = "settings_nearby_permission_button",
                    onClick = if (hasNearbyDevicesPermission) onOpenAppDetailsSettings else onRequestNearbyDevices
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Ubicación aproximada (Radar Wi-Fi)",
                    subtitle = if (hasLocationPermission) {
                        "Activo: mejora la detección de red local en versiones anteriores de Android"
                    } else {
                        "Opcional: usada solo en primer plano para buscar dispositivos cercanos en Wi-Fi"
                    },
                    granted = hasLocationPermission,
                    buttonLabel = if (hasLocationPermission) "Administrar en Ajustes" else "Permitir ubicación aproximada",
                    icon = Icons.Default.LocationOn,
                    testTag = "settings_location_permission_button",
                    onClick = if (hasLocationPermission) onOpenAppDetailsSettings else onRequestLocation
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Fotos y videos",
                    subtitle = if (hasPhotosVideosPermission) {
                        "Activo: acceso multimedia habilitado"
                    } else {
                        "Permite acceder a imágenes y videos desde el almacenamiento compartido"
                    },
                    granted = hasPhotosVideosPermission,
                    buttonLabel = if (hasPhotosVideosPermission) "Administrar en Ajustes" else "Permitir fotos y videos",
                    icon = Icons.Default.PermMedia,
                    testTag = "settings_photos_videos_permission_button",
                    onClick = if (hasPhotosVideosPermission) onOpenAppDetailsSettings else onRequestPhotosVideos
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Música y audios",
                    subtitle = if (hasAudioPermission) {
                        "Activo: acceso a archivos de audio habilitado"
                    } else {
                        "Permite acceder a música, grabaciones y audios del dispositivo"
                    },
                    granted = hasAudioPermission,
                    buttonLabel = if (hasAudioPermission) "Administrar en Ajustes" else "Permitir música y audios",
                    icon = Icons.Default.MusicNote,
                    testTag = "settings_audio_permission_button",
                    onClick = if (hasAudioPermission) onOpenAppDetailsSettings else onRequestAudio
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Cámara",
                    subtitle = if (hasCameraPermission) {
                        "Activo: cámara autorizada en Android"
                    } else {
                        "Habilita el permiso de cámara en la configuración de la app"
                    },
                    granted = hasCameraPermission,
                    buttonLabel = if (hasCameraPermission) "Administrar en Ajustes" else "Permitir cámara",
                    icon = Icons.Default.PhotoCamera,
                    testTag = "settings_camera_permission_button",
                    onClick = if (hasCameraPermission) onOpenAppDetailsSettings else onRequestCamera
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Contactos",
                    subtitle = if (hasContactsPermission) {
                        "Activo: permiso de contactos autorizado en Android"
                    } else {
                        "Habilita el permiso de contactos en la configuración de la app"
                    },
                    granted = hasContactsPermission,
                    buttonLabel = if (hasContactsPermission) "Administrar en Ajustes" else "Permitir contactos",
                    icon = Icons.Default.PermContactCalendar,
                    testTag = "settings_contacts_permission_button",
                    onClick = if (hasContactsPermission) onOpenAppDetailsSettings else onRequestContacts
                )

                Spacer(modifier = Modifier.height(14.dp))
                PermissionActionBlock(
                    title = "Teléfono",
                    subtitle = if (hasPhonePermission) {
                        "Activo: permiso de teléfono autorizado en Android"
                    } else {
                        "Habilita el permiso de estado del teléfono en Android"
                    },
                    granted = hasPhonePermission,
                    buttonLabel = if (hasPhonePermission) "Administrar en Ajustes" else "Permitir teléfono",
                    icon = Icons.Default.Phone,
                    testTag = "settings_phone_permission_button",
                    onClick = if (hasPhonePermission) onOpenAppDetailsSettings else onRequestPhone
                )

                Spacer(modifier = Modifier.height(14.dp))
                val anyRuntimeMissing = !hasNotificationsPermission || !hasNearbyDevicesPermission ||
                    !hasLocationPermission || !hasPhotosVideosPermission || !hasAudioPermission ||
                    !hasCameraPermission || !hasContactsPermission || !hasPhonePermission
                if (anyRuntimeMissing) {
                    Button(
                        onClick = onRequestAllMissingRuntime,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_request_all_permissions_button")
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Solicitar todos los permisos pendientes")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                TextButton(
                    onClick = onOpenAppDetailsSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_app_details_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir información de la app en Android")
                }

                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nota: En Android 11+, «Acceso a todos los archivos» no aparece dentro de «Permisos de la app»; actívalo con el botón principal de arriba. Red/Wi-Fi, vibración, mantener activo, biometría y fondo de pantalla ya están incluidos automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Optional Security Section (all OFF by default)
        item {
            SettingsCard(title = "Seguridad Opcional", icon = Icons.Default.Shield) {
                Text(
                    text = "Todos los bloqueos están desactivados por defecto. Activa solo la protección que necesites.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Bloquear al abrir la app",
                    subtitle = "Exige PIN, contraseña o huella al iniciar MiGestor",
                    checked = settings.isLockEnabled,
                    onCheckedChange = { enabled ->
                        ensureCredentialBeforeEnabling(enabled) { onToggleLockEnabled(enabled) }
                    },
                    testTag = "settings_lock_enabled_switch"
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Bloqueo automático al minimizar",
                    subtitle = "Vuelve a bloquear al salir o cambiar de aplicación",
                    checked = settings.autoLockOnMinimize,
                    onCheckedChange = { enabled ->
                        ensureCredentialBeforeEnabling(enabled) { onToggleAutoLockMinimize(enabled) }
                    },
                    testTag = "settings_autolock_switch"
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Proteger Bóveda E2EE",
                    subtitle = "Exige PIN o huella antes de abrir la Bóveda privada",
                    checked = settings.protectVault,
                    onCheckedChange = { enabled ->
                        if (enabled && !settings.hasCredentialConfigured) {
                            onOpenVaultPinDialog()
                        } else {
                            onToggleProtectVault(enabled)
                        }
                    },
                    icon = Icons.Default.Lock,
                    testTag = "settings_protect_vault_switch"
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenVaultPinDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_vault_pin_button")
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (settings.hasCredentialConfigured && settings.protectVault) {
                            "Seguridad de la bóveda • Cambiar / Desactivar PIN"
                        } else {
                            "Seguridad de la bóveda • Configurar PIN"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Proteger Papelera Segura",
                    subtitle = "Solicita PIN o huella al entrar, vaciar o borrar definitivamente",
                    checked = settings.protectTrash,
                    onCheckedChange = { enabled ->
                        ensureCredentialBeforeEnabling(enabled) { onToggleProtectTrash(enabled) }
                    },
                    icon = Icons.Default.DeleteOutline,
                    testTag = "settings_protect_trash_switch"
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Bloqueo por 5 intentos fallidos",
                    subtitle = "Espera progresiva de 30s, 2m y 10m ante fallos seguidos",
                    checked = settings.lockoutEnabled,
                    onCheckedChange = onToggleLockoutEnabled,
                    icon = Icons.Default.Timer,
                    testTag = "settings_lockout_switch"
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Huella digital / Biometría",
                    subtitle = if (biometricAvailable) "Sensor biométrico listo en Android" else "Usa PIN o contraseña si no hay huella",
                    checked = settings.biometricEnabled,
                    onCheckedChange = onToggleBiometric,
                    icon = Icons.Default.Fingerprint,
                    testTag = "settings_biometric_switch"
                )
                Spacer(modifier = Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Bloquear capturas y grabación",
                    subtitle = "Activa FLAG_SECURE nativo en Android para proteger pantallas",
                    checked = settings.blockScreenshots,
                    onCheckedChange = onToggleBlockScreenshots,
                    icon = Icons.Default.NoPhotography,
                    testTag = "settings_block_screenshots_switch"
                )

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showChangeCredentialDialog = true }
                        .testTag("settings_change_credential_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (settings.hasCredentialConfigured) {
                                    "Credencial activa: ${settings.authMethod.labelEs}"
                                } else {
                                    "Configurar PIN o contraseña (sin configurar)"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Guardado únicamente como hash SHA-256 con sal aleatoria",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Panic / Decoy Vault Section
        item {
            SettingsCard(title = "PIN de Pánico / Señuelo", icon = Icons.Default.VisibilityOff) {
                Text(
                    text = "Si introduces este PIN secundario al desbloquear o entrar en la Bóveda, se abrirá una bóveda señuelo separada sin revelar ni alterar tus archivos reales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showPanicCredentialDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_configure_panic_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (settings.hasPanicPinConfigured) "Cambiar (${settings.panicPinMethod.labelEs})" else "Configurar PIN pánico",
                            maxLines = 1
                        )
                    }
                    if (settings.hasPanicPinConfigured) {
                        OutlinedButton(
                            onClick = onClearPanicCredential,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_clear_panic_button")
                        ) {
                            Text("Desactivar", color = Rose500)
                        }
                    }
                }
            }
        }

        // Encrypted Backup (.mgbak) Section
        item {
            SettingsCard(title = "Respaldo Cifrado (.mgbak)", icon = Icons.Default.Backup) {
                Text(
                    text = "Empaqueta carpetas protegidas, archivos de la bóveda, favoritos, etiquetas y ajustes de seguridad (sin claves en texto plano) con AES-256-GCM.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportBackupClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_export_backup_button")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exportar .mgbak", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRestoreBackupClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_restore_backup_button")
                    ) {
                        Icon(Icons.Default.RestorePage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurar", maxLines = 1)
                    }
                }
            }
        }

        // Trash Auto-Purge
        item {
            SettingsCard(title = "Papelera Segura", icon = Icons.Default.DeleteOutline) {
                Text("Autovaciado de la papelera", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrashAutoPurge.entries.forEach { option ->
                        FilterChip(
                            selected = settings.trashAutoPurge == option,
                            onClick = { onSelectTrashAutoPurge(option) },
                            label = { Text(option.labelEs, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // App Version & GitHub Releases Updater
        item {
            SettingsCard(title = "Actualizaciones sin desinstalar", icon = Icons.Default.SystemUpdate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Versión instalada", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "MiGestor v${com.example.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    when {
                        updateInfo != null && updateInfo.hasUpdate && updateInfo.apkDownloadUrl.isNotBlank() -> {
                            Button(
                                onClick = { onDownloadUpdateApk(updateInfo.apkDownloadUrl) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_download_apk_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Descargar")
                            }
                        }
                        updateError == null && updateInfo != null && !updateInfo.hasUpdate -> {
                            Text(
                                text = "Actualizada",
                                style = MaterialTheme.typography.labelLarge,
                                color = Emerald500
                            )
                        }
                    }
                }
                if (updateError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Rose500.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_update_error_box")
                    ) {
                        Text(
                            text = updateError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Rose500,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else if (updateInfo != null && updateInfo.hasUpdate) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (updateInfo.apkDownloadUrl.isNotBlank()) {
                            "Nueva versión ${updateInfo.latestVersion} disponible en GitHub Releases."
                        } else {
                            "Versión ${updateInfo.latestVersion} detectada, pero aún no tiene un archivo .apk adjunto en Releases."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateInfo.apkDownloadUrl.isNotBlank()) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = githubOwner,
                        onValueChange = { githubOwner = it },
                        label = { Text("Usuario GitHub") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .then(rememberImeBringIntoViewModifier(extraBottomMargin = 96.dp))
                    )
                    OutlinedTextField(
                        value = githubRepo,
                        onValueChange = { githubRepo = it },
                        label = { Text("Repositorio") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .then(rememberImeBringIntoViewModifier(extraBottomMargin = 96.dp))
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onCheckUpdatesNow(githubOwner, githubRepo) },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_check_update_button")
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Comprobar", maxLines = 1)
                }
            }
        }
    }

    if (showChangeCredentialDialog) {
        ChangeCredentialDialog(
            title = "Configurar credencial",
            currentMethod = settings.authMethod,
            onSave = { secret, method ->
                onUpdateCredential(secret, method)
                showChangeCredentialDialog = false
                pendingSecurityAction?.invoke()
                pendingSecurityAction = null
            },
            onDismiss = {
                showChangeCredentialDialog = false
                pendingSecurityAction = null
            }
        )
    }

    if (showPanicCredentialDialog) {
        ChangeCredentialDialog(
            title = "PIN o clave de pánico (señuelo)",
            currentMethod = settings.panicPinMethod,
            onSave = { secret, method ->
                onSetPanicCredential(secret, method)
                showPanicCredentialDialog = false
            },
            onDismiss = { showPanicCredentialDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ChangeCredentialDialog(
    title: String,
    currentMethod: AuthMethod,
    onSave: (secret: String, method: AuthMethod) -> Unit,
    onDismiss: () -> Unit
) {
    var method by remember { mutableStateOf(currentMethod) }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuthMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m; secret = ""; confirm = ""; error = null },
                            label = {
                                Text(
                                    when (m) {
                                        AuthMethod.PIN_4 -> "PIN 4"
                                        AuthMethod.PIN_6 -> "PIN 6"
                                        AuthMethod.PASSWORD -> "Clave"
                                    }
                                )
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = secret,
                    onValueChange = {
                        val pinLen = method.pinLength
                        secret = if (pinLen != null) it.filter(Char::isDigit).take(pinLen) else it
                        error = null
                    },
                    label = { Text(method.pinLength?.let { "Nuevo PIN de $it dígitos" } ?: "Nueva contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 48.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        val pinLen = method.pinLength
                        confirm = if (pinLen != null) it.filter(Char::isDigit).take(pinLen) else it
                        error = null
                    },
                    label = { Text("Confirmar credencial") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(rememberImeBringIntoViewModifier(extraBottomMargin = 48.dp))
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(error!!, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pinLen = method.pinLength
                    when {
                        pinLen != null && secret.length != pinLen -> error = "Debe tener exactamente $pinLen dígitos"
                        pinLen == null && secret.length < 4 -> error = "Mínimo 4 caracteres"
                        secret != confirm -> error = "Las credenciales no coinciden"
                        else -> onSave(secret, method)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun PermissionActionBlock(
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Emerald500.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Emerald500,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Activo",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Emerald500
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(buttonLabel)
        }
    }
}

