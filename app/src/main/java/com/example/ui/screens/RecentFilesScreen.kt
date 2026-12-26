package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.services.ArchiveService
import com.example.ui.components.ApkIconOrFallback
import com.example.ui.components.VideoThumbnailOrFallback
import com.example.ui.components.fileIconAndColor
import com.example.ui.components.isApkFilename
import com.example.ui.theme.Rose500
import com.example.ui.util.FileSortUtil
import com.example.ui.util.formatFileSize
import com.example.ui.util.formatRelativeTimeEs
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(
    recentFiles: List<FileEntryEntity>,
    allFiles: List<FileEntryEntity>,
    hideThumbnails: Boolean,
    isScanning: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onToggleHideThumbnails: () -> Unit,
    onOpenFile: (FileEntryEntity) -> Unit,
    onShareFile: (FileEntryEntity) -> Unit,
    onDetailsFile: (FileEntryEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var searchVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    // Defensive strict file-only filter + newest-first numeric timestamp ordering (unlimited)
    val realFilesOnly = remember(recentFiles) {
        val filtered = recentFiles.filter { entry ->
            !entry.isFolder &&
                !entry.inTrash &&
                !entry.inVault &&
                !entry.isHidden &&
                !entry.isDecoy &&
                entry.diskPath?.contains("${File.separator}migestor_vault${File.separator}") != true &&
                !entry.mimeType.equals("inode/directory", ignoreCase = true) &&
                !entry.mimeType.equals("vnd.android.document/directory", ignoreCase = true)
        }
        FileSortUtil.sortRecentFilesNewestFirst(filtered)
    }

    val categoryCounts = remember(realFilesOnly) {
        realFilesOnly.groupingBy { it.category }.eachCount()
    }

    val displayedFiles = remember(realFilesOnly, selectedCategory, query) {
        val cleanQuery = query.trim()
        realFilesOnly.filter { file ->
            val catMatch = selectedCategory == null || file.category == selectedCategory!!.name
            val queryMatch = cleanQuery.isEmpty() || file.name.contains(cleanQuery, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    val primary = MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("recent_files_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Solid themed top bar matching the rest of MiGestor
            Surface(
                color = primary,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("recent_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Archivos recientes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (displayedFiles.size == 1) {
                                "1 archivo • más reciente primero"
                            } else {
                                "${displayedFiles.size} archivos • más recientes primero"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleHideThumbnails,
                        modifier = Modifier.testTag("recent_screen_privacy_button")
                    ) {
                        Icon(
                            imageVector = if (hideThumbnails) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (hideThumbnails) "Mostrar miniaturas" else "Ocultar miniaturas",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            if (searchVisible) {
                                searchVisible = false
                                query = ""
                            } else {
                                searchVisible = true
                            }
                        },
                        modifier = Modifier.testTag("recent_screen_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (searchVisible) "Cerrar búsqueda" else "Buscar en recientes",
                            tint = Color.White
                        )
                    }
                }
            }

            if (isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = primary
                )
            }

            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filtrar archivos recientes por nombre...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("recent_screen_search_input")
                )
            }

            // Category filter chips with exact counts and preserved newest-first order
            val filterOptions = remember {
                listOf(
                    null to "Todos",
                    FileCategory.IMAGES to "Imágenes",
                    FileCategory.VIDEOS to "Videos",
                    FileCategory.DOCUMENTS to "Documentos",
                    FileCategory.APKS to "APK",
                    FileCategory.ARCHIVES to "Comprimidos",
                    FileCategory.AUDIO to "Audio",
                    FileCategory.DOWNLOADS to "Descargas",
                    FileCategory.OTHER to "Otros"
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterOptions.forEach { (cat, label) ->
                    val count = if (cat == null) {
                        realFilesOnly.size
                    } else {
                        categoryCounts[cat.name] ?: 0
                    }
                    if (cat == null || count > 0) {
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("$label ($count)") },
                            modifier = Modifier.testTag("recent_filter_${cat?.name ?: "ALL"}")
                        )
                    }
                }
            }

            val pullRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                        containerColor = MaterialTheme.colorScheme.surface,
                        color = primary
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag("recent_pull_to_refresh")
            ) {
                if (displayedFiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (realFilesOnly.isEmpty()) {
                                    "No hay archivos recientes disponibles."
                                } else {
                                    "Ningún archivo coincide con el filtro."
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Solo se muestran archivos reales ordenados del más nuevo al más antiguo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val nowMs = remember(displayedFiles) { System.currentTimeMillis() }
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columns = when {
                            maxWidth >= 600.dp -> GridCells.Adaptive(minSize = 140.dp)
                            maxWidth < 340.dp || fontScale > 1.25f -> GridCells.Fixed(2)
                            else -> GridCells.Fixed(3)
                        }
                        LazyVerticalGrid(
                            columns = columns,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(displayedFiles, key = { it.diskPath ?: it.id }) { file ->
                                RecentFileGridCard(
                                    file = file,
                                    nowMs = nowMs,
                                    hideThumbnail = hideThumbnails,
                                    onClick = { onOpenFile(file) },
                                    onShare = { onShareFile(file) },
                                    onDetails = { onDetailsFile(file) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentFileGridCard(
    file: FileEntryEntity,
    nowMs: Long,
    hideThumbnail: Boolean,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (defaultIcon, tint) = fileIconAndColor(file)
    val lowerName = file.name.lowercase()
    val isPdf = lowerName.endsWith(".pdf") || file.mimeType.equals("application/pdf", ignoreCase = true)
    val isArchive = ArchiveService.isArchiveFilename(file.name)
    val isApk = isApkFilename(file.name)
    val isImage = !hideThumbnail && file.mimeType.startsWith("image/") && file.diskPath != null
    val isVideo = !hideThumbnail && file.mimeType.startsWith("video/") && file.diskPath != null
    val extBadge = remember(file.name) {
        file.name.substringAfterLast('.', "")
            .uppercase()
            .take(5)
            .takeIf { it.isNotBlank() && it != file.name.uppercase() }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .testTag("recent_grid_card_${file.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Thumbnail / Representative Icon Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.08f)
                        .background(
                            if (hideThumbnail) MaterialTheme.colorScheme.surfaceVariant
                            else tint.copy(alpha = 0.10f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        hideThumbnail -> {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = "Miniatura oculta",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        isImage -> {
                            AsyncImage(
                                model = File(file.diskPath!!),
                                contentDescription = file.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        isVideo -> {
                            VideoThumbnailOrFallback(
                                diskPath = file.diskPath,
                                contentDescription = file.name,
                                fallbackTint = tint,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        isApk && file.diskPath != null -> {
                            ApkIconOrFallback(
                                diskPath = file.diskPath,
                                contentDescription = file.name,
                                fallbackTint = tint,
                                iconSize = 48.dp,
                                cornerRadius = 12.dp
                            )
                        }
                        isPdf -> {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = file.name,
                                tint = Rose500,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        isArchive -> {
                            Icon(
                                imageVector = Icons.Default.FolderZip,
                                contentDescription = file.name,
                                tint = tint,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = defaultIcon,
                                contentDescription = file.name,
                                tint = tint,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // Corner overflow menu icon (preserves full 48.dp minimum touch target)
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("recent_card_menu_${file.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = if (isImage || isVideo) 0.40f else 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Opciones",
                                    tint = if (isImage || isVideo) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                                text = { Text("Abrir") },
                                onClick = { menuExpanded = false; onClick() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                text = { Text("Compartir") },
                                onClick = { menuExpanded = false; onShare() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                text = { Text("Detalles") },
                                onClick = { menuExpanded = false; onDetails() }
                            )
                        }
                    }

                    // Subtle format badge in bottom-left for non-photo cards
                    if (!hideThumbnail && !isImage && !isVideo && extBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = extBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (isPdf) Rose500 else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Bottom File Name & Brief Metadata
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${formatFileSize(file.sizeBytes)} · ${formatRelativeTimeEs(file.modifiedAt, nowMs)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
