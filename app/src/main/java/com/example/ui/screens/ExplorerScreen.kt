package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.example.data.model.ColorTag
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.data.model.SortField
import com.example.data.model.StorageSource
import com.example.data.model.ViewMode
import com.example.ui.components.FileEntryGridCard
import com.example.ui.components.FileEntryListRow
import com.example.ui.components.StoragePermissionBanner
import com.example.ui.theme.Amber500
import com.example.ui.theme.Rose500
import com.example.ui.viewmodel.ClipboardState

@Composable
fun ExplorerScreen(
    allFiles: List<FileEntryEntity>,
    visibleItems: List<FileEntryEntity>,
    currentFolderId: String?,
    activeCategory: FileCategory?,
    selectedTagFilter: ColorTag?,
    favoritesOnly: Boolean,
    selectedStorageSource: StorageSource,
    externalStorages: List<ExternalStorageStatus>,
    storageUsedPercent: Int = 15,
    hasAllFilesAccess: Boolean = true,
    onRequestAllFilesAccess: () -> Unit = {},
    sortField: SortField,
    sortAscending: Boolean,
    viewMode: ViewMode,
    selectedIds: Set<String>,
    clipboard: ClipboardState?,
    onSelectStorageSource: (StorageSource) -> Unit,
    onToggleSimulateStorage: (StorageSource) -> Unit,
    onNavigateFolderId: (String?) -> Unit,
    onNavigateUp: () -> Boolean,
    onClearCategory: () -> Unit,
    onToggleTagFilter: (ColorTag?) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onSortChange: (SortField) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenFolder: (FileEntryEntity) -> Unit,
    onOpenFile: (FileEntryEntity) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onSelectInterval: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onCreateFolderClick: () -> Unit,
    onNewNoteClick: () -> Unit,
    onOpenWifiClick: () -> Unit,
    onImportMediaClick: () -> Unit,
    onImportDocsClick: () -> Unit,
    onShareEntries: (List<FileEntryEntity>) -> Unit,
    onToggleFavorite: (FileEntryEntity) -> Unit,
    onColorTagClick: (FileEntryEntity) -> Unit,
    onEditText: (FileEntryEntity) -> Unit,
    onEncryptOrDecrypt: (FileEntryEntity) -> Unit,
    onRestoreBackup: (FileEntryEntity) -> Unit,
    onRenameEntry: (FileEntryEntity) -> Unit,
    onBulkRenameClick: (List<String>) -> Unit,
    onCopyIds: (List<String>) -> Unit,
    onMoveIds: (List<String>) -> Unit,
    onMoveCopyPicker: (List<String>) -> Unit,
    onPasteHere: () -> Unit,
    onCancelClipboard: () -> Unit,
    onLockToggleFolder: (FileEntryEntity) -> Unit,
    onHideToggleFolder: (FileEntryEntity) -> Unit,
    onHideEntries: (List<String>) -> Unit,
    onPinShortcuts: (List<String>) -> Unit,
    onCompressIds: (List<String>) -> Unit,
    onExtractZip: (FileEntryEntity) -> Unit,
    onImagesToPdfClick: (List<FileEntryEntity>) -> Unit,
    onDetailsEntry: (FileEntryEntity) -> Unit,
    onDeleteIds: (List<String>) -> Unit,
    onProtectSelectedToVault: (List<String>) -> Unit
) {
    BackHandler(enabled = currentFolderId != null || activeCategory != null || selectedTagFilter != null || favoritesOnly || selectedIds.isNotEmpty()) {
        if (selectedIds.isNotEmpty()) {
            onClearSelection()
        } else {
            onNavigateUp()
        }
    }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    val byId = remember(allFiles) { allFiles.associateBy { it.id } }

    val breadcrumbs = remember(currentFolderId, allFiles) {
        val list = mutableListOf<FileEntryEntity>()
        var cur = currentFolderId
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
        allFiles.filter { !it.inTrash && !it.inVault && !it.isHidden && !it.isDecoy }
            .groupBy { it.parentId }
            .mapValues { it.value.size }
    }

    val activeStorageStatus = externalStorages.find { it.source == selectedStorageSource }
    val selectionActive = selectedIds.isNotEmpty()
    var showMoreMenu by remember(selectionActive) { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual Top Selection Header (replaces Explorer action bar when selecting)
            if (selectionActive) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${selectedIds.size}/${visibleItems.size}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.testTag("selection_counter")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ContextualTopAction(
                                icon = Icons.Default.DoneAll,
                                label = "Todo",
                                testTag = "selection_all_button",
                                onClick = { onSelectAll(visibleItems.map { it.id }) }
                            )
                            ContextualTopAction(
                                icon = Icons.Default.LinearScale,
                                label = "Intervalo",
                                testTag = "selection_interval_button",
                                onClick = { onSelectInterval(visibleItems.map { it.id }) }
                            )
                            ContextualTopAction(
                                icon = Icons.Default.Close,
                                label = "Cancelar",
                                testTag = "selection_cancel_button",
                                onClick = {
                                    showMoreMenu = false
                                    onClearSelection()
                                }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (selectionActive) 8.dp else 10.dp)
            ) {
                if (!selectionActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                favoritesOnly -> "Favoritos"
                                selectedTagFilter != null -> selectedTagFilter.labelEs
                                activeCategory != null -> activeCategory.labelEs
                                else -> "Explorar"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onNewNoteClick,
                                modifier = Modifier.testTag("explorer_new_note_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "Nueva nota", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = onCreateFolderClick,
                                modifier = Modifier.testTag("explorer_new_folder_button")
                            ) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "Nueva carpeta", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = onImportMediaClick,
                                modifier = Modifier.testTag("explorer_import_media_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Importar fotos", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = onImportDocsClick,
                                modifier = Modifier.testTag("explorer_import_docs_button")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = "Importar archivos", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = onOpenWifiClick,
                                modifier = Modifier.testTag("explorer_wifi_button")
                            ) {
                                Icon(Icons.Default.Wifi, contentDescription = "Transferencia Wi-Fi PC", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    // Storage Source Selector Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StorageSource.entries.forEach { source ->
                            FilterChip(
                                selected = selectedStorageSource == source,
                                onClick = { onSelectStorageSource(source) },
                                label = { Text(source.labelEs) }
                            )
                        }
                    }

                    if (!hasAllFilesAccess && selectedStorageSource == StorageSource.INTERNAL) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StoragePermissionBanner(
                            onRequestAccess = onRequestAllFilesAccess,
                            testTag = "explorer_storage_permission_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Illuminated Favorites & Color Tag Filter Row
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = primaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = primaryColor.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .testTag("explorer_favorites_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = favoritesOnly,
                                onClick = onToggleFavoritesFilter,
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = if (favoritesOnly) Amber500 else Amber500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Favoritos",
                                        fontWeight = if (favoritesOnly) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = primaryColor.copy(alpha = 0.20f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedLeadingIconColor = Amber500
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = favoritesOnly,
                                    borderColor = Amber500.copy(alpha = 0.65f),
                                    selectedBorderColor = primaryColor,
                                    borderWidth = 1.2.dp,
                                    selectedBorderWidth = 1.8.dp
                                ),
                                modifier = Modifier.testTag("explorer_favorites_chip")
                            )
                            ColorTag.entries.forEach { tag ->
                                val tagSelected = selectedTagFilter == tag
                                FilterChip(
                                    selected = tagSelected,
                                    onClick = { onToggleTagFilter(tag) },
                                    shape = RoundedCornerShape(12.dp),
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(tag.hex))
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tag.labelEs,
                                            fontWeight = if (tagSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = primaryColor.copy(alpha = 0.20f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = tagSelected,
                                        borderColor = MaterialTheme.colorScheme.outline,
                                        selectedBorderColor = primaryColor,
                                        borderWidth = 1.dp,
                                        selectedBorderWidth = 1.8.dp
                                    ),
                                    modifier = Modifier.testTag("explorer_tag_chip_${tag.name}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Breadcrumbs + Storage % Pill + Sort/View Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (activeCategory != null || selectedTagFilter != null || favoritesOnly) {
                        FilterChip(
                            selected = true,
                            onClick = onClearCategory,
                            label = {
                                Text(
                                    when {
                                        favoritesOnly -> "Filtro: Favoritos"
                                        selectedTagFilter != null -> "Etiqueta: ${selectedTagFilter.labelEs}"
                                        else -> "Categoría: ${activeCategory?.labelEs}"
                                    }
                                )
                            },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Quitar filtro", modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (currentFolderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.clickable { onNavigateFolderId(null) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Home, contentDescription = "Inicio", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(selectedStorageSource.labelEs, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            breadcrumbs.forEach { folder ->
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (folder.id == currentFolderId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.clickable { onNavigateFolderId(folder.id) }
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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .testTag("storage_percent_pill")
                        ) {
                            Text(
                                text = "$storageUsedPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (!selectionActive) {
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Ordenar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                SortField.entries.forEach { field ->
                                    DropdownMenuItem(
                                        text = { Text(field.labelEs) },
                                        trailingIcon = {
                                            if (sortField == field) {
                                                Icon(
                                                    imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            onSortChange(field)
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onToggleViewMode,
                            modifier = Modifier.testTag("explorer_view_mode_button")
                        ) {
                            Icon(
                                imageVector = if (viewMode == ViewMode.LIST) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = "Cambiar vista",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        }
                    }
                }
            }

            // Clipboard Banner
            AnimatedVisibility(visible = clipboard != null) {
                if (clipboard != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(clipboard.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = onCancelClipboard) { Text("Cancelar") }
                            Button(
                                onClick = onPasteHere,
                                modifier = Modifier.height(48.dp).testTag("explorer_paste_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pegar aquí")
                            }
                        }
                    }
                }
            }

            // Disconnected SD/USB State or Empty State or Items
            if (activeStorageStatus != null && !activeStorageStatus.isConnected) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${selectedStorageSource.labelEs}: No conectado",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Conecta una unidad externa compatible o usa el modo de prueba para importar o crear archivos aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { onToggleSimulateStorage(selectedStorageSource) }) {
                                Text("Simular conexión")
                            }
                            Button(onClick = onImportDocsClick) {
                                Text("Selector local")
                            }
                        }
                    }
                }
            } else if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when {
                                favoritesOnly -> "Aún no tienes elementos en Favoritos"
                                selectedTagFilter != null -> "No hay elementos con la etiqueta «${selectedTagFilter.labelEs}»"
                                activeCategory != null -> "No hay archivos en «${activeCategory.labelEs}»"
                                else -> "No hay elementos aquí"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (viewMode == ViewMode.LIST) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (selectedIds.isNotEmpty()) 96.dp else 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleItems, key = { it.id }) { entry ->
                        val selectionActive = selectedIds.isNotEmpty()
                        FileEntryListRow(
                            entry = entry,
                            childCount = if (entry.isFolder && !entry.isLocked) childCountMap[entry.id] ?: 0 else null,
                            isSelected = entry.id in selectedIds,
                            selectionMode = selectionActive,
                            onClick = {
                                if (selectionActive) onToggleSelect(entry.id)
                                else if (entry.isFolder) onOpenFolder(entry)
                                else onOpenFile(entry)
                            },
                            onLongClick = { onToggleSelect(entry.id) },
                            onShareClick = { onShareEntries(listOf(entry)) },
                            onRenameClick = { onRenameEntry(entry) },
                            onCopyClick = { onCopyIds(listOf(entry.id)) },
                            onMoveClick = { onMoveIds(listOf(entry.id)) },
                            onToggleFavoriteClick = { onToggleFavorite(entry) },
                            onColorTagClick = { onColorTagClick(entry) },
                            onEditTextClick = { onEditText(entry) },
                            onEncryptOrDecryptClick = { onEncryptOrDecrypt(entry) },
                            onRestoreBackupClick = { onRestoreBackup(entry) },
                            onLockToggleClick = { onLockToggleFolder(entry) },
                            onHideToggleClick = { onHideToggleFolder(entry) },
                            onZipClick = { onCompressIds(listOf(entry.id)) },
                            onExtractZipClick = { onExtractZip(entry) },
                            onDetailsClick = { onDetailsEntry(entry) },
                            onDeleteClick = { onDeleteIds(listOf(entry.id)) },
                            onToggleSelect = { onToggleSelect(entry.id) }
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    modifier = Modifier
                        .weight(1f)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (selectedIds.isNotEmpty()) 96.dp else 20.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleItems, key = { it.id }) { entry ->
                        FileEntryGridCard(
                            entry = entry,
                            childCount = if (entry.isFolder && !entry.isLocked) childCountMap[entry.id] ?: 0 else null,
                            isSelected = entry.id in selectedIds,
                            selectionMode = selectionActive,
                            onClick = {
                                if (selectionActive) onToggleSelect(entry.id)
                                else if (entry.isFolder) onOpenFolder(entry)
                                else onOpenFile(entry)
                            },
                            onLongClick = { onToggleSelect(entry.id) },
                            onShareClick = { onShareEntries(listOf(entry)) },
                            onRenameClick = { onRenameEntry(entry) },
                            onCopyClick = { onCopyIds(listOf(entry.id)) },
                            onMoveClick = { onMoveIds(listOf(entry.id)) },
                            onToggleFavoriteClick = { onToggleFavorite(entry) },
                            onColorTagClick = { onColorTagClick(entry) },
                            onEditTextClick = { onEditText(entry) },
                            onEncryptOrDecryptClick = { onEncryptOrDecrypt(entry) },
                            onRestoreBackupClick = { onRestoreBackup(entry) },
                            onLockToggleClick = { onLockToggleFolder(entry) },
                            onHideToggleClick = { onHideToggleFolder(entry) },
                            onZipClick = { onCompressIds(listOf(entry.id)) },
                            onExtractZipClick = { onExtractZip(entry) },
                            onDetailsClick = { onDetailsEntry(entry) },
                            onDeleteClick = { onDeleteIds(listOf(entry.id)) },
                            onToggleSelect = { onToggleSelect(entry.id) }
                        )
                    }
                }
            }
        }

        val selectedList = remember(selectedIds, allFiles) {
            allFiles.filter { it.id in selectedIds }
        }
        val imageItems = remember(selectedList) {
            selectedList.filter { !it.isFolder && it.mimeType.startsWith("image/") }
        }

        // Scrim & Floating Right-Aligned "Más" Menu
        if (selectionActive && showMoreMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .clickable { showMoreMenu = false }
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = 78.dp)
                    .width(260.dp)
                    .heightIn(max = 380.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .testTag("selection_more_menu")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 6.dp)
                ) {
                    MoreMenuRow(
                        icon = Icons.Default.Share,
                        label = "Enviar",
                        onClick = { showMoreMenu = false; onShareEntries(selectedList) }
                    )
                    MoreMenuRow(
                        icon = Icons.Default.VisibilityOff,
                        label = "Ocultar",
                        onClick = { showMoreMenu = false; onHideEntries(selectedIds.toList()) }
                    )
                    MoreMenuRow(
                        icon = Icons.Default.PushPin,
                        label = "Agregar al acceso directo",
                        onClick = { showMoreMenu = false; onPinShortcuts(selectedIds.toList()) }
                    )
                    MoreMenuRow(
                        icon = Icons.Default.DriveFileMove,
                        label = "Mover / Copiar a...",
                        onClick = { showMoreMenu = false; onMoveCopyPicker(selectedIds.toList()) }
                    )
                    MoreMenuRow(
                        icon = Icons.Default.FolderZip,
                        label = "Comprimir en ZIP",
                        onClick = { showMoreMenu = false; onCompressIds(selectedIds.toList()) }
                    )
                    if (selectedList.size == 1 && !selectedList.first().isFolder) {
                        val single = selectedList.first()
                        MoreMenuRow(
                            icon = Icons.Default.EnhancedEncryption,
                            label = if (single.name.endsWith(".mgenc", true)) "Descifrar (.mgenc)" else "Cifrar (.mgenc)",
                            onClick = { showMoreMenu = false; onEncryptOrDecrypt(single) }
                        )
                    }
                    if (imageItems.isNotEmpty()) {
                        MoreMenuRow(
                            icon = Icons.Default.PictureAsPdf,
                            label = "Imágenes a PDF (${imageItems.size})",
                            onClick = { showMoreMenu = false; onImagesToPdfClick(imageItems) }
                        )
                    }
                    MoreMenuRow(
                        icon = Icons.Default.Shield,
                        label = "Mover a Bóveda",
                        onClick = { showMoreMenu = false; onProtectSelectedToVault(selectedIds.toList()) }
                    )
                    if (selectedList.size == 1) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        MoreMenuRow(
                            icon = Icons.Default.Info,
                            label = "Propiedades e integridad",
                            onClick = { showMoreMenu = false; onDetailsEntry(selectedList.first()) }
                        )
                    }
                }
            }
        }

        // Fixed 5-Button Bottom Action Bar during selection
        AnimatedVisibility(
            visible = selectionActive,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selection_bottom_bar")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomSelectionAction(
                            icon = Icons.Default.ContentCopy,
                            label = "Copiar",
                            tint = MaterialTheme.colorScheme.primary,
                            badgeCount = selectedIds.size,
                            testTag = "sel_action_copy",
                            modifier = Modifier.weight(1f),
                            onClick = { showMoreMenu = false; onCopyIds(selectedIds.toList()) }
                        )
                        BottomSelectionAction(
                            icon = Icons.Default.ContentCut,
                            label = "Cortar",
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "sel_action_cut",
                            modifier = Modifier.weight(1f),
                            onClick = { showMoreMenu = false; onMoveIds(selectedIds.toList()) }
                        )
                        BottomSelectionAction(
                            icon = Icons.Default.Delete,
                            label = "Eliminar",
                            tint = Rose500,
                            testTag = "sel_action_delete",
                            modifier = Modifier.weight(1f),
                            onClick = { showMoreMenu = false; onDeleteIds(selectedIds.toList()) }
                        )
                        BottomSelectionAction(
                            icon = Icons.Default.Edit,
                            label = "Renombrar",
                            tint = MaterialTheme.colorScheme.onSurface,
                            testTag = "sel_action_rename",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showMoreMenu = false
                                if (selectedList.size == 1) {
                                    onRenameEntry(selectedList.first())
                                } else {
                                    onBulkRenameClick(selectedIds.toList())
                                }
                            }
                        )
                        BottomSelectionAction(
                            icon = Icons.Default.MoreVert,
                            label = "Más",
                            tint = if (showMoreMenu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            testTag = "sel_action_more",
                            modifier = Modifier.weight(1f),
                            onClick = { showMoreMenu = !showMoreMenu }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextualTopAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Color.White)
    }
}

@Composable
private fun BottomSelectionAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    badgeCount: Int? = null,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp)
            .testTag(testTag)
    ) {
        Box {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            if (badgeCount != null && badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99" else "$badgeCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoreMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
