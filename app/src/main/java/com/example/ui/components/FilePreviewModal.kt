package com.example.ui.components

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.FileEntryEntity
import com.example.services.ArchiveService
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

@Composable
fun FilePreviewModal(
    entry: FileEntryEntity,
    readText: (FileEntryEntity) -> String,
    onEditText: (FileEntryEntity) -> Unit,
    onShare: (FileEntryEntity) -> Unit,
    onExtractZip: (FileEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
        ) {
            // Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preview_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar vista previa")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatFileSize(entry.sizeBytes)} • ${entry.mimeType}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isEditableTextFile(entry)) {
                        IconButton(
                            onClick = { onEditText(entry) },
                            modifier = Modifier.testTag("preview_edit_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar archivo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(
                        onClick = { onShare(entry) },
                        modifier = Modifier.testTag("preview_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir archivo", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Content Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                val diskFile = entry.diskPath?.let { File(it) }
                val mime = entry.mimeType.lowercase()
                val lowerName = entry.name.lowercase()

                when {
                    diskFile == null || !diskFile.exists() -> {
                        Text(
                            text = "No se encontró el contenido del archivo.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    mime.startsWith("image/") -> {
                        val context = LocalContext.current
                        val scope = rememberCoroutineScope()
                        var applyingWallpaper by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = diskFile,
                                contentDescription = entry.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 58.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Button(
                                onClick = {
                                    if (applyingWallpaper) return@Button
                                    applyingWallpaper = true
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val bmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                                                    ?: error("No se pudo decodificar la imagen")
                                                WallpaperManager.getInstance(context).setBitmap(bmp)
                                                bmp.recycle()
                                                true
                                            }.getOrDefault(false)
                                        }
                                        applyingWallpaper = false
                                        Toast.makeText(
                                            context,
                                            if (ok) "Fondo de pantalla actualizado" else "No se pudo establecer el fondo de pantalla",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                enabled = !applyingWallpaper,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .height(48.dp)
                                    .testTag("preview_set_wallpaper_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Wallpaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (applyingWallpaper) "Aplicando..." else "Fondo de pantalla")
                            }
                        }
                    }
                    mime.startsWith("video/") -> {
                        VideoPreviewPlayer(file = diskFile)
                    }
                    mime.startsWith("audio/") -> {
                        AudioPreviewPlayer(file = diskFile, title = entry.name)
                    }
                    mime == "application/pdf" || lowerName.endsWith(".pdf") -> {
                        PdfPreviewViewer(file = diskFile)
                    }
                    ArchiveService.isArchiveFilename(entry.name) -> {
                        ZipPreviewViewer(
                            file = diskFile,
                            formatLabel = ArchiveService.detectArchiveFormatLabel(entry.name),
                            onExtract = {
                                onExtractZip(entry)
                                onDismiss()
                            }
                        )
                    }
                    mime.startsWith("text/") || mime == "application/json" ||
                        lowerName.endsWith(".txt") || lowerName.endsWith(".json") ||
                        lowerName.endsWith(".md") || lowerName.endsWith(".xml") ||
                        lowerName.endsWith(".log") || lowerName.endsWith(".csv") -> {
                        TextPreviewViewer(text = readText(entry))
                    }
                    else -> {
                        val context = LocalContext.current
                        val isApk = lowerName.endsWith(".apk")
                        val apkMeta = rememberApkMetadata(diskPath = diskFile.absolutePath, enabled = isApk)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            if (isApk) {
                                ApkIconOrFallback(
                                    diskPath = diskFile.absolutePath,
                                    contentDescription = apkMeta?.appLabel ?: entry.name,
                                    fallbackTint = MaterialTheme.colorScheme.primary,
                                    iconSize = 84.dp,
                                    cornerRadius = 18.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = when {
                                    isApk && !apkMeta?.appLabel.isNullOrBlank() -> apkMeta!!.appLabel!!
                                    isApk -> "Aplicación Android (APK)"
                                    else -> "Vista previa no disponible"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (isApk && (!apkMeta?.versionName.isNullOrBlank() || !apkMeta?.packageName.isNullOrBlank())) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        if (!apkMeta?.versionName.isNullOrBlank()) append("v${apkMeta!!.versionName}")
                                        if (!apkMeta?.packageName.isNullOrBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(apkMeta!!.packageName)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isApk) "Pulsa Instalar para ejecutar el APK en tu dispositivo." else "Puedes abrir este archivo con una aplicación compatible o compartirlo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    try {
                                        if (isApk && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                            if (!context.packageManager.canRequestPackageInstalls()) {
                                                val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                context.startActivity(settingsIntent)
                                                Toast.makeText(context, "Habilita 'Instalar apps desconocidas' para MiGestor", Toast.LENGTH_LONG).show()
                                                return@Button
                                            }
                                        }
                                        val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", diskFile)
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(apkUri, if (isApk) "application/vnd.android.package-archive" else entry.mimeType.ifBlank { "*/*" })
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            clipData = android.content.ClipData.newRawUri("APK", apkUri)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.localizedMessage ?: "No se pudo abrir el archivo", Toast.LENGTH_LONG).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("preview_open_install_button")
                            ) {
                                Icon(
                                    imageVector = if (isApk) Icons.Default.Unarchive else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isApk) "Instalar APK" else "Abrir archivo")
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onShare(entry) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("preview_share_button_secondary")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Compartir")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextPreviewViewer(text: String) {
    val clipboard = LocalClipboardManager.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = { clipboard.setText(AnnotatedString(text)) },
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copiar texto")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        ) {
            Text(
                text = text.ifEmpty { "(Archivo vacío)" },
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            )
        }
    }
}

@Composable
private fun AudioPreviewPlayer(file: File, title: String) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(1) }
    var positionMs by remember { mutableIntStateOf(0) }
    var sliderPos by remember { mutableFloatStateOf(0f) }

    val mediaPlayer = remember(file.absolutePath) {
        MediaPlayer().apply {
            setDataSource(context, Uri.fromFile(file))
            prepare()
            durationMs = duration.coerceAtLeast(1)
            setOnCompletionListener {
                isPlaying = false
                positionMs = 0
                sliderPos = 0f
            }
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = mediaPlayer.currentPosition
            sliderPos = positionMs.toFloat() / durationMs.toFloat()
            delay(200L)
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(16.dp))
            Slider(
                value = sliderPos.coerceIn(0f, 1f),
                onValueChange = { frac ->
                    sliderPos = frac
                    val target = (frac * durationMs).toInt()
                    mediaPlayer.seekTo(target)
                    positionMs = target
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatMillis(positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMillis(durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (mediaPlayer.isPlaying) {
                        mediaPlayer.pause()
                        isPlaying = false
                    } else {
                        mediaPlayer.start()
                        isPlaying = true
                    }
                },
                modifier = Modifier.height(50.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isPlaying) "Pausar" else "Reproducir")
            }
        }
    }
}

@Composable
private fun VideoPreviewPlayer(file: File) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setVideoURI(Uri.fromFile(file))
                setOnPreparedListener { mp ->
                    mp.isLooping = false
                    start()
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    )
}

@Composable
private fun PdfPreviewViewer(file: File) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val rendererHolder = remember(file.absolutePath) {
        runCatching {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fd)
            pageCount = renderer.pageCount
            Pair(fd, renderer)
        }.getOrNull()
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            renderedBitmap?.recycle()
            rendererHolder?.second?.close()
            rendererHolder?.first?.close()
        }
    }

    LaunchedEffect(rendererHolder, pageIndex) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        if (pageCount > 0 && pageIndex in 0 until pageCount) {
            renderer.openPage(pageIndex).use { page ->
                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                renderedBitmap?.recycle()
                renderedBitmap = bmp
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = renderedBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Página ${pageIndex + 1} de $pageCount",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            } else {
                Text("No se pudo renderizar el PDF", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (pageCount > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = { if (pageIndex > 0) pageIndex-- },
                    enabled = pageIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Página anterior")
                }
                Text(
                    text = "Página ${pageIndex + 1} de $pageCount",
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(
                    onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                    enabled = pageIndex < pageCount - 1
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Página siguiente")
                }
            }
        }
    }
}

@Composable
private fun ZipPreviewViewer(
    file: File,
    formatLabel: String,
    onExtract: () -> Unit
) {
    val entries = remember(file.absolutePath) {
        runCatching {
            val list = mutableListOf<Pair<String, Long>>()
            ZipInputStream(file.inputStream()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory) {
                        list.add(e.name to e.size.coerceAtLeast(0L))
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Archivo comprimido ($formatLabel)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Abre el explorador Comprimido para ver o extraer su contenido",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(onClick = onExtract, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir")
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entries) { (name, size) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (size > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatFileSize(size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMillis(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
