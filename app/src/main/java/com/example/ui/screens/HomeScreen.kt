package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.services.StorageStats
import com.example.ui.components.ApkIconOrFallback
import com.example.ui.components.StoragePermissionBanner
import com.example.ui.components.fileIconAndColor
import com.example.ui.components.isApkFilename
import com.example.ui.theme.CategoryBlue
import com.example.ui.theme.CategoryCoral
import com.example.ui.theme.CategoryPurple
import com.example.ui.theme.CategoryTeal
import com.example.ui.theme.CategoryYellow
import com.example.ui.theme.Emerald500
import com.example.ui.theme.ToolBlue
import com.example.ui.theme.ToolCyan
import com.example.ui.theme.ToolGray
import com.example.ui.theme.ToolIndigo
import com.example.ui.theme.ToolMagenta
import com.example.ui.theme.ToolOrange
import com.example.ui.theme.ToolSky
import com.example.ui.theme.ToolTeal
import com.example.ui.theme.ToolYellow
import com.example.ui.util.FileSortUtil
import com.example.ui.util.formatGbCompact
import com.example.ui.util.formatRelativeTimeEs
import java.io.File

private data class QuickCategoryBubble(
    val label: String,
    val category: FileCategory,
    val icon: ImageVector,
    val color: Color
)

private data class ToolTile(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val testTag: String,
    val onClick: () -> Unit
)

