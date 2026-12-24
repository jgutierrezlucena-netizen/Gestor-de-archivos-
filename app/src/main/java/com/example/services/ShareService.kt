package com.example.services

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.local.ShareHistoryDao
import com.example.data.model.FileEntryEntity
import com.example.data.model.ShareHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

class ShareService(
    private val context: Context,
    private val shareHistoryDao: ShareHistoryDao
) {
    val recentSharesFlow: Flow<List<ShareHistoryEntity>> = shareHistoryDao.observeRecent()

    /**
     * Envío rápido directo mediante FileProvider: pasa referencias de URI nativas
     * sin copias en Base64 ni pérdida de calidad original.
     */
    suspend fun shareEntries(entries: List<FileEntryEntity>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val shareable = entries.filter { !it.isFolder && !it.inTrash && !it.diskPath.isNullOrBlank() }
            if (shareable.isEmpty()) error("No hay archivos válidos para compartir")

            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>()
            val resolvedMimes = ArrayList<String>()
            val validEntries = ArrayList<FileEntryEntity>()

            shareable.forEach { entry ->
                val file = File(entry.diskPath!!)
                if (file.exists() && file.isFile) {
                    val uri = FileProvider.getUriForFile(context, authority, file)
                    uris.add(uri)
                    resolvedMimes.add(resolveMimeType(file, entry.mimeType))
                    validEntries.add(entry)
                }
            }
            if (uris.isEmpty()) error("Los archivos seleccionados no existen en disco")

            val sendIntent = if (uris.size == 1) {
                val singleUri = uris.first()
                val singleEntry = validEntries.first()
                Intent(Intent.ACTION_SEND).apply {
                    type = resolvedMimes.first()
                    putExtra(Intent.EXTRA_STREAM, singleUri)
                    putExtra(Intent.EXTRA_SUBJECT, singleEntry.name)
                    clipData = ClipData.newUri(context.contentResolver, singleEntry.name, singleUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val commonMime = resolveCommonMimeType(resolvedMimes)
                val clip = ClipData.newUri(context.contentResolver, "Archivos", uris.first()).apply {
                    for (i in 1 until uris.size) {
                        addItem(ClipData.Item(uris[i]))
                    }
                }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = commonMime
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    clipData = clip
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooser = Intent.createChooser(sendIntent, "Compartir archivo").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

            val first = validEntries.first()
            shareHistoryDao.insert(
                ShareHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    fileId = first.id,
                    fileName = if (validEntries.size == 1) first.name else "${first.name} (+${validEntries.size - 1})",
                    fileSizeBytes = validEntries.sumOf { it.sizeBytes },
                    mimeType = resolvedMimes.first(),
                    sharedAt = System.currentTimeMillis(),
                    itemCount = validEntries.size
                )
            )

            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        shareHistoryDao.clearAll()
    }

    private fun resolveMimeType(file: File, fallbackMime: String?): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { mapped ->
                if (mapped.isNotBlank()) return mapped
            }
        }
        if (!fallbackMime.isNullOrBlank() && fallbackMime.contains("/")) {
            return fallbackMime
        }
        return "*/*"
    }

    private fun resolveCommonMimeType(mimes: List<String>): String {
        if (mimes.isEmpty()) return "*/*"
        val prefixes = mimes.map { it.substringBefore('/').ifBlank { "*" } }.distinct()
        return if (prefixes.size == 1 && prefixes.first() != "*") "${prefixes.first()}/*" else "*/*"
    }
}
