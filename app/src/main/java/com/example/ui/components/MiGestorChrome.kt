package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.SortField
import com.example.data.model.StorageSource
import com.example.data.model.ViewMode
import com.example.ui.theme.Emerald500
import com.example.ui.viewmodel.MainTab

@Composable
fun MiGestorBlueTopBar(
    currentTab: MainTab,
    openTabs: List<MainTab>,
    viewMode: ViewMode,
    onMenuClick: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onCloseTab: (MainTab) -> Unit,
    onVaultClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCreateFolderClick: () -> Unit,
    onNewTextFileClick: () -> Unit,
    onImportPhotosClick: () -> Unit,
    onImportFilesClick: () -> Unit,
    onOpenReceiveClick: () -> Unit = {},
    onSortChange: (SortField) -> Unit,
    onToggleViewMode: () -> Unit,
    sortField: SortField = SortField.DEFAULT,
    sortAscending: Boolean = true
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }

    val primaryAccent = MaterialTheme.colorScheme.primary
    Surface(
        color = primaryAccent,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("topbar_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Abrir menú lateral",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Center compact capsule tabs ("Inicio", "Local", etc.)
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    openTabs.forEach { tab ->
                        val active = tab == currentTab
                        val capsuleLabel = if (tab == MainTab.EXPLORAR) "Local" else tab.label
                        Surface(
                            shape = CircleShape,
                            color = if (active) Color.White else Color.Transparent,
                            modifier = Modifier
                                .height(30.dp)
                                .clip(CircleShape)
                                .clickable { onSelectTab(tab) }
                                .testTag("capsule_tab_${tab.route}")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 9.dp,
                                    end = if (tab == MainTab.INICIO) 9.dp else 4.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tab == MainTab.INICIO) {
                                    Icon(
                                        imageVector = Icons.Default.Home,
                                        contentDescription = null,
                                        tint = if (active) primaryAccent else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = capsuleLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) primaryAccent else Color.White,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (tab != MainTab.INICIO) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) primaryAccent.copy(alpha = 0.12f)
                                                else Color.White.copy(alpha = 0.14f)
                                            )
                                            .clickable { onCloseTab(tab) }
                                            .testTag("capsule_close_${tab.route}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar pestaña $capsuleLabel",
                                            tint = if (active) primaryAccent else Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onVaultClick,
                modifier = Modifier.testTag("topbar_vault_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Ir a Bóveda E2EE",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("topbar_search_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Buscador global",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { overflowExpanded = true },
                    modifier = Modifier.testTag("topbar_more_menu")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Más opciones",
                        tint = Color.White
                    )
                }

                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                        text = { Text("Crear carpeta") },
                        onClick = { overflowExpanded = false; onCreateFolderClick() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
                        text = { Text("Nuevo archivo de texto") },
                        onClick = { overflowExpanded = false; onNewTextFileClick() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null) },
                        text = { Text("Importar fotos y videos") },
                        onClick = { overflowExpanded = false; onImportPhotosClick() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                        text = { Text("Importar archivos") },
                        onClick = { overflowExpanded = false; onImportFilesClick() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                        text = { Text("Recibir archivo (Radar)") },
                        onClick = { overflowExpanded = false; onOpenReceiveClick() },
                        modifier = Modifier.testTag("topbar_receive_menu_item")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                        text = { Text("Ordenar por...") },
                        onClick = { overflowExpanded = false; sortExpanded = true }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = if (viewMode == ViewMode.LIST) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = null
                            )
                        },
                        text = { Text(if (viewMode == ViewMode.LIST) "Cambiar a cuadrícula" else "Cambiar a lista") },
                        onClick = { overflowExpanded = false; onToggleViewMode() }
                    )
                }

                DropdownMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { sortExpanded = false }
                ) {
                    SortField.entries.forEach { field ->
                        val isActive = sortField == field
                        val arrow = if (isActive && field != SortField.DEFAULT) {
                            if (sortAscending) " ↑" else " ↓"
                        } else ""
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isActive) "✓ ${field.labelEs}$arrow" else field.labelEs,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = { sortExpanded = false; onSortChange(field) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiGestorDrawerSheet(
    currentTab: MainTab,
    currentVersion: String,
    darkThemeEnabled: Boolean,
    externalStorages: List<ExternalStorageStatus>,
    selectedStorageSource: StorageSource,
    onSelectTab: (MainTab) -> Unit,
    onOpenArchiveExplorer: () -> Unit,
    onOpenReceiveClick: () -> Unit = {},
    onOpenCleanup: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectStorageSource: (StorageSource) -> Unit,
    onToggleSimulateStorage: (StorageSource) -> Unit,
    onCheckUpdates: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 310.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // Brand header using active accent
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "MiGestor",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Explorador y Bóveda v${currentVersion.trimStart('v', 'V')}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val navColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary
            )

            NavigationDrawerItem(
                label = { Text("Inicio") },
                selected = currentTab == MainTab.INICIO,
                onClick = { onSelectTab(MainTab.INICIO); onCloseDrawer() },
                icon = { Icon(Icons.Default.Home, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Explorar archivos") },
                selected = currentTab == MainTab.EXPLORAR,
                onClick = { onSelectTab(MainTab.EXPLORAR); onCloseDrawer() },
                icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Recibir archivo (Radar)") },
                selected = false,
                onClick = { onCloseDrawer(); onOpenReceiveClick() },
                icon = { Icon(Icons.Default.Download, contentDescription = null) },
                colors = navColors,
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_receive_item")
            )
            NavigationDrawerItem(
                label = { Text("Comprimido (ZIP/RAR/7Z/TAR)") },
                selected = false,
                onClick = { onCloseDrawer(); onOpenArchiveExplorer() },
                icon = { Icon(Icons.Default.FolderZip, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Bóveda E2EE") },
                selected = currentTab == MainTab.BOVEDA,
                onClick = { onSelectTab(MainTab.BOVEDA); onCloseDrawer() },
                icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Papelera Segura") },
                selected = currentTab == MainTab.PAPELERA,
                onClick = { onSelectTab(MainTab.PAPELERA); onCloseDrawer() },
                icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Limpiador y Analizador") },
                selected = false,
                onClick = { onCloseDrawer(); onOpenCleanup() },
                icon = { Icon(Icons.Default.CleaningServices, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            NavigationDrawerItem(
                label = { Text("Ajustes y Seguridad") },
                selected = currentTab == MainTab.AJUSTES,
                onClick = { onSelectTab(MainTab.AJUSTES); onCloseDrawer() },
                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                colors = navColors,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp))

            // Theme Quick Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Tema oscuro", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (darkThemeEnabled) "Activado" else "Tema claro activo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = darkThemeEnabled,
                    onCheckedChange = onToggleDarkTheme,
                    modifier = Modifier.testTag("drawer_dark_theme_switch")
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp))

            Text(
                text = "ALMACENAMIENTOS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            externalStorages.forEach { st ->
                val active = st.source == selectedStorageSource
                val icon = when (st.source) {
                    StorageSource.INTERNAL -> Icons.Default.PhoneAndroid
                    StorageSource.SD_CARD -> Icons.Default.SdStorage
                    StorageSource.USB_OTG -> Icons.Default.Usb
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectStorageSource(st.source)
                            onSelectTab(MainTab.EXPLORAR)
                            onCloseDrawer()
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.source.labelEs, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (st.isConnected) {
                                if (st.isSimulated) "Simulado conectado" else "Conectado"
                            } else "No conectado",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (st.isConnected) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (st.source != StorageSource.INTERNAL) {
                        TextButton(onClick = { onToggleSimulateStorage(st.source) }) {
                            Text(if (st.isSimulated) "Quitar" else "Probar")
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

            NavigationDrawerItem(
                label = { Text("Buscar actualizaciones") },
                selected = false,
                onClick = { onCloseDrawer(); onCheckUpdates() },
                icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null) },
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