private data class RecentGroup(
    val header: String,
    val items: List<FileEntryEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    storageStats: StorageStats,
    categoryCounts: Map<FileCategory, Int>,
    categoryStorageBreakdown: Map<FileCategory, Long>,
    recentFiles: List<FileEntryEntity>,
    allFiles: List<FileEntryEntity>,
    hideRecentThumbnails: Boolean,
    wifiServerRunning: Boolean,
    hasAllFilesAccess: Boolean = true,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRequestAllFilesAccess: () -> Unit = {},
    onCategoryClick: (FileCategory) -> Unit,
    onOpenInternalStorageClick: () -> Unit,
    onOpenCleanupClick: () -> Unit,
    onOpenVaultClick: () -> Unit,
    onOpenArchiveExplorerClick: () -> Unit,
    onOpenSenderClick: () -> Unit,
    onOpenReceiverClick: () -> Unit = {},
    onOpenTextEditorClick: () -> Unit,
    onOpenNetworkClick: () -> Unit,
    onOpenTrashClick: () -> Unit,
    onOpenDownloadsClick: () -> Unit,
    onOpenWifiTransferClick: () -> Unit,
    onOpenAllToolsClick: () -> Unit,
    onToggleHideRecentThumbnails: () -> Unit,
    onOpenRecentAllClick: () -> Unit,
    onOpenFilePreview: (FileEntryEntity) -> Unit
) {
    val primaryAccent = MaterialTheme.colorScheme.primary

    // 5 flat circular category shortcuts
    val quickCategories = remember {
        listOf(
            QuickCategoryBubble("Imágenes", FileCategory.IMAGES, Icons.Default.Image, CategoryYellow),
            QuickCategoryBubble("Películas", FileCategory.VIDEOS, Icons.Default.Movie, CategoryPurple),
            QuickCategoryBubble("Libros", FileCategory.DOCUMENTS, Icons.Default.MenuBook, CategoryBlue),
            QuickCategoryBubble("Música", FileCategory.AUDIO, Icons.Default.MusicNote, CategoryCoral),
            QuickCategoryBubble("APP", FileCategory.APKS, Icons.Default.Android, CategoryTeal)
        )
    }

    // 2 rows x 5 columns flat colored rounded-square tools
    val toolTiles = listOf(
        ToolTile("Limpiador", Icons.Default.CleaningServices, ToolTeal, "tool_cleaner", onOpenCleanupClick),
        ToolTile("Bóveda", Icons.Default.Lock, primaryAccent, "tool_vault", onOpenVaultClick),
        ToolTile("Comprimido", Icons.Default.FolderZip, ToolIndigo, "tool_compressed", onOpenArchiveExplorerClick),
        ToolTile("Compartir", Icons.Default.Send, ToolYellow, "tool_sender", onOpenSenderClick),
        ToolTile("Editor", Icons.Default.EditNote, ToolSky, "tool_editor", onOpenTextEditorClick),
        ToolTile("Red", Icons.Default.Lan, ToolCyan, "tool_network", onOpenNetworkClick),
        ToolTile("Papelera", Icons.Default.DeleteOutline, ToolMagenta, "tool_trash", onOpenTrashClick),
        ToolTile("Descargas", Icons.Default.Download, ToolOrange, "tool_downloads", onOpenDownloadsClick),
        ToolTile("Ver en PC", Icons.Default.Computer, ToolBlue, "tool_wifi_pc", onOpenWifiTransferClick),
        ToolTile("Más", Icons.Default.Apps, ToolGray, "tool_all", onOpenAllToolsClick)
    )

    val byId = remember(allFiles) { allFiles.associateBy { it.id } }
    val recentGroups = remember(recentFiles, byId) {
        val nowMs = System.currentTimeMillis()
        val filteredReal = recentFiles
            .filter { entry ->
                !entry.isFolder &&
                    !entry.inTrash &&
                    !entry.inVault &&
                    !entry.isHidden &&
                    !entry.isDecoy &&
                    entry.diskPath?.contains("${File.separator}migestor_vault${File.separator}") != true &&
                    !entry.mimeType.equals("inode/directory", ignoreCase = true) &&
                    !entry.mimeType.equals("vnd.android.document/directory", ignoreCase = true)
            }
        val realFilesOnly = FileSortUtil.sortRecentFilesNewestFirst(filteredReal)
        realFilesOnly
            .groupBy { file ->
                val rel = formatRelativeTimeEs(file.modifiedAt, nowMs)
                val folderName = file.parentId?.let { byId[it]?.name } ?: "Interno"
                rel to folderName
            }
            .entries
            .mapNotNull { (key, files) ->
                val groupFiles = files.filter { entry ->
                    !entry.isFolder &&
                        !entry.mimeType.equals("inode/directory", ignoreCase = true) &&
                        !entry.mimeType.equals("vnd.android.document/directory", ignoreCase = true)
                }
                if (groupFiles.isEmpty()) return@mapNotNull null
                val (relTime, folderName) = key
                val countLabel = recentCountDescriptor(groupFiles)
                RecentGroup(
                    header = "$relTime · $countLabel de $folderName",
                    items = groupFiles
                )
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
                color = primaryAccent
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_pull_to_refresh")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        // 1. Compact Top Row of 5 Flat Circular Category Icons
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    quickCategories.forEach { cat ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCategoryClick(cat.category) }
                                .padding(vertical = 2.dp)
                                .testTag("home_cat_${cat.category.name}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(cat.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = cat.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        if (!hasAllFilesAccess) {
            item {
                StoragePermissionBanner(
                    onRequestAccess = onRequestAllFilesAccess,
                    testTag = "home_storage_permission_button"
                )
            }
        }

        // 2. Two Compact Side-by-Side Storage Cards
        item {
            val usedFraction = if (storageStats.deviceTotalBytes > 0L) {
                (storageStats.deviceUsedBytes.toFloat() / storageStats.deviceTotalBytes.toFloat()).coerceIn(0.02f, 1f)
            } else 0.15f
            val usedPercent = (usedFraction * 100f).toInt().coerceIn(0, 100)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left Card: Internal Storage with Circular % Indicator
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenInternalStorageClick() }
                        .testTag("home_internal_storage_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Almacenamiento interno",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 6.5.dp.toPx()
                                val inset = stroke / 2f
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = primaryAccent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * usedFraction,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "$usedPercent%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${formatGbCompact(storageStats.deviceUsedBytes)} / ${formatGbCompact(storageStats.deviceTotalBytes)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right Card: Storage Analyzer with Pie Chart
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenCleanupClick() }
                        .testTag("home_space_analyzer_card")
                ) {
                    val pieSlices = remember(categoryStorageBreakdown, primaryAccent) {
                        val raw = listOf(
                            CategoryYellow to (categoryStorageBreakdown[FileCategory.IMAGES] ?: 0L).toFloat(),
                            CategoryPurple to (categoryStorageBreakdown[FileCategory.VIDEOS] ?: 0L).toFloat(),
                            CategoryBlue to (categoryStorageBreakdown[FileCategory.DOCUMENTS] ?: 0L).toFloat(),
                            CategoryCoral to (categoryStorageBreakdown[FileCategory.AUDIO] ?: 0L).toFloat(),
                            CategoryTeal to ((categoryStorageBreakdown[FileCategory.APKS] ?: 0L) +
                                (categoryStorageBreakdown[FileCategory.ARCHIVES] ?: 0L) +
                                (categoryStorageBreakdown[FileCategory.OTHER] ?: 0L)).toFloat()
                        )
                        val sum = raw.sumOf { it.second.toDouble() }.toFloat()
                        if (sum <= 0f) {
                            listOf(
                                CategoryYellow to 0.30f,
                                CategoryPurple to 0.25f,
                                CategoryBlue to 0.20f,
                                CategoryCoral to 0.15f,
                                CategoryTeal to 0.10f
                            )
                        } else {
                            raw.filter { it.second > 0f }.map { it.first to (it.second / sum) }
                        }
                    }

                    val totalIndexedCount = remember(categoryCounts) { categoryCounts.values.sum() }

                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Analizador de almacenamiento",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                var start = -90f
                                pieSlices.forEach { (sliceColor, fraction) ->
                                    val sweep = (360f * fraction).coerceAtLeast(10f)
                                    drawArc(
                                        color = sliceColor,
                                        startAngle = start,
                                        sweepAngle = sweep,
                                        useCenter = true,
                                        topLeft = Offset.Zero,
                                        size = size
                                    )
                                    start += sweep
                                }
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.28f),
                                    radius = size.minDimension * 0.20f
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (totalIndexedCount > 0) "$totalIndexedCount archivos analizados" else "Liberar espacio",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = primaryAccent,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Single White Tools Card (2 rows x 5 columns)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)) {
                    if (wifiServerRunning) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Emerald500.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Servidor Wi-Fi activo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald500,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    toolTiles.chunked(5).forEachIndexed { rowIdx, rowItems ->
                        if (rowIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowItems.forEach { tool ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { tool.onClick() }
                                        .padding(vertical = 4.dp, horizontal = 2.dp)
                                        .testTag(tool.testTag),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tool.color),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tool.icon,
                                            contentDescription = tool.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = tool.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSenderClick,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_quick_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Enviar",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onOpenReceiverClick,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_quick_receive_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recibir",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4. "Archivo reciente" Card with eye privacy icon, > arrow, and 4 square rounded thumbnails
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenRecentAllClick() }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("recent_header_title_button"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Archivo reciente",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleHideRecentThumbnails,
                                modifier = Modifier.testTag("recent_privacy_eye_button")
                            ) {
                                Icon(
                                    imageVector = if (hideRecentThumbnails) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (hideRecentThumbnails) "Mostrar privados" else "Ocultar privados",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenRecentAllClick,
                                modifier = Modifier.testTag("recent_view_all_arrow")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Ver todos los archivos recientes",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    if (recentGroups.isEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No hay archivos recientes disponibles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    } else {
                        recentGroups.take(4).forEachIndexed { idx, group ->
                            if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = group.header,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val rowItems = group.items.take(4)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { file ->
                                    RecentSquareThumbnail(
                                        file = file,
                                        hideThumbnail = hideRecentThumbnails,
                                        onClick = { onOpenFilePreview(file) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
        }
    }
}

private fun recentCountDescriptor(files: List<FileEntryEntity>): String {
    val count = files.size
    val allImages = files.all { it.mimeType.startsWith("image/") }
    val allVideos = files.all { it.mimeType.startsWith("video/") }
    val allAudio = files.all { it.mimeType.startsWith("audio/") }
    return when {
        allImages -> if (count == 1) "1 imagen" else "$count imágenes"
        allVideos -> if (count == 1) "1 video" else "$count videos"
        allAudio -> if (count == 1) "1 audio" else "$count audios"
        else -> if (count == 1) "1 archivo" else "$count archivos"
    }
}

@Composable
private fun RecentSquareThumbnail(
    file: FileEntryEntity,
    hideThumbnail: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, tint) = fileIconAndColor(file)
    val isImage = file.mimeType.startsWith("image/") && file.diskPath != null

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (hideThumbnail) MaterialTheme.colorScheme.surfaceVariant
                else tint.copy(alpha = 0.10f)
            )
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .testTag("recent_thumb_${file.id}"),
        contentAlignment = Alignment.Center
    ) {
        when {
            hideThumbnail -> {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "Miniatura oculta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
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
            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(6.dp)
                ) {
                    if (isApkFilename(file.name) && file.diskPath != null) {
                        ApkIconOrFallback(
                            diskPath = file.diskPath,
                            contentDescription = file.name,
                            fallbackTint = tint,
                            iconSize = 32.dp,
                            cornerRadius = 8.dp
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = file.name,
                            tint = tint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
