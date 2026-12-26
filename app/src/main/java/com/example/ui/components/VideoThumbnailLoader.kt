package com.example.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoThumbnailCache {
    private const val MAX_ENTRIES = 64
    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)
    private val failedKeys = mutableSetOf<String>()

    private fun cacheKey(file: File): String =
        "${file.absolutePath}|${file.lastModified()}|${file.length()}"

    fun getCached(file: File): ImageBitmap? = cache.get(cacheKey(file))

    suspend fun load(videoPath: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = File(videoPath)
        if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
            return@withContext null
        }
        val key = cacheKey(file)
        cache.get(key)?.let { return@withContext it }
        synchronized(failedKeys) {
            if (key in failedKeys) return@withContext null
        }

        val bitmap: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    ThumbnailUtils.createVideoThumbnail(file, Size(320, 320), null)
                }.getOrNull()
            } else {
                @Suppress("DEPRECATION")
                runCatching {
                    ThumbnailUtils.createVideoThumbnail(
                        file.absolutePath,
                        MediaStore.Video.Thumbnails.MINI_KIND
                    )
                }.getOrNull()
            } ?: runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    retriever.getFrameAtTime(0L)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        } catch (_: Exception) {
            null
        }

        val imageBitmap = bitmap?.asImageBitmap()
        if (imageBitmap != null) {
            cache.put(key, imageBitmap)
        } else {
            synchronized(failedKeys) {
                if (failedKeys.size > 256) failedKeys.clear()
                failedKeys.add(key)
            }
        }
        imageBitmap
    }
}

@Composable
fun VideoThumbnailOrFallback(
    diskPath: String?,
    contentDescription: String?,
    fallbackTint: Color,
    modifier: Modifier = Modifier
) {
    val initial = if (!diskPath.isNullOrBlank()) VideoThumbnailCache.getCached(File(diskPath)) else null
    val thumb by produceState(initialValue = initial, key1 = diskPath) {
        if (diskPath.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = VideoThumbnailCache.load(diskPath)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.Default.VideoFile,
                contentDescription = contentDescription,
                tint = fallbackTint,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
