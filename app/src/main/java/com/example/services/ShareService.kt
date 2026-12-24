package com.example.services

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.ShareHistoryDao
import com.example.data.model.FileEntryEntity
import com.example.data.model.ShareHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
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
            val shareable = entries.filter { !it.isFolder && !it.inTrash && it.diskPath != null }
            if (shareable.isEmpty()) error("No hay archivos válidos para compartir")

            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>()
            shareable.forEach { entry ->
                val file = File(entry.diskPath!!)
                if (file.exists()) {
                    uris.add(FileProvider.getUriForFile(context, authority, file))
                }
            }
            if (uris.isEmpty()) error("Los archivos seleccionados no existen en disco")

            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = shareable.first().mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_SUBJECT, shareable.first().name)
                    clipData = ClipData.newRawUri(shareable.first().name, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val commonMime = resolveCommonMimeType(shareable.map { it.mimeType })
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = commonMime
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooser = Intent.createChooser(intent, "Compartir con").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val first = shareable.first()
            shareHistoryDao.insert(
                ShareHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    fileId = first.id,
                    fileName = if (shareable.size == 1) first.name else "${first.name} (+${shareable.size - 1})",
                    fileSizeBytes = shareable.sumOf { it.sizeBytes },
                    mimeType = first.mimeType,
                    sharedAt = System.currentTimeMillis(),
                    itemCount = shareable.size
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

    private fun resolveCommonMimeType(mimes: List<String>): String {
        val prefixes = mimes.map { it.substringBefore('/') }.distinct()
        return if (prefixes.size == 1) "${prefixes.first()}/*" else "*/*"
    }
}
