package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FileEntryEntity
import com.example.ui.theme.Amber500
import java.io.File

/**
 * Maps common Android system folder names to their small white interior badge icon.
 */
fun systemFolderGlyph(folderName: String): ImageVector? {
    val key = folderName.trim().lowercase()
    return when {
        key == "dcim" || key == "camera" || key == "camara" || key == "cámara" -> Icons.Default.CameraAlt
        key == "download" || key == "downloads" || key == "descargas" -> Icons.Default.ArrowDownward
        key == "android" -> Icons.Default.Settings
        key == "movies" || key == "video" || key == "videos" || key == "películas" || key == "peliculas" -> Icons.Default.PlayArrow
        key == "music" || key == "ringtones" || key == "audio" || key == "música" || key == "musica" ||
            key == "podcasts" || key == "notifications" || key == "alarms" || key == "audiobooks" -> Icons.Default.MusicNote
        key == "pictures" || key == "screenshots" || key == "imágenes" || key == "imagenes" ||
            key == "capturas" || key == "fotos" -> Icons.Default.Image
        key == "documents" || key == "documentos" || key == "books" || key == "libros" -> Icons.Default.Description
        else -> null
    }
}

/**
 * Flat folder icon tinted dynamically from the active app theme's primary color,
 * with a small white interior glyph for common system folders.
 */
@Composable
fun FlatSystemFolderIcon(
    folderName: String,
    isLocked: Boolean = false,
    isHidden: Boolean = false,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val glyph = systemFolderGlyph(folderName)
    val primary = MaterialTheme.colorScheme.primary
    val darkenedTab = lerp(primary, Color.Black, 0.20f)
    val softenedFront = lerp(primary, Color.White, 0.14f)
    val backColor = if (isHidden) darkenedTab.copy(alpha = 0.62f) else darkenedTab
    val frontColor = if (isHidden) softenedFront.copy(alpha = 0.68f) else softenedFront

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Back tab silhouette
            val tabPath = Path().apply {
                moveTo(w * 0.06f, h * 0.25f)
                lineTo(w * 0.06f, h * 0.20f)
                quadraticTo(w * 0.06f, h * 0.14f, w * 0.13f, h * 0.14f)
                lineTo(w * 0.37f, h * 0.14f)
                quadraticTo(w * 0.42f, h * 0.14f, w * 0.45f, h * 0.19f)
                lineTo(w * 0.49f, h * 0.25f)
                lineTo(w * 0.87f, h * 0.25f)
                quadraticTo(w * 0.94f, h * 0.25f, w * 0.94f, h * 0.32f)
                lineTo(w * 0.94f, h * 0.80f)
                quadraticTo(w * 0.94f, h * 0.87f, w * 0.87f, h * 0.87f)
                lineTo(w * 0.13f, h * 0.87f)
                quadraticTo(w * 0.06f, h * 0.87f, w * 0.06f, h * 0.80f)
                close()
            }
            drawPath(path = tabPath, color = backColor)

            // Main flat rounded front face
            drawRoundRect(
                color = frontColor,
                topLeft = Offset(w * 0.06f, h * 0.28f),
                size = Size(w * 0.88f, h * 0.59f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
            )
        }

        if (glyph != null) {
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.96f),
                modifier = Modifier
                    .offset(y = (size * 0.08f))
                    .size(size * 0.38f)
            )
        }

        if (isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, Amber500.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Carpeta bloqueada",
                    tint = Amber500,
                    modifier = Modifier.size(11.dp)
                )
            }
        } else if (isHidden) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "Carpeta oculta",
                    tint = primary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Compact 4-column tile used in the Explorer (Local) screen on a clean white background,
 * themed dynamically with the active primary accent color.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExplorerCompactGridTile(
    entry: FileEntryEntity,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val (fileIcon, fileTint) = fileIconAndColor(entry)
    val showImageThumb = !entry.isFolder && !entry.inTrash &&
        entry.mimeType.startsWith("image/") && entry.diskPath != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else Color.Transparent
            )
            .border(
                width = if (isSelected) 1.5.dp else 0.dp,
                color = if (isSelected) primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("file_grid_${entry.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                entry.isFolder -> {
                    FlatSystemFolderIcon(
                        folderName = entry.name,
                        isLocked = entry.isLocked,
                        isHidden = entry.isHidden,
                        size = 54.dp
                    )
                }
                showImageThumb -> {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 0.5.dp,
                                color = primary.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        AsyncImage(
                            model = File(entry.diskPath!!),
                            contentDescription = entry.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                !entry.isFolder && !entry.inTrash && isApkFilename(entry.name) && entry.diskPath != null -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        ApkIconOrFallback(
                            diskPath = entry.diskPath,
                            contentDescription = entry.name,
                            fallbackTint = fileTint,
                            iconSize = 48.dp,
                            cornerRadius = 12.dp
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(fileTint.copy(alpha = 0.14f))
                            .border(
                                width = 0.6.dp,
                                color = fileTint.copy(alpha = 0.24f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = entry.name,
                            tint = fileTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            if (selectionMode || isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) primary
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) primary
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Seleccionado",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = entry.name,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                lineHeight = 13.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
