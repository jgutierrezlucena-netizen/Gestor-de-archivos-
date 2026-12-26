package com.example.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

data class ApkMetadata(
    val icon: ImageBitmap?,
    val appLabel: String?,
    val versionName: String?,
    val packageName: String?
)

object ApkIconCache {
    private const val MAX_CACHE_ENTRIES = 64
    private const val MIN_VALID_APK_BYTES = 128L
    private val EMPTY_METADATA = ApkMetadata(null, null, null, null)
    private val cache = LruCache<String, ApkMetadata>(MAX_CACHE_ENTRIES)

    private fun cacheKey(file: File): String =
        "${file.absolutePath}|${file.lastModified()}|${file.length()}"

    fun getCached(file: File): ApkMetadata? =
        cache.get(cacheKey(file))?.takeIf { it !== EMPTY_METADATA }

    suspend fun load(context: Context, apkPath: String): ApkMetadata? = withContext(Dispatchers.IO) {
        val file = File(apkPath)
        if (!file.exists() || !file.isFile || !file.canRead()) return@withContext null
        val key = cacheKey(file)
        cache.get(key)?.let { cached ->
            return@withContext if (cached === EMPTY_METADATA) null else cached
        }

        if (!isLikelyValidApkArchive(file)) {
            cache.put(key, EMPTY_METADATA)
            return@withContext null
        }

        val metadata = extractMetadata(context.applicationContext, file)
        cache.put(key, metadata ?: EMPTY_METADATA)
        metadata
    }

    internal fun isLikelyValidApkArchive(apkFile: File): Boolean {
        if (!apkFile.exists() || !apkFile.isFile || !apkFile.canRead()) return false
        if (apkFile.length() < MIN_VALID_APK_BYTES) return false
        return try {
            ZipFile(apkFile).use { zip ->
                val manifestEntry = zip.getEntry("AndroidManifest.xml")
                manifestEntry != null && !manifestEntry.isDirectory
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun extractMetadata(context: Context, apkFile: File): ApkMetadata? {
        return try {
            val pm = context.packageManager
            val path = apkFile.absolutePath
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, 0)
            } ?: return null

            val appInfo = pkgInfo.applicationInfo ?: return null
            // Both sourceDir and publicSourceDir must point to the APK path on disk
            // so Android resolves the embedded app icon and label instead of defaults.
            appInfo.sourceDir = path
            appInfo.publicSourceDir = path

            val drawable = runCatching { pm.getApplicationIcon(appInfo) }
                .getOrElse { runCatching { appInfo.loadIcon(pm) }.getOrNull() }
            val bitmap = drawable?.let { drawableToBitmap(it, 192) }
            val label = runCatching { pm.getApplicationLabel(appInfo)?.toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() && it != appInfo.packageName }

            ApkMetadata(
                icon = bitmap?.asImageBitmap(),
                appLabel = label,
                versionName = pkgInfo.versionName,
                packageName = pkgInfo.packageName
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetPx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return drawable.bitmap
            }
            val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(256) ?: targetPx
            val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(256) ?: targetPx
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}

fun isApkFilename(name: String): Boolean = name.lowercase().endsWith(".apk")

@Composable
fun rememberApkMetadata(diskPath: String?, enabled: Boolean): ApkMetadata? {
    val context = LocalContext.current
    val initial = if (enabled && !diskPath.isNullOrBlank()) {
        ApkIconCache.getCached(File(diskPath))
    } else null
    val state by produceState(initialValue = initial, key1 = diskPath, key2 = enabled) {
        if (!enabled || diskPath.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = ApkIconCache.load(context, diskPath)
    }
    return state
}

@Composable
fun ApkIconOrFallback(
    diskPath: String?,
    contentDescription: String?,
    fallbackTint: Color,
    iconSize: Dp,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val metadata = rememberApkMetadata(diskPath = diskPath, enabled = !diskPath.isNullOrBlank())
    val apkBitmap = metadata?.icon
    if (apkBitmap != null) {
        Image(
            bitmap = apkBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(iconSize)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Icon(
            imageVector = Icons.Default.Android,
            contentDescription = contentDescription,
            tint = fallbackTint,
            modifier = modifier.size(iconSize * 0.6f)
        )
    }
}
