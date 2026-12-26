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
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.unit.sp
import com.example.data.model.ArchiveExtractMode
import com.example.data.model.ColorTag
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.data.model.SortField
import com.example.data.model.StorageSource
import com.example.data.model.ViewMode
import com.example.services.ArchiveService
import com.example.ui.components.ExplorerCompactGridTile
import com.example.ui.components.FileEntryListRow
import com.example.ui.components.StoragePermissionBanner
import com.example.ui.theme.Rose500
import com.example.ui.viewmodel.ClipboardState

@OptIn(ExperimentalMaterial3Api::class)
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
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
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
    onExtractArchiveDirect: (FileEntryEntity, ArchiveExtractMode) -> Unit = { _, _ -> },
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual Top Selection Header (replaces top bar when selecting)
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

            // Thin White Breadcrumb Bar (`/ > storage > emulated > 0` + right `%` pill)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (activeCategory != null || selectedTagFilter != null || favoritesOnly) {
                            FilterChip(
                                selected = true,
                                onClick = onClearCategory,
                                label = {
                                    Text(
                                        text = when {
                                            favoritesOnly -> "Filtro: Favoritos"
                                            selectedTagFilter != null -> "Etiqueta: ${selectedTagFilter.labelEs}"
                                            else -> activeCategory?.labelEs ?: "Filtrado"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Quitar filtro",
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                                    .testTag("explorer_breadcrumb_bar"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val rootSegments = when (selectedStorageSource) {
                                    StorageSource.INTERNAL -> listOf("/", "storage", "emulated", "0")
                                    StorageSource.SD_CARD -> listOf("/", "storage", "SD")
                                    StorageSource.USB_OTG -> listOf("/", "storage", "USB OTG")
                                }
                                rootSegments.forEachIndexed { index, segment ->
                                    val isLastRoot = index == rootSegments.lastIndex && breadcrumbs.isEmpty()
                                    if (index > 0) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = segment,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isLastRoot) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (isLastRoot) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onNavigateFolderId(null) }
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    )
                                }

                                breadcrumbs.forEach { folder ->
                                    val isCurrent = folder.id == currentFolderId
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (isCurrent) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onNavigateFolderId(folder.id) }
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Compact storage usage percentage tag on right
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .border(
                                    width = 0.8.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    shape = CircleShape
                                )
                                .testTag("storage_percent_pill")
                        ) {
                            Text(
                                text = "$storageUsedPercent%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                }
            }

            if (!hasAllFilesAccess && selectedStorageSource == StorageSource.INTERNAL && !selectionActive) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    StoragePermissionBanner(
                        onRequestAccess = onRequestAllFilesAccess,
                        testTag = "explorer_storage_permission_button"
                    )
                }
            }

            // Clipboard Banner
            AnimatedVisibility(visible = clipboard != null) {
                if (clipboard != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(clipboard.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = onCancelClipboard) { Text("Cancelar") }
                            Button(
                                onClick = onPasteHere,
                                modifier = Modifier.height(40.dp).testTag("explorer_paste_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Pegar")
                            }
                        }
                    }
                }
            }

            // Disconnected SD/USB State, Empty State, 4-Column Grid, or List View
            val explorerPullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                state = explorerPullState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = explorerPullState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                        containerColor = MaterialTheme.colorScheme.surface,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag("explorer_pull_to_refresh")
            ) {
                if (activeStorageStatus != null && !activeStorageStatus.isConnected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(28.dp),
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
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when {
                                    favoritesOnly -> "Aún no tienes elementos en Favoritos"
                                    selectedTagFilter != null -> "No hay elementos con la etiqueta «${selectedTagFilter.labelEs}»"
                                    activeCategory != null -> "No hay archivos en «${activeCategory.labelEs}»"
                                    else -> "Carpeta vacía"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (viewMode == ViewMode.LIST) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .imePadding(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = if (selectionActive) 96.dp else 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleItems, key = { it.id }) { entry ->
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
                                onExtractHereClick = { onExtractArchiveDirect(entry, ArchiveExtractMode.SAME_FOLDER) },
                                onExtractToFolderClick = { onExtractArchiveDirect(entry, ArchiveExtractMode.SUBFOLDER) },
                                onDetailsClick = { onDetailsEntry(entry) },
                                onDeleteClick = { onDeleteIds(listOf(entry.id)) },
                                onToggleSelect = { onToggleSelect(entry.id) }
                            )
                        }
                    }
                } else {
                    // Clean 4-column flat folder/file grid on white background
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .imePadding(),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = 10.dp,
                            bottom = if (selectionActive) 96.dp else 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visibleItems, key = { it.id }) { entry ->
                            ExplorerCompactGridTile(
                                entry = entry,
                                isSelected = entry.id in selectedIds,
                                selectionMode = selectionActive,
                                onClick = {
                                    if (selectionActive) onToggleSelect(entry.id)
                                    else if (entry.isFolder) onOpenFolder(entry)
                                    else onOpenFile(entry)
                                },
                                onLongClick = { onToggleSelect(entry.id) }
                            )
                        }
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
                    if (selectedList.size == 1 && !selectedList.first().isFolder && ArchiveService.isArchiveFilename(selectedList.first().name)) {
                        val singleArchive = selectedList.first()
                        MoreMenuRow(
                            icon = Icons.Default.Unarchive,
                            label = "Extraer aquí",
                            onClick = {
                                showMoreMenu = false
                                onExtractArchiveDirect(singleArchive, ArchiveExtractMode.SAME_FOLDER)
                            }
                        )
                        MoreMenuRow(
                            icon = Icons.Default.CreateNewFolder,
                            label = "Extraer en una carpeta",
                            onClick = {
                                showMoreMenu = false
                                onExtractArchiveDirect(singleArchive, ArchiveExtractMode.SUBFOLDER)
                            }
                        )
                        MoreMenuRow(
                            icon = Icons.Default.FolderZip,
                            label = "Ver contenido",
                            onClick = {
                                showMoreMenu = false
                                onExtractZip(singleArchive)
                            }
                        )
                    } else {
                        MoreMenuRow(
                            icon = Icons.Default.FolderZip,
                            label = "Comprimir en ZIP",
                            onClick = { showMoreMenu = false; onCompressIds(selectedIds.toList()) }
                        )
                    }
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
                        val single = selectedList.first()
                        if (single.isFolder) {
                            MoreMenuRow(
                                icon = Icons.Default.Shield,
                                label = if (single.isLocked) "Quitar bloqueo" else "Bloquear carpeta",
                                onClick = { showMoreMenu = false; onLockToggleFolder(single) }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        MoreMenuRow(
                            icon = Icons.Default.Info,
                            label = "Propiedades e integridad",
                            onClick = { showMoreMenu = false; onDetailsEntry(single) }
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
