package com.example.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.example.data.local.FileItemDao
import com.example.data.model.ArchiveExtractMode
import com.example.data.model.ArchiveInspectionResult
import com.example.data.model.CleanupScanResult
import com.example.data.model.ColorTag
import com.example.data.model.DuplicateGroup
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.data.model.IntegrityCheckResult
import com.example.data.model.SecuritySettings
import com.example.data.model.StorageSource
import com.example.data.model.ZipCompressionLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class StorageStats(
    val usedByAppBytes: Long,
    val deviceUsedBytes: Long,
    val deviceTotalBytes: Long,
    val deviceAvailableBytes: Long
)

data class BackupRestoreSummary(
    val restoredItemsCount: Int,
    val recommendedTrashDays: Int?,
    val recommendedAutoLock: Boolean?
)

class FileService(
    private val context: Context,
    private val fileDao: FileItemDao
) {
    private val storageRoot: File by lazy {
        File(context.filesDir, "migestor_storage").apply {
            if (!exists()) mkdirs()
        }
    }

    val vaultRoot: File by lazy {
        File(context.filesDir, "migestor_vault").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }
    }

    private fun ensureVaultNoMedia(): File {
        if (!vaultRoot.exists()) vaultRoot.mkdirs()
        val noMedia = File(vaultRoot, ".nomedia")
        if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        return vaultRoot
    }

    private fun isInsideVaultRoot(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val vaultCanonical = vaultRoot.canonicalPath
            val targetCanonical = File(path).canonicalPath
            targetCanonical == vaultCanonical || targetCanonical.startsWith(vaultCanonical + File.separator)
        }.getOrElse {
            val vaultAbs = vaultRoot.absolutePath
            path == vaultAbs || path.startsWith(vaultAbs + File.separator)
        }
    }

    val allFilesFlow: Flow<List<FileEntryEntity>> = fileDao.observeAll()
    val trashFilesFlow: Flow<List<FileEntryEntity>> = fileDao.observeTrash()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val currentCount = fileDao.countAll()
        if (currentCount > 0) {
            // Remove legacy invalid fake APK sample from earlier installs if still present
            val legacyInvalidApks = fileDao.getAllNow().filter { entry ->
                !entry.isFolder &&
                    entry.name == "MiGestor_v0.8_antiguo.apk" &&
                    entry.sizeBytes < 256L &&
                    (entry.diskPath?.startsWith(storageRoot.absolutePath) == true)
            }
            if (legacyInvalidApks.isNotEmpty()) {
                legacyInvalidApks.forEach { entry ->
                    entry.diskPath?.let { path -> File(path).delete() }
                }
                fileDao.deleteByIds(legacyInvalidApks.map { it.id })
            }
            return@withContext
        }
        if (currentCount == 0) {
            val now = System.currentTimeMillis()
            val docsId = UUID.randomUUID().toString()
            val imgsId = UUID.randomUUID().toString()
            val downId = UUID.randomUUID().toString()
            val audioId = UUID.randomUUID().toString()
            val apksId = UUID.randomUUID().toString()
            val emptyTempId = UUID.randomUUID().toString()

            val folders = listOf(
                FileEntryEntity(
                    id = docsId,
                    name = "Documentos",
                    isFolder = true,
                    category = FileCategory.DOCUMENTS.name,
                    colorTag = ColorTag.TRABAJO.name,
                    isFavorite = true,
                    createdAt = now - 86_400_000L * 4,
                    modifiedAt = now - 3_600_000L * 6
                ),
                FileEntryEntity(
                    id = imgsId,
                    name = "Imágenes",
                    isFolder = true,
                    category = FileCategory.IMAGES.name,
                    colorTag = ColorTag.PERSONAL.name,
                    createdAt = now - 86_400_000L * 5,
                    modifiedAt = now - 3_600_000L * 12
                ),
                FileEntryEntity(
                    id = downId,
                    name = "Descargas",
                    isFolder = true,
                    category = FileCategory.DOWNLOADS.name,
                    createdAt = now - 86_400_000L * 3,
                    modifiedAt = now - 1_800_000L
                ),
                FileEntryEntity(
                    id = audioId,
                    name = "Música y Notas",
                    isFolder = true,
                    category = FileCategory.AUDIO.name,
                    createdAt = now - 86_400_000L * 7,
                    modifiedAt = now - 86_400_000L
                ),
                FileEntryEntity(
                    id = apksId,
                    name = "APKs",
                    isFolder = true,
                    category = FileCategory.APKS.name,
                    createdAt = now - 86_400_000L * 2,
                    modifiedAt = now - 7_200_000L
                ),
                FileEntryEntity(
                    id = emptyTempId,
                    name = "Carpeta_Temporal_Vacia",
                    isFolder = true,
                    category = FileCategory.OTHER.name,
                    createdAt = now - 86_400_000L * 10,
                    modifiedAt = now - 86_400_000L * 10
                )
            )
            fileDao.upsertAll(folders)

            val summaryContent = """
                MiGestor - Resumen de Arquitectura Segura
                ==========================================
                • Almacenamiento privado aislado en el dispositivo.
                • Credenciales protegidas con hash SHA-256 + sal aleatoria.
                • Cifrado AES-256-GCM con derivación PBKDF2 para respaldos y paquetes.
                • Papelera con restauración en un toque y borrado seguro por sobrescritura.
                • Envío directo mediante URI nativo sin pérdida de calidad.
            """.trimIndent()

            createSampleTextFile(
                name = "Resumen_Proyecto_MiGestor.txt",
                parentId = docsId,
                inVault = false,
                category = FileCategory.DOCUMENTS,
                content = summaryContent,
                mimeType = "text/plain",
                modifiedAt = now - 3_600_000L,
                isFavorite = true,
                colorTag = ColorTag.IMPORTANTE.name
            )

            // Duplicate file for testing the duplicate detector
            createSampleTextFile(
                name = "Copia_Resumen_MiGestor.txt",
                parentId = downId,
                inVault = false,
                category = FileCategory.DOWNLOADS,
                content = summaryContent,
                mimeType = "text/plain",
                modifiedAt = now - 1_500_000L
            )

            createSampleTextFile(
                name = "configuracion_respaldo.json",
                parentId = docsId,
                inVault = false,
                category = FileCategory.DOCUMENTS,
                content = """
                    {
                      "app": "MiGestor",
                      "version": "1.0.0",
                      "cifrado": "AES-256-GCM",
                      "autovaciadoPapeleraDias": 30,
                      "compresionZip": true
                    }
                """.trimIndent(),
                mimeType = "application/json",
                modifiedAt = now - 7_200_000L,
                colorTag = ColorTag.RESPALDO.name
            )

            createSamplePdfFile(
                name = "Guia_Seguridad_MiGestor.pdf",
                parentId = docsId,
                modifiedAt = now - 14_400_000L
            )

            createSampleImageFile(
                name = "Captura_Diseno_Claro.png",
                parentId = imgsId,
                modifiedAt = now - 1_200_000L
            )
            createSampleImageFile(
                name = "Foto_Escaneo_Seguro.png",
                parentId = imgsId,
                modifiedAt = now - 2_800_000L
            )
            createSampleImageFile(
                name = "Grafico_Espacio_Resumen.png",
                parentId = imgsId,
                modifiedAt = now - 4_100_000L
            )
            createSampleImageFile(
                name = "Tarjeta_Diseno_Oscuro.png",
                parentId = imgsId,
                modifiedAt = now - 5_400_000L
            )

            createSampleWavFile(
                name = "Tono_Confirmacion_Boveda.wav",
                parentId = audioId,
                modifiedAt = now - 43_200_000L
            )

            createSampleZipFile(
                name = "Respaldo_Documentos.zip",
                parentId = downId,
                modifiedAt = now - 2_400_000L
            )

            createSampleTarGzFile(
                name = "Plantillas_Sistema.tar.gz",
                parentId = downId,
                modifiedAt = now - 3_100_000L
            )

            // Private Vault sample file
            createSampleTextFile(
                name = "Codigos_Recuperacion_Privados.txt",
                parentId = null,
                inVault = true,
                category = FileCategory.DOCUMENTS,
                content = """
                    BÓVEDA PRIVADA MIGESTOR
                    -----------------------
                    Clave de recuperación #1: 9F4A-881C-20E7
                    Clave de recuperación #2: 3B7D-5190-A4F2
                    Nota: Este archivo solo es visible tras desbloquear la Bóveda real.
                """.trimIndent(),
                mimeType = "text/plain",
                modifiedAt = now - 1_200_000L,
                isFavorite = true,
                colorTag = ColorTag.IMPORTANTE.name
            )
        }

        ensureDecoySeeded()
    }

    suspend fun ensureDecoySeeded() = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        if (all.any { it.isDecoy }) return@withContext
        val now = System.currentTimeMillis()
        createSampleTextFile(
            name = "Lista_Compra_Supermercado.txt",
            parentId = null,
            inVault = true,
            category = FileCategory.DOCUMENTS,
            content = "- Leche\n- Pan integral\n- Café molido\n- Fruta variada\n- Aceite de oliva",
            mimeType = "text/plain",
            modifiedAt = now - 86_400_000L * 2,
            isDecoy = true
        )
        createSampleTextFile(
            name = "Ideas_Vacaciones_Verano.txt",
            parentId = null,
            inVault = true,
            category = FileCategory.DOCUMENTS,
            content = "Ruta costera de 4 días:\n1. Reservar hotel\n2. Revisar equipaje\n3. Mapa offline",
            mimeType = "text/plain",
            modifiedAt = now - 86_400_000L * 5,
            isDecoy = true
        )
    }

    private suspend fun createSampleTextFile(
        name: String,
        parentId: String?,
        inVault: Boolean,
        category: FileCategory,
        content: String,
        mimeType: String,
        modifiedAt: Long,
        isFavorite: Boolean = false,
        colorTag: String? = null,
        isDecoy: Boolean = false
    ) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = inVault,
            category = category,
            mimeType = mimeType,
            bytes = bytes,
            modifiedAt = modifiedAt,
            isFavorite = isFavorite,
            colorTag = colorTag,
            isDecoy = isDecoy
        )
    }

    private suspend fun createSamplePdfFile(
        name: String,
        parentId: String?,
        modifiedAt: Long
    ) {
        val bytes = runCatching {
            val doc = PdfDocument()
            val pageInfo1 = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page1 = doc.startPage(pageInfo1)
            val c1 = page1.canvas
            c1.drawColor(Color.rgb(15, 23, 42))
            val titlePaint = Paint().apply {
                color = Color.rgb(129, 140, 248)
                textSize = 26f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                textSize = 15f
                isAntiAlias = true
            }
            val accentPaint = Paint().apply {
                color = Color.rgb(99, 102, 241)
                style = Paint.Style.FILL
            }
            c1.drawRoundRect(RectF(40f, 48f, 555f, 130f), 16f, 16f, accentPaint)
            titlePaint.color = Color.WHITE
            c1.drawText("MiGestor • Guía de Seguridad", 64f, 98f, titlePaint)
            c1.drawText("1. Protección multicapa con SHA-256 y AES-256-GCM", 48f, 190f, bodyPaint)
            c1.drawText("2. Bóveda privada, carpetas ocultas y PIN de pánico", 48f, 224f, bodyPaint)
            c1.drawText("3. Papelera segura con borrado por sobrescritura", 48f, 258f, bodyPaint)
            c1.drawText("4. Respaldos cifrados (.mgbak) y transferencia Wi-Fi", 48f, 292f, bodyPaint)
            doc.finishPage(page1)

            val pageInfo2 = PdfDocument.PageInfo.Builder(595, 842, 2).create()
            val page2 = doc.startPage(pageInfo2)
            val c2 = page2.canvas
            c2.drawColor(Color.rgb(15, 23, 42))
            c2.drawText("Página 2 • Gestión de Archivos ZIP y Editor Rápido", 48f, 88f, bodyPaint)
            c2.drawText("Verifica la integridad SHA-256 y GCM desde los detalles de cada archivo.", 48f, 132f, bodyPaint)
            doc.finishPage(page2)

            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }.getOrElse {
            "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Count 1/Kids[3 0 R]>>endobj\n3 0 obj<</Type/Page/MediaBox[0 0 595 842]/Parent 2 0 R>>endobj\nxref\n0 4\n0000000000 65535 f \n0000000009 00000 n \n0000000056 00000 n \n0000000113 00000 n \ntrailer<</Size 4/Root 1 0 R>>\nstartxref\n188\n%%EOF"
                .toByteArray(Charsets.US_ASCII)
        }
        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = false,
            category = FileCategory.DOCUMENTS,
            mimeType = "application/pdf",
            bytes = bytes,
            modifiedAt = modifiedAt
        )
    }

    private suspend fun createSampleImageFile(
        name: String,
        parentId: String?,
        modifiedAt: Long
    ) {
        val bmp = Bitmap.createBitmap(960, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 960f, 640f,
                intArrayOf(Color.rgb(2, 6, 23), Color.rgb(30, 27, 75), Color.rgb(15, 23, 42)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, 960f, 640f, bgPaint)

        val glowPaint = Paint().apply {
            color = Color.argb(90, 99, 102, 241)
            isAntiAlias = true
        }
        canvas.drawCircle(700f, 220f, 180f, glowPaint)

        val cardPaint = Paint().apply {
            color = Color.argb(210, 15, 23, 42)
            isAntiAlias = true
        }
        canvas.drawRoundRect(RectF(80f, 120f, 880f, 520f), 36f, 36f, cardPaint)

        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 48f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(148, 163, 184)
            textSize = 26f
            isAntiAlias = true
        }
        canvas.drawText("MiGestor Visual", 140f, 260f, textPaint)
        canvas.drawText("Imagen de muestra sin compresión • 960 × 640", 140f, 320f, subPaint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = false,
            category = FileCategory.IMAGES,
            mimeType = "image/png",
            bytes = out.toByteArray(),
            modifiedAt = modifiedAt
        )
    }

    private suspend fun createSampleWavFile(
        name: String,
        parentId: String?,
        modifiedAt: Long
    ) {
        val sampleRate = 22050
        val durationSec = 2
        val numSamples = sampleRate * durationSec
        val dataSize = numSamples * 2
        val out = ByteArrayOutputStream()

        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        out.write("RIFF".toByteArray())
        writeIntLE(36 + dataSize)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray())
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(1)
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        out.write("data".toByteArray())
        writeIntLE(dataSize)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val freq = if (t < 0.8) 523.25 else 659.25
            val env = kotlin.math.sin(Math.PI * (t / durationSec))
            val sample = (kotlin.math.sin(2.0 * Math.PI * freq * t) * 12000.0 * env).toInt()
            writeShortLE(sample)
        }

        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = false,
            category = FileCategory.AUDIO,
            mimeType = "audio/wav",
            bytes = out.toByteArray(),
            modifiedAt = modifiedAt
        )
    }

    private suspend fun createSampleZipFile(
        name: String,
        parentId: String?,
        modifiedAt: Long
    ) {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("leeme.txt"))
            zos.write("Archivo comprimido de prueba generado por MiGestor.".toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("notas/registro.json"))
            zos.write("{\"estado\":\"ok\",\"archivo\":\"registro\"}".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = false,
            category = FileCategory.ARCHIVES,
            mimeType = "application/zip",
            bytes = out.toByteArray(),
            modifiedAt = modifiedAt
        )
    }

    private suspend fun createSampleTarGzFile(
        name: String,
        parentId: String?,
        modifiedAt: Long
    ) {
        val out = ByteArrayOutputStream()
        GzipCompressorOutputStream(out).use { gzos ->
            TarArchiveOutputStream(gzos).use { tos ->
                val files = listOf(
                    "README_ES.txt" to "Archivo TAR.GZ de prueba en MiGestor.\nSoporta extracción selectiva o completa.".toByteArray(Charsets.UTF_8),
                    "config/tema.json" to "{\"tema\":\"claro\",\"primario\":\"#1E78F0\"}".toByteArray(Charsets.UTF_8)
                )
                files.forEach { (entryPath, bytes) ->
                    val entry = TarArchiveEntry(entryPath).apply { size = bytes.size.toLong() }
                    @Suppress("UNCHECKED_CAST")
                    (tos as org.apache.commons.compress.archivers.ArchiveOutputStream<org.apache.commons.compress.archivers.ArchiveEntry>)
                        .putArchiveEntry(entry)
                    tos.write(bytes)
                    tos.closeArchiveEntry()
                }
            }
        }
        saveNewBytesFile(
            name = name,
            parentId = parentId,
            inVault = false,
            category = FileCategory.ARCHIVES,
            mimeType = "application/gzip",
            bytes = out.toByteArray(),
            modifiedAt = modifiedAt
        )
    }

    private suspend fun saveNewBytesFile(
        name: String,
        parentId: String?,
        inVault: Boolean,
        category: FileCategory,
        mimeType: String,
        bytes: ByteArray,
        modifiedAt: Long = System.currentTimeMillis(),
        isFavorite: Boolean = false,
        colorTag: String? = null,
        isDecoy: Boolean = false,
        storageSource: StorageSource = StorageSource.INTERNAL,
        isEncryptedPackage: Boolean = false
    ): FileEntryEntity {
        val parent = parentId?.let { fileDao.getById(it) }
        val targetRealDir: File? = if (!inVault && !isDecoy && storageSource == StorageSource.INTERNAL &&
            parent != null && parent.id.startsWith("real_") && parent.diskPath != null
        ) {
            File(parent.diskPath)
        } else {
            null
        }
        val diskFile: File
        val id: String
        if (targetRealDir != null) {
            requireAllFilesAccessForPath(targetRealDir)
            if (!targetRealDir.exists()) targetRealDir.mkdirs()
            diskFile = uniquePublicFile(targetRealDir, sanitizeFilenameKeepSpaces(name))
            id = realEntryId(diskFile)
        } else {
            id = UUID.randomUUID().toString()
            val targetRoot = if (inVault) ensureVaultNoMedia() else storageRoot
            diskFile = File(targetRoot, "${id}_${sanitizeFilename(name)}")
        }
        FileOutputStream(diskFile).use { fos ->
            fos.write(bytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        val actualMod = diskFile.lastModified().takeIf { it > 0L } ?: modifiedAt
        val entry = FileEntryEntity(
            id = id,
            name = if (targetRealDir != null) diskFile.name else name,
            isFolder = false,
            parentId = parentId,
            inVault = inVault,
            sizeBytes = bytes.size.toLong(),
            mimeType = mimeType,
            category = category.name,
            diskPath = diskFile.absolutePath,
            originalPath = if (targetRealDir != null) diskFile.absolutePath else "",
            sha256 = CryptoService.computeSha256(bytes),
            createdAt = actualMod,
            modifiedAt = actualMod,
            isFavorite = isFavorite,
            colorTag = colorTag,
            isDecoy = isDecoy,
            storageSource = storageSource.name,
            isEncryptedPackage = isEncryptedPackage
        )
        fileDao.upsert(entry)
        if (targetRealDir != null) {
            scanPaths(listOf(diskFile.absolutePath))
        }
        return entry
    }

    suspend fun importFromUri(
        uri: Uri,
        parentId: String?,
        inVault: Boolean,
        storageSource: StorageSource = StorageSource.INTERNAL,
        isDecoy: Boolean = false
    ): Result<FileEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(uri) ?: "archivo_${System.currentTimeMillis()}"
            val mimeType = resolver.getType(uri) ?: guessMimeType(displayName)
            val parent = parentId?.let { fileDao.getById(it) }
            val targetRealDir: File? = if (!inVault && !isDecoy && storageSource == StorageSource.INTERNAL &&
                parent != null && parent.id.startsWith("real_") && parent.diskPath != null
            ) {
                File(parent.diskPath)
            } else {
                null
            }
            val diskFile: File
            val id: String
            if (targetRealDir != null) {
                requireAllFilesAccessForPath(targetRealDir)
                if (!targetRealDir.exists()) targetRealDir.mkdirs()
                diskFile = uniquePublicFile(targetRealDir, sanitizeFilenameKeepSpaces(displayName))
                id = realEntryId(diskFile)
            } else {
                id = UUID.randomUUID().toString()
                val targetRoot = if (inVault) ensureVaultNoMedia() else storageRoot
                diskFile = File(targetRoot, "${id}_${sanitizeFilename(displayName)}")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(diskFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            } ?: error("No se pudo abrir el archivo seleccionado")

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            val category = detectCategory(displayName, mimeType, parentId)
            val now = diskFile.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
            val isPkg = displayName.endsWith(".mgenc", true) || displayName.endsWith(".mgbak", true)
            val entry = FileEntryEntity(
                id = id,
                name = if (targetRealDir != null) diskFile.name else displayName,
                isFolder = false,
                parentId = parentId,
                inVault = inVault,
                sizeBytes = totalBytes,
                mimeType = mimeType,
                category = category.name,
                diskPath = diskFile.absolutePath,
                originalPath = if (targetRealDir != null) diskFile.absolutePath else "",
                sha256 = sha256,
                createdAt = now,
                modifiedAt = now,
                isDecoy = isDecoy,
                storageSource = storageSource.name,
                isEncryptedPackage = isPkg
            )
            fileDao.upsert(entry)
            if (targetRealDir != null) {
                scanPaths(listOf(diskFile.absolutePath))
            }
            entry
        }
    }

    suspend fun createFolder(
        name: String,
        parentId: String?,
        inVault: Boolean,
        storageSource: StorageSource = StorageSource.INTERNAL,
        isDecoy: Boolean = false,
        forceManaged: Boolean = false
    ): FileEntryEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifEmpty { "Nueva carpeta" }
        val now = System.currentTimeMillis()
        val parent = parentId?.let { fileDao.getById(it) }
        val isRealTarget = !forceManaged && !inVault && !isDecoy && storageSource == StorageSource.INTERNAL &&
            ((parent != null && parent.id.startsWith("real_") && parent.diskPath != null) ||
                (parent == null && StoragePermissionHelper.hasAllFilesAccess(context)))
        if (isRealTarget) {
            val baseDir = parent?.diskPath?.let { File(it) } ?: StoragePermissionHelper.getPrimaryExternalStorageDir()
            requireAllFilesAccessForPath(baseDir)
            val realDir = File(baseDir, cleanName)
            if (realDir.exists() && !realDir.isDirectory) {
                throw IOException("Ya existe un archivo con el nombre \"$cleanName\" en ${baseDir.absolutePath}")
            }
            if (!realDir.exists() && !realDir.mkdirs()) {
                throw IOException("No se pudo crear la carpeta física: ${realDir.absolutePath}")
            }
            val entry = FileEntryEntity(
                id = realEntryId(realDir),
                name = realDir.name,
                isFolder = true,
                parentId = parentId,
                inVault = false,
                diskPath = realDir.absolutePath,
                originalPath = realDir.absolutePath,
                createdAt = now,
                modifiedAt = realDir.lastModified().takeIf { it > 0L } ?: now,
                isDecoy = false,
                storageSource = storageSource.name
            )
            fileDao.upsert(entry)
            MediaScannerConnection.scanFile(context, arrayOf(realDir.absolutePath), null, null)
            return@withContext entry
        }
        val folder = FileEntryEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            isFolder = true,
            parentId = parentId,
            inVault = inVault,
            createdAt = now,
            modifiedAt = now,
            isDecoy = isDecoy,
            storageSource = storageSource.name
        )
        fileDao.upsert(folder)
        folder
    }

    suspend fun createOrUpdateTextFile(
        existingId: String?,
        name: String,
        content: String,
        parentId: String?,
        inVault: Boolean,
        storageSource: StorageSource = StorageSource.INTERNAL,
        isDecoy: Boolean = false
    ): FileEntryEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifEmpty { "Nota_${System.currentTimeMillis() / 1000}.txt" }
        val bytes = content.toByteArray(Charsets.UTF_8)
        val mime = guessMimeType(cleanName).let { if (it == "application/octet-stream") "text/plain" else it }
        val now = System.currentTimeMillis()
        val existing = existingId?.let { fileDao.getById(it) }
        if (existing != null) {
            val disk = existing.diskPath?.let { File(it) }
                ?: File(storageRoot, "${existing.id}_${sanitizeFilename(cleanName)}")
            FileOutputStream(disk).use { it.write(bytes) }
            val updated = existing.copy(
                name = cleanName,
                mimeType = mime,
                sizeBytes = bytes.size.toLong(),
                diskPath = disk.absolutePath,
                sha256 = CryptoService.computeSha256(bytes),
                modifiedAt = now
            )
            fileDao.update(updated)
            updated
        } else {
            saveNewBytesFile(
                name = cleanName,
                parentId = parentId,
                inVault = inVault,
                category = FileCategory.DOCUMENTS,
                mimeType = mime,
                bytes = bytes,
                modifiedAt = now,
                isDecoy = isDecoy,
                storageSource = storageSource
            )
        }
    }

    suspend fun toggleFavorite(id: String) = withContext(Dispatchers.IO) {
        val entry = fileDao.getById(id) ?: return@withContext
        fileDao.update(entry.copy(isFavorite = !entry.isFavorite))
    }

    suspend fun setColorTag(id: String, tag: ColorTag?) = withContext(Dispatchers.IO) {
        val entry = fileDao.getById(id) ?: return@withContext
        fileDao.update(entry.copy(colorTag = tag?.name))
    }

    suspend fun renameEntry(id: String, newName: String) = withContext(Dispatchers.IO) {
        val entry = fileDao.getById(id) ?: return@withContext
        val clean = newName.trim().ifEmpty { return@withContext }
        val updatedMime = if (entry.isFolder) entry.mimeType else guessMimeType(clean)
        var newDiskPath = entry.diskPath
        if (entry.id.startsWith("real_") && entry.diskPath != null) {
            val currentFile = File(entry.diskPath)
            val targetFile = currentFile.parentFile?.let { File(it, clean) }
            if (currentFile.exists() && targetFile != null && !targetFile.exists() && currentFile.renameTo(targetFile)) {
                newDiskPath = targetFile.absolutePath
            }
        }
        fileDao.update(
            entry.copy(
                name = clean,
                diskPath = newDiskPath,
                mimeType = updatedMime,
                modifiedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun bulkRename(
        ids: List<String>,
        baseName: String,
        prefix: String = "",
        suffix: String = ""
    ): Int = withContext(Dispatchers.IO) {
        var renamed = 0
        val cleanBase = baseName.trim()
        val cleanPrefix = prefix.trim()
        val cleanSuffix = suffix.trim()
        val now = System.currentTimeMillis()
        ids.forEachIndexed { idx, id ->
            val entry = fileDao.getById(id) ?: return@forEachIndexed
            val dotIdx = if (!entry.isFolder) entry.name.lastIndexOf('.') else -1
            val origStem = if (dotIdx > 0) entry.name.substring(0, dotIdx) else entry.name
            val ext = if (dotIdx > 0) entry.name.substring(dotIdx) else ""
            val stem = cleanBase.ifBlank { origStem }
            val indexLabel = String.format(Locale.US, "%02d", idx + 1)
            val newName = "${cleanPrefix}${stem}_${indexLabel}${cleanSuffix}$ext"
            val updatedMime = if (entry.isFolder) entry.mimeType else guessMimeType(newName)
            fileDao.update(
                entry.copy(
                    name = newName,
                    mimeType = updatedMime,
                    modifiedAt = now
                )
            )
            renamed++
        }
        renamed
    }

    suspend fun setEntriesFavorite(ids: List<String>, favorite: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        ids.forEach { id ->
            val entry = fileDao.getById(id) ?: return@forEach
            fileDao.update(entry.copy(isFavorite = favorite, modifiedAt = now))
        }
    }

    suspend fun setEntriesHidden(ids: List<String>, hidden: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        ids.forEach { id ->
            val entry = fileDao.getById(id) ?: return@forEach
            fileDao.update(
                entry.copy(
                    isHidden = hidden,
                    isLocked = if (entry.isFolder && hidden) true else entry.isLocked,
                    modifiedAt = now
                )
            )
        }
    }

    suspend fun createPdfFromImages(
        imageIds: List<String>,
        pdfName: String,
        targetParentId: String?,
        inVault: Boolean,
        storageSource: StorageSource = StorageSource.INTERNAL,
        isDecoy: Boolean = false
    ): Result<FileEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = imageIds.mapNotNull { fileDao.getById(it) }
                .filter { !it.isFolder && it.diskPath != null && File(it.diskPath).exists() }
            if (entries.isEmpty()) error("No se encontraron imágenes válidas para convertir")

            val finalName = pdfName.trim()
                .ifBlank { "Imagenes_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())}" }
                .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }

            val doc = PdfDocument()
            try {
                val pageWidth = 595
                val pageHeight = 842
                val margin = 28
                entries.forEachIndexed { index, entry ->
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val bmp = BitmapFactory.decodeFile(entry.diskPath)
                    if (bmp != null) {
                        val availW = (pageWidth - margin * 2).toFloat()
                        val availH = (pageHeight - margin * 2).toFloat()
                        val scale = minOf(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                        val drawW = (bmp.width * scale).toInt().coerceAtLeast(1)
                        val drawH = (bmp.height * scale).toInt().coerceAtLeast(1)
                        val left = (pageWidth - drawW) / 2
                        val top = (pageHeight - drawH) / 2
                        canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                        bmp.recycle()
                    } else {
                        val paint = Paint().apply {
                            color = Color.DKGRAY
                            textSize = 14f
                            isAntiAlias = true
                        }
                        canvas.drawText(entry.name, 40f, 80f, paint)
                    }
                    doc.finishPage(page)
                }
                val out = ByteArrayOutputStream()
                doc.writeTo(out)
                saveNewBytesFile(
                    name = finalName,
                    parentId = targetParentId,
                    inVault = inVault,
                    category = FileCategory.DOCUMENTS,
                    mimeType = "application/pdf",
                    bytes = out.toByteArray(),
                    isDecoy = isDecoy,
                    storageSource = storageSource
                )
            } finally {
                doc.close()
            }
        }
    }

    suspend fun copyEntries(
        ids: List<String>,
        targetParentId: String?,
        targetInVault: Boolean
    ) = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val byId = all.associateBy { it.id }
        val targetParentEntry = targetParentId?.let { byId[it] }
        val targetRealRootDir: File? = if (!targetInVault &&
            targetParentEntry != null &&
            targetParentEntry.id.startsWith("real_") &&
            targetParentEntry.diskPath != null
        ) {
            File(targetParentEntry.diskPath)
        } else {
            null
        }
        if (targetRealRootDir != null) {
            requireAllFilesAccessForPath(targetRealRootDir)
        }
        val copiedPublicPaths = mutableListOf<String>()

        suspend fun copyRecursive(source: FileEntryEntity, newParentId: String?, destRealDir: File?) {
            if (newParentId == source.id) return
            val now = System.currentTimeMillis()
            val copyName = if (source.parentId == newParentId && source.inVault == targetInVault) {
                "${source.name} (copia)"
            } else {
                source.name
            }

            if (destRealDir != null) {
                if (source.isFolder) {
                    val dstDir = uniquePublicFile(destRealDir, sanitizeFilenameKeepSpaces(copyName))
                    if (!dstDir.exists() && !dstDir.mkdirs()) {
                        throw IOException("No se pudo crear la carpeta ${dstDir.absolutePath}")
                    }
                    val newId = realEntryId(dstDir)
                    copiedPublicPaths.add(dstDir.absolutePath)
                    fileDao.upsert(
                        source.copy(
                            id = newId,
                            name = dstDir.name,
                            parentId = newParentId,
                            inVault = false,
                            inTrash = false,
                            deletedAt = null,
                            diskPath = dstDir.absolutePath,
                            originalPath = dstDir.absolutePath,
                            createdAt = now,
                            modifiedAt = dstDir.lastModified().takeIf { it > 0L } ?: now
                        )
                    )
                    val children = all.filter { it.parentId == source.id && !it.inTrash }
                    children.forEach { child -> copyRecursive(child, newId, dstDir) }
                } else if (source.diskPath != null) {
                    val srcFile = File(source.diskPath)
                    if (srcFile.exists()) {
                        val dstFile = uniquePublicFile(destRealDir, sanitizeFilenameKeepSpaces(copyName))
                        FileInputStream(srcFile).use { input ->
                            FileOutputStream(dstFile).use { output ->
                                input.copyTo(output)
                                output.flush()
                                runCatching { output.fd.sync() }
                            }
                        }
                        val newId = realEntryId(dstFile)
                        copiedPublicPaths.add(dstFile.absolutePath)
                        val mod = dstFile.lastModified().takeIf { it > 0L } ?: now
                        fileDao.upsert(
                            source.copy(
                                id = newId,
                                name = dstFile.name,
                                parentId = newParentId,
                                inVault = false,
                                inTrash = false,
                                deletedAt = null,
                                diskPath = dstFile.absolutePath,
                                originalPath = dstFile.absolutePath,
                                sizeBytes = dstFile.length().coerceAtLeast(0L),
                                createdAt = mod,
                                modifiedAt = mod
                            )
                        )
                    }
                }
                return
            }

            val newId = UUID.randomUUID().toString()
            val newDiskPath = if (!source.isFolder && source.diskPath != null) {
                val srcFile = File(source.diskPath)
                if (srcFile.exists()) {
                    val dstRoot = if (targetInVault) ensureVaultNoMedia() else storageRoot
                    val dstFile = File(dstRoot, "${newId}_${sanitizeFilename(source.name)}")
                    FileInputStream(srcFile).use { input ->
                        FileOutputStream(dstFile).use { output -> input.copyTo(output) }
                    }
                    dstFile.absolutePath
                } else null
            } else null

            fileDao.upsert(
                source.copy(
                    id = newId,
                    name = copyName,
                    parentId = newParentId,
                    inVault = targetInVault,
                    inTrash = false,
                    deletedAt = null,
                    diskPath = newDiskPath,
                    createdAt = now,
                    modifiedAt = now
                )
            )
            if (source.isFolder) {
                val children = all.filter { it.parentId == source.id && !it.inTrash }
                children.forEach { child -> copyRecursive(child, newId, null) }
            }
        }

        ids.forEach { id ->
            byId[id]?.let { copyRecursive(it, targetParentId, targetRealRootDir) }
        }
        if (copiedPublicPaths.isNotEmpty()) {
            scanPaths(copiedPublicPaths)
        }
    }

    suspend fun moveEntries(
        ids: List<String>,
        targetParentId: String?,
        targetInVault: Boolean
    ) = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val byId = all.associateBy { it.id }

        fun isDescendant(candidateParentId: String?, rootId: String): Boolean {
            var cur = candidateParentId
            while (cur != null) {
                if (cur == rootId) return true
                cur = byId[cur]?.parentId
            }
            return false
        }

        suspend fun updateVaultRecursive(
            entryId: String,
            vault: Boolean,
            oldDirPrefix: String?,
            newDirPrefix: String?,
            oldParentId: String,
            newParentId: String
        ) {
            val item = byId[entryId] ?: return
            val updatedParent = if (item.parentId == oldParentId) newParentId else item.parentId
            var updatedDisk = item.diskPath
            var updatedOrigPath = item.originalPath
            var updatedOrigParent = item.originalParentId
            if (vault && !item.inVault) {
                updatedOrigParent = item.parentId
                updatedOrigPath = item.diskPath ?: buildReadablePath(item, byId)
            }
            if (oldDirPrefix != null && newDirPrefix != null && !item.diskPath.isNullOrBlank()) {
                val sepPrefix = oldDirPrefix.trimEnd(File.separatorChar) + File.separator
                if (item.diskPath.startsWith(sepPrefix)) {
                    val rel = item.diskPath.removePrefix(sepPrefix)
                    updatedDisk = File(newDirPrefix, rel).absolutePath
                }
            }
            fileDao.update(
                item.copy(
                    parentId = updatedParent,
                    inVault = vault,
                    diskPath = updatedDisk,
                    originalPath = updatedOrigPath,
                    originalParentId = updatedOrigParent,
                    modifiedAt = System.currentTimeMillis()
                )
            )
            if (item.isFolder) {
                all.filter { it.parentId == item.id }.forEach { child ->
                    updateVaultRecursive(child.id, vault, oldDirPrefix, newDirPrefix, item.id, item.id)
                }
            }
        }

        val targetParentEntry = targetParentId?.let { byId[it] }
        val targetRealDir: File? = if (!targetInVault) {
            when {
                targetParentEntry != null && targetParentEntry.id.startsWith("real_") && targetParentEntry.diskPath != null ->
                    File(targetParentEntry.diskPath)
                targetParentId == null && ids.any { byId[it]?.id?.startsWith("real_") == true } &&
                    StoragePermissionHelper.hasAllFilesAccess(context) ->
                    StoragePermissionHelper.getPrimaryExternalStorageDir()
                else -> null
            }
        } else null

        if (targetRealDir != null) {
            requireAllFilesAccessForPath(targetRealDir)
        }

        ids.forEach { id ->
            val entry = byId[id] ?: return@forEach
            if (entry.isFolder && isDescendant(targetParentId, entry.id)) return@forEach

            var updatedDiskPath = entry.diskPath
            var updatedId = entry.id
            var updatedOriginalPath = entry.originalPath
            var updatedOriginalParentId = entry.originalParentId
            var movedOldDirPrefix: String? = null
            var movedNewDirPrefix: String? = null

            val srcPath = entry.diskPath
            if (targetInVault && !entry.inVault) {
                updatedOriginalParentId = entry.parentId
                updatedOriginalPath = srcPath ?: buildReadablePath(entry, byId)
                if (!srcPath.isNullOrBlank()) {
                    val srcFile = File(srcPath)
                    if (srcFile.exists() && !isInsideVaultRoot(srcFile.absolutePath)) {
                        requireAllFilesAccessForPath(srcFile)
                        val vaultDir = ensureVaultNoMedia()
                        val destFile = File(vaultDir, "${entry.id}_${sanitizeFilename(entry.name)}")
                        val pathsToClean = if (srcFile.isDirectory) {
                            buildList {
                                add(srcFile.absolutePath)
                                srcFile.walkTopDown().take(200).forEach { node ->
                                    if (node.isFile) add(node.absolutePath)
                                }
                            }
                        } else {
                            listOf(srcFile.absolutePath)
                        }
                        movePathPhysicallyVerified(srcFile, destFile, "mover a la bóveda")
                        movedOldDirPrefix = srcFile.absolutePath
                        movedNewDirPrefix = destFile.absolutePath
                        updatedDiskPath = destFile.absolutePath
                        updatedOriginalPath = srcFile.absolutePath
                        pathsToClean.forEach { removeMediaStoreEntry(it) }
                        scanPaths(pathsToClean)
                    }
                }
            } else if (!targetInVault && !srcPath.isNullOrBlank()) {
                val srcFile = File(srcPath)
                if (srcFile.exists()) {
                    val shouldMoveOutOfVault = entry.inVault && isInsideVaultRoot(srcFile.absolutePath)
                    if (shouldMoveOutOfVault) {
                        val destDir = targetRealDir ?: storageRoot
                        requireAllFilesAccessForPath(destDir)
                        val destName = if (destDir.canonicalPath == storageRoot.canonicalPath) {
                            "${entry.id}_${sanitizeFilename(entry.name)}"
                        } else {
                            entry.name
                        }
                        val destFile = ensureUniqueDestination(File(destDir, destName), srcFile)
                        movePathPhysicallyVerified(srcFile, destFile, "sacar de la bóveda")
                        movedOldDirPrefix = srcFile.absolutePath
                        movedNewDirPrefix = destFile.absolutePath
                        updatedDiskPath = destFile.absolutePath
                        updatedOriginalPath = destFile.absolutePath
                        if (destDir.canonicalPath != storageRoot.canonicalPath) {
                            updatedId = realEntryId(destFile)
                        }
                        scanPaths(listOf(destFile.absolutePath))
                    } else if (entry.id.startsWith("real_")) {
                        requireAllFilesAccessForPath(srcFile)
                        if (targetRealDir != null) {
                            val destFile = File(targetRealDir, srcFile.name)
                            if (destFile.canonicalPath != srcFile.canonicalPath) {
                                movePathPhysicallyVerified(srcFile, destFile, "mover")
                                movedOldDirPrefix = srcFile.absolutePath
                                movedNewDirPrefix = destFile.absolutePath
                                updatedDiskPath = destFile.absolutePath
                                updatedOriginalPath = destFile.absolutePath
                                updatedId = realEntryId(destFile)
                                removeMediaStoreEntry(srcFile.absolutePath)
                                scanPaths(listOf(srcFile.absolutePath, destFile.absolutePath))
                            }
                        }
                    }
                }
            }

            if (updatedId != entry.id) {
                fileDao.deleteByIds(listOf(entry.id))
                fileDao.upsert(
                    entry.copy(
                        id = updatedId,
                        parentId = targetParentId,
                        inVault = targetInVault,
                        diskPath = updatedDiskPath,
                        originalPath = updatedOriginalPath,
                        originalParentId = updatedOriginalParentId,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
            } else {
                fileDao.update(
                    entry.copy(
                        parentId = targetParentId,
                        inVault = targetInVault,
                        diskPath = updatedDiskPath,
                        originalPath = updatedOriginalPath,
                        originalParentId = updatedOriginalParentId,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
            }
            if (entry.isFolder && (entry.inVault != targetInVault || movedOldDirPrefix != null)) {
                all.filter { it.parentId == entry.id }.forEach { child ->
                    updateVaultRecursive(
                        entryId = child.id,
                        vault = targetInVault,
                        oldDirPrefix = movedOldDirPrefix,
                        newDirPrefix = movedNewDirPrefix,
                        oldParentId = entry.id,
                        newParentId = updatedId
                    )
                }
            }
        }
    }

    suspend fun restoreFromVault(ids: List<String>): Int = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val byId = all.associateBy { it.id }
        var restoredCount = 0

        suspend fun restoreChildrenRecursive(
            parentId: String,
            newParentId: String,
            oldDirPrefix: String?,
            newDirPrefix: String?
        ) {
            all.filter { it.parentId == parentId && !it.inTrash }.forEach { child ->
                var childDisk = child.diskPath
                if (oldDirPrefix != null && newDirPrefix != null && !child.diskPath.isNullOrBlank()) {
                    val sepPrefix = oldDirPrefix.trimEnd(File.separatorChar) + File.separator
                    if (child.diskPath.startsWith(sepPrefix)) {
                        val rel = child.diskPath.removePrefix(sepPrefix)
                        childDisk = File(newDirPrefix, rel).absolutePath
                    }
                }
                fileDao.update(
                    child.copy(
                        parentId = newParentId,
                        inVault = false,
                        diskPath = childDisk,
                        originalPath = childDisk ?: child.originalPath,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
                if (child.isFolder) {
                    restoreChildrenRecursive(child.id, child.id, oldDirPrefix, newDirPrefix)
                }
            }
        }

        ids.forEach { id ->
            val entry = byId[id] ?: return@forEach
            if (!entry.inVault) return@forEach

            val currentPath = entry.diskPath
            var restoredDiskPath = currentPath
            var oldDirPrefix: String? = null
            var newDirPrefix: String? = null
            var updatedId = entry.id

            if (!currentPath.isNullOrBlank()) {
                val srcFile = File(currentPath)
                if (srcFile.exists()) {
                    val targetCandidate: File = resolveVaultRestoreTarget(entry)
                    val targetFile = ensureUniqueDestination(targetCandidate, srcFile)
                    requireAllFilesAccessForPath(targetFile)
                    movePathPhysicallyVerified(srcFile, targetFile, "restaurar de la bóveda")
                    oldDirPrefix = srcFile.absolutePath
                    newDirPrefix = targetFile.absolutePath
                    restoredDiskPath = targetFile.absolutePath
                    if (entry.id.startsWith("real_")) {
                        val computed = realEntryId(targetFile)
                        if (computed != entry.id) {
                            updatedId = computed
                        }
                    }
                    val pathsToScan = if (targetFile.isDirectory) {
                        buildList {
                            add(targetFile.absolutePath)
                            targetFile.walkTopDown().take(200).forEach { node ->
                                if (node.isFile) add(node.absolutePath)
                            }
                        }
                    } else {
                        listOf(targetFile.absolutePath)
                    }
                    scanPaths(pathsToScan)
                }
            }

            val origParent = entry.originalParentId
            val parentOk = origParent != null &&
                byId[origParent]?.let { !it.inTrash && !it.inVault } == true
            val finalParentId = if (parentOk) origParent else null

            if (updatedId != entry.id) {
                fileDao.deleteByIds(listOf(entry.id))
                fileDao.upsert(
                    entry.copy(
                        id = updatedId,
                        parentId = finalParentId,
                        inVault = false,
                        diskPath = restoredDiskPath,
                        originalPath = restoredDiskPath ?: entry.originalPath,
                        originalParentId = null,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
            } else {
                fileDao.update(
                    entry.copy(
                        parentId = finalParentId,
                        inVault = false,
                        diskPath = restoredDiskPath,
                        originalPath = restoredDiskPath ?: entry.originalPath,
                        originalParentId = null,
                        modifiedAt = System.currentTimeMillis()
                    )
                )
            }
            if (entry.isFolder) {
                restoreChildrenRecursive(entry.id, updatedId, oldDirPrefix, newDirPrefix)
            }
            restoredCount++
        }
        restoredCount
    }

    private fun resolveVaultRestoreTarget(entry: FileEntryEntity): File {
        val rawOriginal = entry.originalPath
        val trashDir = File(context.filesDir, "migestor_trash")
        if (rawOriginal.isNotBlank() &&
            !rawOriginal.contains("/Inicio") &&
            !rawOriginal.contains("/Bóveda") &&
            !isInsideVaultRoot(rawOriginal)
        ) {
            val candidate = runCatching { File(rawOriginal) }.getOrNull()
            if (candidate != null && candidate.isAbsolute) {
                val inTrash = runCatching {
                    val trashCanon = trashDir.canonicalPath
                    val candCanon = candidate.canonicalPath
                    candCanon == trashCanon || candCanon.startsWith(trashCanon + File.separator)
                }.getOrDefault(false)
                if (!inTrash) {
                    return candidate
                }
            }
        }
        return if (entry.id.startsWith("real_") && StoragePermissionHelper.hasAllFilesAccess(context)) {
            File(File(StoragePermissionHelper.getPrimaryExternalStorageDir(), "Download/MiGestor"), entry.name)
        } else {
            File(storageRoot, "${entry.id}_${sanitizeFilename(entry.name)}")
        }
    }

    private fun ensureUniqueDestination(candidate: File, source: File): File {
        if (!candidate.exists()) return candidate
        val same = runCatching { candidate.canonicalPath == source.canonicalPath }.getOrDefault(false)
        if (same) return candidate
        val parent = candidate.parentFile ?: return candidate
        val dot = candidate.name.lastIndexOf('.')
        val base = if (dot > 0 && !source.isDirectory) candidate.name.substring(0, dot) else candidate.name
        val ext = if (dot > 0 && !source.isDirectory) candidate.name.substring(dot) else ""
        var idx = 1
        while (idx < 1000) {
            val alt = File(parent, "${base} ($idx)$ext")
            if (!alt.exists()) return alt
            idx++
        }
        return File(parent, "${base}_${System.currentTimeMillis()}$ext")
    }

    private fun removeMediaStoreEntry(path: String) {
        runCatching {
            val uri = MediaStore.Files.getContentUri("external")
            context.contentResolver.delete(
                uri,
                "${MediaStore.MediaColumns.DATA} = ?",
                arrayOf(path)
            )
        }
    }

    private fun requireAllFilesAccessForPath(file: File) {
        if (!StoragePermissionHelper.isInsideAppPrivateStorage(context, file) &&
            !StoragePermissionHelper.hasAllFilesAccess(context)
        ) {
            throw AllFilesAccessRequiredException(
                "Se requiere Acceso a todos los archivos para modificar: ${file.absolutePath}"
            )
        }
    }

    private fun computeDiskSizeRecursive(file: File): Pair<Long, Int> {
        if (!file.exists()) return 0L to 0
        if (!file.isDirectory) return file.length().coerceAtLeast(0L) to 1
        var totalBytes = 0L
        var totalFiles = 0
        file.walkTopDown().forEach { node ->
            if (node.isFile) {
                totalBytes += node.length().coerceAtLeast(0L)
                totalFiles++
            }
        }
        return totalBytes to totalFiles
    }

    private fun tryDeleteViaMediaStore(file: File): Boolean {
        return try {
            val uri = MediaStore.Files.getContentUri("external")
            val rows = context.contentResolver.delete(
                uri,
                "${MediaStore.MediaColumns.DATA} = ?",
                arrayOf(file.absolutePath)
            )
            rows > 0 && !file.exists()
        } catch (_: Exception) {
            false
        }
    }

    fun scanPublicPaths(paths: List<String>) {
        scanPaths(paths)
    }

    private fun scanPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }

    private fun deletePathVerified(file: File, actionLabel: String) {
        if (!file.exists()) return
        requireAllFilesAccessForPath(file)
        val deleted = if (file.isDirectory) {
            file.deleteRecursively()
        } else {
            secureWipeAndDelete(file)
        }
        if (!deleted || file.exists()) {
            // Second attempt with direct delete
            val retryDeleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
            if ((!retryDeleted || file.exists()) && file.isFile) {
                tryDeleteViaMediaStore(file)
            }
        }
        if (file.exists()) {
            throw IOException(
                "No se pudo $actionLabel físicamente ${file.absolutePath} (permiso denegado o archivo en uso)"
            )
        }
        scanPaths(listOf(file.absolutePath))
    }

    private fun movePathPhysicallyVerified(src: File, dst: File, actionLabel: String) {
        if (!src.exists()) {
            throw IOException("El archivo de origen no existe: ${src.absolutePath}")
        }
        requireAllFilesAccessForPath(src)
        requireAllFilesAccessForPath(dst)

        if (src.canonicalPath == dst.canonicalPath) return
        dst.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw IOException("No se pudo crear la carpeta destino: ${parent.absolutePath}")
            }
        }

        if (src.renameTo(dst) && !src.exists() && dst.exists()) {
            return
        }

        // Fallback: copy -> verify exact size/count -> delete source and verify !src.exists()
        val (srcBytes, srcFileCount) = computeDiskSizeRecursive(src)
        var copySucceeded = false
        try {
            if (src.isDirectory) {
                if (dst.exists() && !dst.deleteRecursively()) {
                    throw IOException("No se pudo reemplazar la carpeta destino: ${dst.absolutePath}")
                }
                val copiedOk = src.copyRecursively(dst, overwrite = true)
                val (dstBytes, dstFileCount) = computeDiskSizeRecursive(dst)
                if (!copiedOk || dstBytes != srcBytes || dstFileCount != srcFileCount) {
                    throw IOException(
                        "Verificación fallida al copiar carpeta ${src.name} (origen: $srcBytes B / $srcFileCount arch, destino: $dstBytes B / $dstFileCount arch)"
                    )
                }
                copySucceeded = true
            } else {
                FileInputStream(src).use { input ->
                    FileOutputStream(dst).use { output ->
                        input.copyTo(output, 8192)
                        output.flush()
                    }
                }
                if (!dst.exists() || dst.length() != srcBytes) {
                    throw IOException(
                        "Verificación fallida al copiar ${src.name} (origen: $srcBytes B, destino: ${dst.length()} B)"
                    )
                }
                copySucceeded = true
            }
        } catch (t: Throwable) {
            if (!copySucceeded) {
                runCatching { if (dst.isDirectory) dst.deleteRecursively() else dst.delete() }
            }
            throw IOException("Error al $actionLabel ${src.absolutePath}: ${t.localizedMessage ?: t.message}", t)
        }

        // Now remove original physically and verify removal
        val deletedSrc = if (src.isDirectory) src.deleteRecursively() else src.delete()
        if (!deletedSrc || src.exists()) {
            if (src.isFile) tryDeleteViaMediaStore(src)
        }
        if (src.exists()) {
            // Roll back destination copy so we don't duplicate when move fails
            runCatching { if (dst.isDirectory) dst.deleteRecursively() else dst.delete() }
            throw IOException(
                "No se pudo eliminar el origen ${src.absolutePath} tras copiarlo a destino (permiso denegado o archivo en uso)"
            )
        }
    }

    suspend fun moveToTrash(ids: List<String>) = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val byId = all.associateBy { it.id }
        val now = System.currentTimeMillis()
        val trashDir = File(context.filesDir, "migestor_trash").apply { mkdirs() }

        ids.forEach { id ->
            val entry = byId[id] ?: return@forEach
            val diskPath = entry.diskPath
            var newDiskPath = diskPath
            if (!diskPath.isNullOrBlank()) {
                val srcFile = File(diskPath)
                if (srcFile.exists()) {
                    requireAllFilesAccessForPath(srcFile)
                    val trashFile = File(trashDir, "${entry.id}_${sanitizeFilename(entry.name)}")
                    movePathPhysicallyVerified(srcFile, trashFile, "mover a la papelera")
                    newDiskPath = trashFile.absolutePath
                    scanPaths(listOf(srcFile.absolutePath))
                }
            }
            val pathLabel = buildReadablePath(entry, byId)
            val totalSize = if (entry.isFolder) computeFolderSizeRecursive(entry.id, all) else entry.sizeBytes
            fileDao.update(
                entry.copy(
                    inTrash = true,
                    diskPath = newDiskPath,
                    originalParentId = entry.parentId,
                    originalPath = diskPath ?: pathLabel,
                    originalInVault = entry.inVault,
                    deletedAt = now,
                    sizeBytes = totalSize
                )
            )
        }
    }

    suspend fun restoreFromTrash(ids: List<String>) = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val byId = all.associateBy { it.id }
        ids.forEach { id ->
            val entry = byId[id] ?: return@forEach
            val trashPath = entry.diskPath
            var restoredDiskPath = trashPath
            if (!trashPath.isNullOrBlank()) {
                val trashFile = File(trashPath)
                if (trashFile.exists()) {
                    val targetPath = try {
                        File(entry.originalPath).let { f ->
                            if (!f.isAbsolute || f.absolutePath.contains("/Inicio") || f.absolutePath.contains("/Bóveda")) {
                                File(storageRoot, "${entry.id}_${sanitizeFilename(entry.name)}")
                            } else f
                        }
                    } catch (_: Exception) {
                        File(storageRoot, "${entry.id}_${sanitizeFilename(entry.name)}")
                    }
                    requireAllFilesAccessForPath(targetPath)
                    movePathPhysicallyVerified(trashFile, targetPath, "restaurar de la papelera")
                    restoredDiskPath = targetPath.absolutePath
                    scanPaths(listOf(targetPath.absolutePath))
                }
            }
            val originalParent = entry.originalParentId
            val parentExistsAndActive = originalParent != null &&
                byId[originalParent] != null &&
                byId[originalParent]?.inTrash == false
            fileDao.update(
                entry.copy(
                    inTrash = false,
                    diskPath = restoredDiskPath,
                    parentId = if (parentExistsAndActive) originalParent else null,
                    inVault = entry.originalInVault,
                    deletedAt = null,
                    modifiedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun secureWipeAndDelete(file: File): Boolean {
        if (!file.exists()) return true
        if (file.isDirectory) return file.deleteRecursively()
        return try {
            val length = file.length()
            if (length > 0L && file.canWrite()) {
                RandomAccessFile(file, "rws").use { raf ->
                    val buffer = ByteArray(minOf(length, 65536L).toInt())
                    raf.seek(0L)
                    var remaining = length
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, buffer.size.toLong()).toInt()
                        raf.write(buffer, 0, chunk)
                        remaining -= chunk
                    }
                    SecureRandom().nextBytes(buffer)
                    raf.seek(0L)
                    remaining = length
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, buffer.size.toLong()).toInt()
                        raf.write(buffer, 0, chunk)
                        remaining -= chunk
                    }
                    raf.fd.sync()
                }
            }
            file.delete() && !file.exists()
        } catch (_: Exception) {
            file.delete() && !file.exists()
        }
    }

    suspend fun permanentlyDelete(ids: List<String>) = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val toDeleteIds = mutableSetOf<String>()

        fun collectRecursive(id: String) {
            toDeleteIds.add(id)
            all.filter { it.parentId == id }.forEach { child ->
                collectRecursive(child.id)
            }
        }
        ids.forEach { collectRecursive(it) }

        val entriesToDelete = all.filter { it.id in toDeleteIds }
            // Delete children before parent directories so folders clean up reliably
            .sortedBy { if (it.isFolder) 1 else 0 }

        entriesToDelete.forEach { entry ->
            entry.diskPath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    deletePathVerified(file, "eliminar")
                }
            }
        }
        if (toDeleteIds.isNotEmpty()) {
            fileDao.deleteByIds(toDeleteIds.toList())
        }
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        val trash = fileDao.getTrashNow()
        permanentlyDelete(trash.map { it.id })
    }

    suspend fun purgeExpiredTrash(days: Int): Int = withContext(Dispatchers.IO) {
        if (days <= 0) return@withContext 0
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        val expired = fileDao.getTrashNow().filter { (it.deletedAt ?: Long.MAX_VALUE) <= cutoff }
        if (expired.isNotEmpty()) {
            permanentlyDelete(expired.map { it.id })
        }
        expired.size
    }

    suspend fun setFolderSecurity(
        folderId: String,
        locked: Boolean,
        hidden: Boolean? = null,
        useCustomLock: Boolean? = null
    ) = withContext(Dispatchers.IO) {
        val entry = fileDao.getById(folderId) ?: return@withContext
        if (!entry.isFolder) return@withContext
        fileDao.update(
            entry.copy(
                isLocked = locked,
                isHidden = hidden ?: entry.isHidden,
                useCustomLock = if (locked) (useCustomLock ?: entry.useCustomLock) else false,
                modifiedAt = System.currentTimeMillis()
            )
        )
    }

    // --- AES-256-GCM .mgenc & Integrity Verification ---

    suspend fun encryptFileToMgenc(entryId: String, password: String): Result<FileEntryEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entry = fileDao.getById(entryId) ?: error("Archivo no encontrado")
                if (entry.isFolder || entry.diskPath == null) error("Solo se pueden cifrar archivos")
                val rawBytes = File(entry.diskPath).readBytes()
                val wrapper = JSONObject().apply {
                    put("name", entry.name)
                    put("mime", entry.mimeType)
                    put("category", entry.category)
                    put("origSha256", CryptoService.computeSha256(rawBytes))
                    put("data", Base64.encodeToString(rawBytes, Base64.NO_WRAP))
                }.toString().toByteArray(Charsets.UTF_8)

                val encrypted = CryptoService.encryptPackage(CryptoService.MAGIC_MGENC, wrapper, password)
                val outName = if (entry.name.endsWith(".mgenc", true)) entry.name else "${entry.name}.mgenc"
                saveNewBytesFile(
                    name = outName,
                    parentId = entry.parentId,
                    inVault = entry.inVault,
                    category = FileCategory.OTHER,
                    mimeType = "application/octet-stream",
                    bytes = encrypted,
                    isFavorite = entry.isFavorite,
                    colorTag = entry.colorTag,
                    isDecoy = entry.isDecoy,
                    storageSource = StorageSource.entries.find { it.name == entry.storageSource }
                        ?: StorageSource.INTERNAL,
                    isEncryptedPackage = true
                )
            }
        }

    suspend fun decryptMgencFile(entryId: String, password: String): Result<FileEntryEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entry = fileDao.getById(entryId) ?: error("Paquete no encontrado")
                val pkgBytes = File(entry.diskPath ?: error("Sin archivo en disco")).readBytes()
                val decrypted = CryptoService.decryptPackage(CryptoService.MAGIC_MGENC, pkgBytes, password)
                val json = JSONObject(String(decrypted, Charsets.UTF_8))
                val origName = json.getString("name")
                val origMime = json.optString("mime", guessMimeType(origName))
                val origCatName = json.optString("category", FileCategory.DOCUMENTS.name)
                val origCat = FileCategory.entries.find { it.name == origCatName } ?: FileCategory.DOCUMENTS
                val dataBytes = Base64.decode(json.getString("data"), Base64.DEFAULT)

                saveNewBytesFile(
                    name = origName,
                    parentId = entry.parentId,
                    inVault = entry.inVault,
                    category = origCat,
                    mimeType = origMime,
                    bytes = dataBytes,
                    isFavorite = entry.isFavorite,
                    colorTag = entry.colorTag,
                    isDecoy = entry.isDecoy
                )
            }
        }

    suspend fun verifyFileIntegrity(
        entry: FileEntryEntity,
        passwordIfEncrypted: String? = null
    ): IntegrityCheckResult = withContext(Dispatchers.IO) {
        if (entry.isFolder || entry.diskPath == null) {
            return@withContext IntegrityCheckResult(
                isValid = true,
                computedSha256 = "",
                expectedSha256 = "",
                gcmVerified = null,
                summary = "Las carpetas estructurales no tienen flujo binario."
            )
        }
        val file = File(entry.diskPath)
        if (!file.exists()) {
            return@withContext IntegrityCheckResult(
                isValid = false,
                computedSha256 = "",
                expectedSha256 = entry.sha256,
                gcmVerified = false,
                summary = "El archivo físico no existe en el almacenamiento."
            )
        }
        val computed = CryptoService.computeSha256(file)
        val shaOk = entry.sha256.isBlank() || computed.equals(entry.sha256, ignoreCase = true)

        val isPkg = entry.isEncryptedPackage ||
            entry.name.endsWith(".mgenc", true) ||
            entry.name.endsWith(".mgbak", true)

        if (!isPkg) {
            return@withContext IntegrityCheckResult(
                isValid = shaOk,
                computedSha256 = computed,
                expectedSha256 = entry.sha256,
                gcmVerified = null,
                summary = if (shaOk) {
                    "Integridad SHA-256 verificada sin alteraciones."
                } else {
                    "El hash SHA-256 actual no coincide con el original."
                }
            )
        }

        val bytes = file.readBytes()
        val magic = CryptoService.isEncryptedMagic(bytes)
        if (magic == null) {
            return@withContext IntegrityCheckResult(
                isValid = false,
                computedSha256 = computed,
                expectedSha256 = entry.sha256,
                gcmVerified = false,
                summary = "Cabecera cifrada .mgenc/.mgbak inválida o archivo dañado."
            )
        }

        if (passwordIfEncrypted.isNullOrBlank()) {
            return@withContext IntegrityCheckResult(
                isValid = shaOk,
                computedSha256 = computed,
                expectedSha256 = entry.sha256,
                gcmVerified = null,
                summary = "SHA-256 y estructura $magic válidos. Introduce la contraseña para validar el tag AES-256-GCM."
            )
        }

        val gcmValid = runCatching {
            CryptoService.decryptPackage(magic, bytes, passwordIfEncrypted)
            true
        }.getOrDefault(false)

        IntegrityCheckResult(
            isValid = shaOk && gcmValid,
            computedSha256 = computed,
            expectedSha256 = entry.sha256,
            gcmVerified = gcmValid,
            summary = when {
                shaOk && gcmValid -> "Integridad SHA-256 y etiqueta AES-256-GCM verificadas correctamente."
                !gcmValid -> "Fallo al verificar la etiqueta AES-256-GCM: contraseña incorrecta o datos alterados."
                else -> "Tag GCM válido, pero el SHA-256 difiere del registro."
            }
        )
    }

    // --- Duplicate & Cleanup Scanner ---

    suspend fun scanCleanupCandidates(largeThresholdBytes: Long): CleanupScanResult =
        withContext(Dispatchers.IO) {
            val all = fileDao.getAllNow()
            val byId = all.associateBy { it.id }

            fun isCleanableVisible(item: FileEntryEntity): Boolean {
                if (item.inTrash || item.inVault || item.isDecoy || item.isEncryptedPackage) return false
                if (item.isFolder && (item.isHidden || item.isLocked)) return false
                var cur = item.parentId
                var guard = 0
                while (cur != null && guard < 32) {
                    val p = byId[cur] ?: break
                    if (p.inTrash || p.inVault || p.isHidden || p.isLocked || p.isDecoy) return false
                    cur = p.parentId
                    guard++
                }
                return true
            }

            val visibleFiles = all.filter { !it.isFolder && isCleanableVisible(it) && it.diskPath != null }

            // Step 1: Group by exact size, Step 2: compute real SHA-256 for candidates
            val dupGroups = mutableListOf<DuplicateGroup>()
            visibleFiles.filter { it.sizeBytes > 0L }
                .groupBy { it.sizeBytes }
                .filterValues { it.size >= 2 }
                .forEach { (size, sameSizeFiles) ->
                    sameSizeFiles.mapNotNull { entry ->
                        val f = File(entry.diskPath!!)
                        if (f.exists()) CryptoService.computeSha256(f) to entry else null
                    }.groupBy({ it.first }, { it.second })
                        .filterValues { it.size >= 2 }
                        .forEach { (hash, items) ->
                            dupGroups.add(
                                DuplicateGroup(
                                    sha256 = hash,
                                    sizeBytes = size,
                                    items = items.sortedBy { it.createdAt }
                                )
                            )
                        }
                }

            val reclaimable = dupGroups.sumOf { g -> g.sizeBytes * (g.items.size - 1) }

            val largeFiles = visibleFiles
                .filter { it.sizeBytes >= largeThresholdBytes }
                .sortedByDescending { it.sizeBytes }

            val emptyFolders = all.filter { folder ->
                folder.isFolder && isCleanableVisible(folder) &&
                    all.none { child -> child.parentId == folder.id && !child.inTrash }
            }

            val oldCutoff = System.currentTimeMillis() - 30L * 86_400_000L
            val oldApks = visibleFiles.filter {
                (it.name.endsWith(".apk", true) || it.category == FileCategory.APKS.name) &&
                    it.modifiedAt <= oldCutoff
            }.ifEmpty {
                visibleFiles.filter { it.name.endsWith(".apk", true) || it.category == FileCategory.APKS.name }
            }

            CleanupScanResult(
                duplicateGroups = dupGroups,
                totalReclaimableDuplicateBytes = reclaimable,
                largeFiles = largeFiles,
                emptyFolders = emptyFolders,
                oldApks = oldApks
            )
        }

    // --- Encrypted Backup (.mgbak) Export / Restore ---

    suspend fun exportEncryptedBackup(
        password: String,
        settings: SecuritySettings,
        externalUri: Uri? = null
    ): Result<FileEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val all = fileDao.getAllNow()
            val itemsToPack = all.filter {
                !it.inTrash && !it.isDecoy && (it.inVault || it.isLocked || it.isHidden || it.isFavorite || it.colorTag != null)
            }

            val jsonArray = JSONArray()
            itemsToPack.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("isFolder", item.isFolder)
                    put("parentId", item.parentId ?: JSONObject.NULL)
                    put("inVault", item.inVault)
                    put("mimeType", item.mimeType)
                    put("category", item.category)
                    put("sha256", item.sha256)
                    put("createdAt", item.createdAt)
                    put("modifiedAt", item.modifiedAt)
                    put("isLocked", item.isLocked)
                    put("isHidden", item.isHidden)
                    put("isFavorite", item.isFavorite)
                    put("colorTag", item.colorTag ?: JSONObject.NULL)
                    put("isEncryptedPackage", item.isEncryptedPackage)
                    if (!item.isFolder && item.diskPath != null) {
                        val f = File(item.diskPath)
                        if (f.exists()) {
                            put("dataBase64", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
                        }
                    }
                }
                jsonArray.put(obj)
            }

            val rootJson = JSONObject().apply {
                put("format", "migestor-backup-v1")
                put("exportedAt", System.currentTimeMillis())
                put("securityConfig", JSONObject().apply {
                    put("authMethod", settings.authMethod.name)
                    put("autoLockOnMinimize", settings.autoLockOnMinimize)
                    put("protectTrash", settings.protectTrash)
                    put("trashAutoPurgeDays", settings.trashAutoPurge.days)
                    put("blockScreenshots", settings.blockScreenshots)
                })
                put("entries", jsonArray)
            }

            val encryptedBytes = CryptoService.encryptPackage(
                magic = CryptoService.MAGIC_MGBAK,
                plaintext = rootJson.toString().toByteArray(Charsets.UTF_8),
                password = password
            )

            if (externalUri != null) {
                context.contentResolver.openOutputStream(externalUri)?.use { out ->
                    out.write(encryptedBytes)
                }
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val downloadsFolder = all.firstOrNull { it.isFolder && it.name == "Descargas" && !it.inTrash }
            saveNewBytesFile(
                name = "Respaldo_MiGestor_$stamp.mgbak",
                parentId = downloadsFolder?.id,
                inVault = false,
                category = FileCategory.OTHER,
                mimeType = "application/octet-stream",
                bytes = encryptedBytes,
                isEncryptedPackage = true
            )
        }
    }

    suspend fun restoreEncryptedBackupFromUri(uri: Uri, password: String): Result<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No se pudo leer el archivo de respaldo")
                restoreEncryptedBackupBytes(bytes, password)
            }
        }

    suspend fun restoreEncryptedBackupFromEntry(entry: FileEntryEntity, password: String): Result<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val path = entry.diskPath ?: error("Respaldo sin contenido")
                restoreEncryptedBackupBytes(File(path).readBytes(), password)
            }
        }

    private suspend fun restoreEncryptedBackupBytes(bytes: ByteArray, password: String): BackupRestoreSummary {
        val plaintext = CryptoService.decryptPackage(CryptoService.MAGIC_MGBAK, bytes, password)
        val root = JSONObject(String(plaintext, Charsets.UTF_8))
        val entriesJson = root.getJSONArray("entries")

        var restoredCount = 0
        for (i in 0 until entriesJson.length()) {
            val obj = entriesJson.getJSONObject(i)
            val id = obj.getString("id")
            val name = obj.getString("name")
            val isFolder = obj.getBoolean("isFolder")
            val parentId = if (obj.isNull("parentId")) null else obj.getString("parentId")
            val inVault = obj.optBoolean("inVault", false)
            val mimeType = obj.optString("mimeType", "application/octet-stream")
            val category = obj.optString("category", FileCategory.OTHER.name)
            val isLocked = obj.optBoolean("isLocked", false)
            val isHidden = obj.optBoolean("isHidden", false)
            val isFavorite = obj.optBoolean("isFavorite", false)
            val colorTag = if (obj.isNull("colorTag")) null else obj.getString("colorTag")
            val isPkg = obj.optBoolean("isEncryptedPackage", false)

            var diskPath: String? = null
            var sizeBytes = 0L
            var sha256 = obj.optString("sha256", "")
            if (!isFolder && obj.has("dataBase64")) {
                val dataBytes = Base64.decode(obj.getString("dataBase64"), Base64.DEFAULT)
                val dst = File(storageRoot, "${id}_${sanitizeFilename(name)}")
                FileOutputStream(dst).use { it.write(dataBytes) }
                diskPath = dst.absolutePath
                sizeBytes = dataBytes.size.toLong()
                sha256 = CryptoService.computeSha256(dataBytes)
            }

            fileDao.upsert(
                FileEntryEntity(
                    id = id,
                    name = name,
                    isFolder = isFolder,
                    parentId = parentId,
                    inVault = inVault,
                    inTrash = false,
                    sizeBytes = sizeBytes,
                    mimeType = mimeType,
                    category = category,
                    diskPath = diskPath,
                    sha256 = sha256,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    modifiedAt = obj.optLong("modifiedAt", System.currentTimeMillis()),
                    isLocked = isLocked,
                    isHidden = isHidden,
                    isFavorite = isFavorite,
                    colorTag = colorTag,
                    isEncryptedPackage = isPkg
                )
            )
            restoredCount++
        }

        val sec = root.optJSONObject("securityConfig")
        return BackupRestoreSummary(
            restoredItemsCount = restoredCount,
            recommendedTrashDays = sec?.optInt("trashAutoPurgeDays"),
            recommendedAutoLock = sec?.optBoolean("autoLockOnMinimize")
        )
    }

    // --- External Storage (microSD / USB OTG) Detection ---

    fun detectExternalStorages(
        simulatedSd: Boolean = false,
        simulatedUsb: Boolean = false
    ): List<ExternalStorageStatus> {
        val internalStat = StatFs(context.filesDir.absolutePath)
        val internal = ExternalStorageStatus(
            source = StorageSource.INTERNAL,
            isConnected = true,
            label = "Almacenamiento interno",
            freeBytes = internalStat.availableBytes,
            totalBytes = internalStat.totalBytes
        )

        val extDirs = context.getExternalFilesDirs(null).filterNotNull()
        val removableSdDir = extDirs.drop(1).firstOrNull { dir ->
            runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(false)
        }
        val sdStatus = when {
            removableSdDir != null -> {
                val stat = StatFs(removableSdDir.absolutePath)
                ExternalStorageStatus(
                    source = StorageSource.SD_CARD,
                    isConnected = true,
                    label = "Tarjeta microSD",
                    freeBytes = stat.availableBytes,
                    totalBytes = stat.totalBytes
                )
            }
            simulatedSd -> ExternalStorageStatus(
                source = StorageSource.SD_CARD,
                isConnected = true,
                isSimulated = true,
                label = "Tarjeta SD (simulada)",
                freeBytes = 32L * 1024 * 1024 * 1024,
                totalBytes = 64L * 1024 * 1024 * 1024
            )
            else -> ExternalStorageStatus(
                source = StorageSource.SD_CARD,
                isConnected = false,
                label = "Tarjeta SD (No conectado)"
            )
        }

        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val hasRealUsbStorage = runCatching {
            usbManager?.deviceList?.values?.any { device ->
                (0 until device.interfaceCount).any { idx ->
                    device.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                }
            } ?: false
        }.getOrDefault(false)

        val usbStatus = when {
            hasRealUsbStorage -> ExternalStorageStatus(
                source = StorageSource.USB_OTG,
                isConnected = true,
                label = "Unidad USB OTG"
            )
            simulatedUsb -> ExternalStorageStatus(
                source = StorageSource.USB_OTG,
                isConnected = true,
                isSimulated = true,
                label = "USB OTG (simulado)",
                freeBytes = 16L * 1024 * 1024 * 1024,
                totalBytes = 32L * 1024 * 1024 * 1024
            )
            else -> ExternalStorageStatus(
                source = StorageSource.USB_OTG,
                isConnected = false,
                label = "USB OTG (No conectado)"
            )
        }

        return listOf(internal, sdStatus, usbStatus)
    }

    // --- Universal Archives & ZIP ---

    suspend fun inspectArchiveEntry(
        entry: FileEntryEntity,
        password: String? = null
    ): Result<ArchiveInspectionResult> = withContext(Dispatchers.IO) {
        val path = entry.diskPath ?: return@withContext Result.failure(IllegalStateException("Archivo sin contenido"))
        ArchiveService.inspectArchive(File(path), entry.name, password)
    }

    suspend fun compressToZipAdvanced(
        ids: List<String>,
        archiveName: String,
        targetParentId: String?,
        inVault: Boolean,
        level: ZipCompressionLevel = ZipCompressionLevel.NORMAL,
        password: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<FileEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val all = fileDao.getAllNow()
            val byId = all.associateBy { it.id }
            val finalName = archiveName.trim().let {
                if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
            }
            val zipId = UUID.randomUUID().toString()
            val zipDiskFile = File(storageRoot, "${zipId}_${sanitizeFilename(finalName)}")

            val namedFiles = mutableListOf<Pair<String, File>>()
            fun collectFiles(entry: FileEntryEntity, prefix: String) {
                val entryPath = if (prefix.isEmpty()) entry.name else "$prefix/${entry.name}"
                if (entry.isFolder) {
                    all.filter { it.parentId == entry.id && !it.inTrash }.forEach { child ->
                        collectFiles(child, entryPath)
                    }
                } else if (entry.diskPath != null) {
                    val disk = File(entry.diskPath)
                    if (disk.exists()) namedFiles.add(entryPath to disk)
                }
            }
            ids.forEach { id -> byId[id]?.let { collectFiles(it, "") } }

            ArchiveService.createZipFromStreams(
                namedFiles = namedFiles,
                outputZipFile = zipDiskFile,
                level = level,
                password = password,
                onProgress = onProgress
            ).getOrThrow()

            val bytesHash = CryptoService.computeSha256(zipDiskFile)
            val now = System.currentTimeMillis()
            val zipEntity = FileEntryEntity(
                id = zipId,
                name = finalName,
                isFolder = false,
                parentId = targetParentId,
                inVault = inVault,
                sizeBytes = zipDiskFile.length(),
                mimeType = "application/zip",
                category = FileCategory.ARCHIVES.name,
                diskPath = zipDiskFile.absolutePath,
                sha256 = bytesHash,
                createdAt = now,
                modifiedAt = now
            )
            fileDao.upsert(zipEntity)
            zipEntity
        }
    }

    data class ExtractArchiveResult(
        val extractedCount: Int,
        val destinationPath: String,
        val destinationFolderId: String?,
        val isRealStorage: Boolean
    )

    suspend fun extractArchiveEntry(
        entryId: String,
        mode: ArchiveExtractMode = ArchiveExtractMode.SUBFOLDER,
        customTargetParentId: String? = null,
        customTargetInVault: Boolean = false,
        selectedPaths: Set<String>? = null,
        password: String? = null,
        archiveEntryFallback: FileEntryEntity? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<ExtractArchiveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val wakeLock = AppNotificationHelper.acquireTemporaryWakeLock(context, "ArchiveExtract")
            try {
            val dbArchiveItem = fileDao.getById(entryId)
            val archiveItem = dbArchiveItem
                ?: archiveEntryFallback?.takeIf { it.id == entryId }
                ?: error("Archivo comprimido no encontrado")
            if (dbArchiveItem == null && archiveItem.id.startsWith("real_") && !archiveItem.inVault && !archiveItem.inTrash) {
                runCatching { fileDao.upsert(archiveItem) }
            }
            val diskPath = archiveItem.diskPath ?: error("Archivo sin contenido en disco")
            val archiveFile = File(diskPath)
            if (!archiveFile.exists()) error("El archivo físico no existe: ${archiveItem.name}")

            val destInVault = if (mode == ArchiveExtractMode.CUSTOM_DESTINATION) customTargetInVault else archiveItem.inVault
            val parentEntry = when (mode) {
                ArchiveExtractMode.SAME_FOLDER -> archiveItem.parentId?.let { fileDao.getById(it) }
                ArchiveExtractMode.CUSTOM_DESTINATION -> customTargetParentId?.let { fileDao.getById(it) }
                ArchiveExtractMode.SUBFOLDER -> archiveItem.parentId?.let { fileDao.getById(it) }
            }

            // Detect whether destination lives in real device storage (/storage/emulated/0/...)
            val archiveParentRealDir = archiveFile.parentFile?.takeIf { dir ->
                !destInVault &&
                    !archiveItem.inVault &&
                    !archiveItem.isDecoy &&
                    !StoragePermissionHelper.isInsideAppPrivateStorage(context, dir) &&
                    dir.exists()
            }
            val isRealTarget = !destInVault && !archiveItem.isDecoy && (
                (parentEntry != null && parentEntry.id.startsWith("real_") && parentEntry.diskPath != null) ||
                    (mode != ArchiveExtractMode.CUSTOM_DESTINATION && (archiveItem.id.startsWith("real_") || archiveParentRealDir != null)) ||
                    (mode == ArchiveExtractMode.CUSTOM_DESTINATION && customTargetParentId == null && StoragePermissionHelper.hasAllFilesAccess(context))
                )

            if (isRealTarget) {
                val baseRealDir: File = when {
                    mode == ArchiveExtractMode.CUSTOM_DESTINATION && parentEntry?.diskPath != null -> File(parentEntry.diskPath)
                    mode == ArchiveExtractMode.CUSTOM_DESTINATION -> StoragePermissionHelper.getPrimaryExternalStorageDir()
                    parentEntry?.diskPath != null -> File(parentEntry.diskPath)
                    archiveParentRealDir != null -> archiveParentRealDir
                    else -> StoragePermissionHelper.getPrimaryExternalStorageDir()
                }.let { dir -> runCatching { dir.canonicalFile }.getOrElse { dir } }
                requireAllFilesAccessForPath(baseRealDir)

                // Ensure ancestor folder chain exists in Room DB so extracted folder always has a valid parentId
                val primaryRoot = StoragePermissionHelper.getPrimaryExternalStorageDir()
                val primaryCanonical = runCatching { primaryRoot.canonicalPath }.getOrElse { primaryRoot.absolutePath }
                val baseCanonical = runCatching { baseRealDir.canonicalPath }.getOrElse { baseRealDir.absolutePath }
                val ancestorUpserts = LinkedHashMap<String, FileEntryEntity>()
                val existingById = if (parentEntry == null) fileDao.getAllNow().associateBy { it.id } else emptyMap()

                fun ensureRealAncestorChain(dir: File): String? {
                    val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
                    if (dirCanonical == primaryCanonical || !dirCanonical.startsWith(primaryCanonical)) return null
                    val ancParentId = dir.parentFile?.let { ensureRealAncestorChain(it) }
                    val id = realEntryId(dir)
                    val entity = ancestorUpserts[id] ?: existingById[id] ?: fileToEntity(dir, parentId = ancParentId, existing = null)
                    ancestorUpserts[id] = entity
                    return id
                }

                val resolvedParentEntry: FileEntryEntity? = when {
                    parentEntry != null && parentEntry.id.startsWith("real_") -> parentEntry
                    mode == ArchiveExtractMode.CUSTOM_DESTINATION && customTargetParentId == null -> null
                    baseCanonical == primaryCanonical -> null
                    baseCanonical.startsWith(primaryCanonical) -> {
                        val ensuredId = ensureRealAncestorChain(baseRealDir)
                        if (ancestorUpserts.isNotEmpty()) {
                            ancestorUpserts.values.toList().chunked(400).forEach { fileDao.upsertAll(it) }
                        }
                        ensuredId?.let { ancestorUpserts[it] ?: fileDao.getById(it) }
                    }
                    else -> parentEntry
                }
                val resolvedParentId: String? = resolvedParentEntry?.id

                val targetDir: File
                val targetFolderEntity: FileEntryEntity?
                var createdSubfolder = false
                if (mode == ArchiveExtractMode.SUBFOLDER) {
                    val folderName = ArchiveService.stripArchiveExtension(archiveItem.name)
                    targetDir = File(baseRealDir, folderName)
                    if (!targetDir.exists()) {
                        if (!targetDir.mkdirs()) {
                            throw IOException("No se pudo crear la carpeta: ${targetDir.absolutePath}")
                        }
                        createdSubfolder = true
                    }
                    val now = System.currentTimeMillis()
                    targetFolderEntity = fileToEntity(
                        file = targetDir,
                        parentId = resolvedParentId,
                        existing = fileDao.getById(realEntryId(targetDir)),
                        cachedIsDir = true,
                        cachedModifiedAt = maxOf(targetDir.lastModified(), now),
                        cachedSize = 0L
                    ).copy(isFolder = true, inVault = false, inTrash = false)
                } else {
                    targetDir = baseRealDir
                    if (!targetDir.exists() && !targetDir.mkdirs()) {
                        throw IOException("No se pudo acceder a la carpeta de destino: ${targetDir.absolutePath}")
                    }
                    targetFolderEntity = resolvedParentEntry
                }

                val summary = try {
                    ArchiveService.extractArchiveToDirectory(
                        file = archiveFile,
                        destDir = targetDir,
                        archiveName = archiveItem.name,
                        selectedPaths = selectedPaths,
                        password = password,
                        onProgress = onProgress
                    ).getOrThrow()
                } catch (t: Throwable) {
                    if (createdSubfolder && targetDir.exists() && targetDir.listFiles().isNullOrEmpty()) {
                        runCatching { targetDir.delete() }
                    }
                    if (t is CancellationException) throw t
                    throw t
                }

                // Always upsert the created subfolder first so it is immediately visible in Explorer
                if (mode == ArchiveExtractMode.SUBFOLDER && targetFolderEntity != null) {
                    val refreshedFolder = targetFolderEntity.copy(
                        parentId = resolvedParentId,
                        modifiedAt = maxOf(targetDir.lastModified(), System.currentTimeMillis()),
                        inTrash = false,
                        inVault = false
                    )
                    fileDao.upsert(refreshedFolder)
                    syncRealDirectory(refreshedFolder)
                } else if (targetFolderEntity != null && targetFolderEntity.id.startsWith("real_")) {
                    syncRealDirectory(targetFolderEntity)
                } else {
                    syncRealRootOnly(baseRealDir)
                }

                // Always refresh the parent folder so the new subfolder / extracted files show up immediately
                if (mode == ArchiveExtractMode.SUBFOLDER) {
                    if (resolvedParentEntry != null && resolvedParentEntry.id.startsWith("real_")) {
                        syncRealDirectory(resolvedParentEntry)
                    } else if (resolvedParentId == null) {
                        syncRealRootOnly(baseRealDir)
                    }
                }

                scanPaths(summary.extractedPaths + targetDir.absolutePath)

                return@runCatching ExtractArchiveResult(
                    extractedCount = summary.extractedFiles,
                    destinationPath = targetDir.absolutePath,
                    destinationFolderId = targetFolderEntity?.id ?: resolvedParentId,
                    isRealStorage = true
                )
            }

            // App-managed internal storage / Vault path: stream to temp folder, then move into storageRoot without RAM buffering
            val tempExtractDir = File(context.cacheDir, "extract_${UUID.randomUUID()}").apply { mkdirs() }
            try {
                val summary = ArchiveService.extractArchiveToDirectory(
                    file = archiveFile,
                    destDir = tempExtractDir,
                    archiveName = archiveItem.name,
                    selectedPaths = selectedPaths,
                    password = password,
                    onProgress = onProgress
                ).getOrThrow()

                val baseParentId = when (mode) {
                    ArchiveExtractMode.SAME_FOLDER -> archiveItem.parentId
                    ArchiveExtractMode.CUSTOM_DESTINATION -> customTargetParentId
                    ArchiveExtractMode.SUBFOLDER -> {
                        val baseName = ArchiveService.stripArchiveExtension(archiveItem.name)
                        createFolder(baseName, archiveItem.parentId, destInVault, forceManaged = true).id
                    }
                }

                val folderCache = mutableMapOf("" to baseParentId)
                suspend fun ensureFolderChain(relDir: String): String? {
                    val clean = relDir.trim('/')
                    if (clean.isEmpty()) return baseParentId
                    if (folderCache.containsKey(clean)) return folderCache[clean]
                    var acc = ""
                    var curParent = baseParentId
                    for (part in clean.split('/')) {
                        if (part.isBlank() || part == "." || part == "..") continue
                        acc = if (acc.isEmpty()) part else "$acc/$part"
                        val cached = folderCache[acc]
                        if (cached != null) {
                            curParent = cached
                        } else {
                            val created = createFolder(part, curParent, destInVault, forceManaged = true)
                            folderCache[acc] = created.id
                            curParent = created.id
                        }
                    }
                    return curParent
                }

                val rootCanonical = tempExtractDir.canonicalPath
                var registeredFiles = 0
                tempExtractDir.walkTopDown().forEach { diskItem ->
                    if (diskItem == tempExtractDir) return@forEach
                    val rel = diskItem.canonicalPath
                        .removePrefix(rootCanonical)
                        .trimStart(File.separatorChar)
                        .replace(File.separatorChar, '/')
                    if (rel.isBlank()) return@forEach
                    if (diskItem.isDirectory) {
                        ensureFolderChain(rel)
                    } else {
                        val lastSlash = rel.lastIndexOf('/')
                        val dirPart = if (lastSlash > 0) rel.substring(0, lastSlash) else ""
                        val fileName = if (lastSlash >= 0) rel.substring(lastSlash + 1) else rel
                        val targetParent = ensureFolderChain(dirPart)
                        val newId = UUID.randomUUID().toString()
                        val destDiskFile = File(storageRoot, "${newId}_${sanitizeFilename(fileName)}")
                        if (!diskItem.renameTo(destDiskFile)) {
                            diskItem.inputStream().use { input ->
                                FileOutputStream(destDiskFile).use { output -> input.copyTo(output, 32 * 1024) }
                            }
                        }
                        val mime = guessMimeType(fileName)
                        val cat = detectCategory(fileName, mime, targetParent)
                        val now = System.currentTimeMillis()
                        val entity = FileEntryEntity(
                            id = newId,
                            name = fileName,
                            isFolder = false,
                            parentId = targetParent,
                            inVault = destInVault,
                            sizeBytes = destDiskFile.length(),
                            mimeType = mime,
                            category = cat.name,
                            diskPath = destDiskFile.absolutePath,
                            sha256 = CryptoService.computeSha256(destDiskFile),
                            createdAt = now,
                            modifiedAt = now
                        )
                        fileDao.upsert(entity)
                        registeredFiles++
                    }
                }

                val byId = fileDao.getAllNow().associateBy { it.id }
                val destFolderEntity = baseParentId?.let { byId[it] }
                val readableDest = if (destFolderEntity != null) {
                    val parentPath = buildReadablePath(destFolderEntity, byId)
                    "$parentPath/${destFolderEntity.name}".replace("//", "/")
                } else {
                    if (destInVault) "/Bóveda" else "/Inicio"
                }

                ExtractArchiveResult(
                    extractedCount = registeredFiles.coerceAtLeast(summary.extractedFiles),
                    destinationPath = readableDest,
                    destinationFolderId = baseParentId,
                    isRealStorage = false
                )
            } finally {
                tempExtractDir.deleteRecursively()
            }
            } finally {
                AppNotificationHelper.releaseWakeLock(wakeLock)
            }
        }.onSuccess { extractRes ->
            AppNotificationHelper.postCompletionNotification(
                context = context,
                notificationId = 2003,
                title = "Extracción completada",
                body = "${extractRes.extractedCount} archivo(s) en ${extractRes.destinationPath}"
            )
        }.also { result ->
            val err = result.exceptionOrNull()
            if (err is CancellationException) throw err
        }
    }

    suspend fun compressToZip(
        ids: List<String>,
        archiveName: String,
        targetParentId: String?,
        inVault: Boolean
    ): Result<FileEntryEntity> = compressToZipAdvanced(
        ids = ids,
        archiveName = archiveName,
        targetParentId = targetParentId,
        inVault = inVault
    )

    suspend fun extractZip(zipEntryId: String): Result<FileEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val res = extractArchiveEntry(
                entryId = zipEntryId,
                mode = ArchiveExtractMode.SUBFOLDER
            ).getOrThrow()
            val folderId = res.destinationFolderId
                ?: error("No se pudo localizar la carpeta extraída")
            fileDao.getById(folderId) ?: error("Carpeta extraída no encontrada")
        }
    }

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val all = fileDao.getAllNow()
        val appUsed = all.filter { !it.isFolder && !it.isDecoy }.sumOf { it.sizeBytes }
        val statFs = StatFs(context.filesDir.absolutePath)
        val total = statFs.totalBytes
        val avail = statFs.availableBytes
        val used = (total - avail).coerceAtLeast(0L)
        StorageStats(
            usedByAppBytes = appUsed,
            deviceUsedBytes = used,
            deviceTotalBytes = total,
            deviceAvailableBytes = avail
        )
    }

    fun readTextPreview(entry: FileEntryEntity, maxChars: Int = 80_000): String {
        val path = entry.diskPath ?: return ""
        val file = File(path)
        if (!file.exists()) return ""
        return try {
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                val buf = CharArray(maxChars)
                val read = reader.read(buf)
                if (read <= 0) "" else String(buf, 0, read)
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun buildReadablePath(entry: FileEntryEntity, byId: Map<String, FileEntryEntity>): String {
        val segments = mutableListOf<String>()
        var cur = entry.parentId
        var guard = 0
        while (cur != null && guard < 32) {
            val p = byId[cur] ?: break
            segments.add(0, p.name)
            cur = p.parentId
            guard++
        }
        val prefix = if (entry.inVault) "/Bóveda" else "/Inicio"
        return if (segments.isEmpty()) prefix else "$prefix/${segments.joinToString("/")}"
    }

    fun computeFolderSizeRecursive(folderId: String, all: List<FileEntryEntity>): Long {
        var total = 0L
        all.filter { it.parentId == folderId && !it.inTrash }.forEach { child ->
            total += if (child.isFolder) computeFolderSizeRecursive(child.id, all) else child.sizeBytes
        }
        return total
    }

    private fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "json" -> "application/json"
            "md", "kt", "ts", "tsx", "js", "xml", "log", "csv" -> "text/plain"
            "pdf" -> "application/pdf"
            "wav" -> "audio/wav"
            "mgenc", "mgbak" -> "application/octet-stream"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun detectCategory(name: String, mime: String, parentId: String?): FileCategory {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".apk") -> FileCategory.APKS
            ArchiveService.isArchiveFilename(lower) -> FileCategory.ARCHIVES
            mime.startsWith("image/") -> FileCategory.IMAGES
            mime.startsWith("video/") -> FileCategory.VIDEOS
            mime.startsWith("audio/") -> FileCategory.AUDIO
            mime == "application/pdf" || mime.startsWith("text/") ||
                lower.endsWith(".doc") || lower.endsWith(".docx") ||
                lower.endsWith(".json") || lower.endsWith(".txt") -> FileCategory.DOCUMENTS
            else -> FileCategory.DOWNLOADS
        }
    }

    // --- Real Internal Storage Sync (/storage/emulated/0) ---

    suspend fun syncRealDeviceStorage(
        rootDir: File = StoragePermissionHelper.getPrimaryExternalStorageDir()
    ): Int = withContext(Dispatchers.IO) {
        if (!rootDir.exists() || !rootDir.canRead()) return@withContext 0
        val rootChildren = rootDir.listFiles() ?: return@withContext 0
        if (rootChildren.isEmpty()) return@withContext 0

        val allExisting = fileDao.getAllNow()
        val existingById = allExisting.associateBy { it.id }

        // Remove seeded/demo internal entries once real device storage is readable
        val demoIdsToRemove = allExisting.filter { entry ->
            !entry.inVault &&
                !entry.inTrash &&
                !entry.isDecoy &&
                entry.storageSource == StorageSource.INTERNAL.name &&
                !entry.id.startsWith("real_") &&
                (entry.diskPath == null || entry.diskPath.startsWith(storageRoot.absolutePath))
        }.map { it.id }
        if (demoIdsToRemove.isNotEmpty()) {
            demoIdsToRemove.chunked(400).forEach { chunk ->
                fileDao.deleteByIds(chunk)
            }
        }

        val quickIndexFolders = setOf(
            "dcim", "download", "downloads", "documents", "pictures",
            "music", "movies", "podcasts", "ringtones", "recordings", "notifications", "alarms"
        )
        val toUpsert = mutableListOf<FileEntryEntity>()
        val seenIds = mutableSetOf<String>()

        val visibleRootChildren = rootChildren
            .filter { !it.name.startsWith(".") }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })

        val quickIndexRootIds = mutableSetOf<String>()
        for (file in visibleRootChildren) {
            if (isInsideVaultRoot(file.absolutePath)) continue
            val entity = fileToEntity(file, parentId = null, existing = existingById[realEntryId(file)])
            if (!entity.inVault && !entity.inTrash) {
                toUpsert.add(entity)
                seenIds.add(entity.id)
            }

            if (file.isDirectory && file.canRead() && file.name.lowercase() in quickIndexFolders) {
                quickIndexRootIds.add(entity.id)
                val subFiles = file.listFiles()
                    ?.filter { !it.name.startsWith(".") && !isInsideVaultRoot(it.absolutePath) }
                    ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() })
                    ?.take(250)
                    .orEmpty()
                for (sub in subFiles) {
                    val subEntity = fileToEntity(sub, parentId = entity.id, existing = existingById[realEntryId(sub)])
                    if (!subEntity.inVault && !subEntity.inTrash) {
                        toUpsert.add(subEntity)
                        seenIds.add(subEntity.id)
                    }
                }
            }
        }

        val dedupedUpsert = LinkedHashMap<String, FileEntryEntity>(toUpsert.size)
        for (item in toUpsert) {
            dedupedUpsert[item.id] = item
        }
        if (dedupedUpsert.isNotEmpty()) {
            dedupedUpsert.values.toList().chunked(400).forEach { chunk ->
                fileDao.upsertAll(chunk)
            }
        }

        // Prune deleted root-level & quick-index real entries AND any duplicate non-canonical rows pointing to the same diskPath
        val staleIds = mutableSetOf<String>()
        val syncedCanonicalPaths = dedupedUpsert.values.mapNotNull { it.diskPath }.map { p ->
            runCatching { File(p).canonicalPath }.getOrElse { p }
        }.toSet()
        val latestEntries = allExisting.filter { entry ->
            entry.id.startsWith("real_") &&
                !entry.inTrash &&
                !entry.inVault &&
                entry.diskPath != null
        }
        latestEntries.forEach { entry ->
            val path = entry.diskPath ?: return@forEach
            val inSyncedScope = entry.parentId == null || entry.parentId in quickIndexRootIds
            if (inSyncedScope && entry.id !in seenIds && !File(path).exists()) {
                staleIds.add(entry.id)
            }
        }
        // Deduplicate by canonical path across ALL non-vault/non-trash/non-decoy rows (including freshly upserted & legacy IDs)
        val candidateById = LinkedHashMap<String, FileEntryEntity>()
        allExisting.forEach { entry ->
            if (!entry.inTrash && !entry.inVault && !entry.isDecoy && entry.diskPath != null && entry.id !in staleIds) {
                candidateById[entry.id] = entry
            }
        }
        dedupedUpsert.values.forEach { candidateById[it.id] = it }
        candidateById.values
            .groupBy { entry ->
                runCatching { File(entry.diskPath!!).canonicalPath }.getOrElse { entry.diskPath!! }
            }
            .forEach { (canonicalPath, group) ->
                if (group.size > 1 && (canonicalPath in syncedCanonicalPaths || group.any { it.id.startsWith("real_") })) {
                    val canonicalId = realEntryId(File(canonicalPath))
                    val keeper = group.firstOrNull { it.id == canonicalId }
                        ?: group.firstOrNull { it.id.startsWith("real_") }
                        ?: group.maxByOrNull { it.modifiedAt }!!
                    group.forEach { candidate ->
                        if (candidate.id != keeper.id) staleIds.add(candidate.id)
                    }
                }
            }
        if (staleIds.isNotEmpty()) {
            staleIds.toList().chunked(400).forEach { chunk ->
                fileDao.deleteByIds(chunk)
            }
        }

        dedupedUpsert.size
    }

    suspend fun syncRealRootOnly(
        rootDir: File = StoragePermissionHelper.getPrimaryExternalStorageDir()
    ): Int = withContext(Dispatchers.IO) {
        if (!rootDir.exists() || !rootDir.canRead()) return@withContext 0
        val rootChildren = rootDir.listFiles() ?: return@withContext 0
        val allExisting = fileDao.getAllNow()
        val existingById = allExisting.associateBy { it.id }
        val toUpsert = LinkedHashMap<String, FileEntryEntity>()
        val seenIds = mutableSetOf<String>()

        rootChildren
            .filter { !it.name.startsWith(".") && !it.name.equals(".thumbnails", true) && !isInsideVaultRoot(it.absolutePath) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() })
            .forEach { file ->
                currentCoroutineContext().ensureActive()
                val id = realEntryId(file)
                val entity = fileToEntity(file, parentId = null, existing = existingById[id])
                if (!entity.inVault && !entity.inTrash) {
                    toUpsert[entity.id] = entity
                    seenIds.add(entity.id)
                }
            }

        if (toUpsert.isNotEmpty()) {
            toUpsert.values.toList().chunked(400).forEach { chunk ->
                fileDao.upsertAll(chunk)
            }
        }

        val staleIds = mutableSetOf<String>()
        allExisting.filter { entry ->
            entry.id.startsWith("real_") &&
                entry.parentId == null &&
                !entry.inTrash &&
                !entry.inVault &&
                entry.diskPath != null
        }.forEach { entry ->
            if (entry.id !in seenIds && !File(entry.diskPath!!).exists()) {
                staleIds.add(entry.id)
            }
        }
        if (staleIds.isNotEmpty()) {
            staleIds.toList().chunked(400).forEach { chunk ->
                fileDao.deleteByIds(chunk)
            }
        }
        toUpsert.size
    }

    suspend fun registerPublicFiles(
        files: List<File>,
        rootDir: File = StoragePermissionHelper.getPrimaryExternalStorageDir()
    ): List<FileEntryEntity> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext emptyList()
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrElse { rootDir.absolutePath }
        val existingById = fileDao.getAllNow().associateBy { it.id }
        val toUpsert = LinkedHashMap<String, FileEntryEntity>()
        val registeredFiles = mutableListOf<FileEntryEntity>()
        val pathsToScan = mutableListOf<String>()

        fun ensureAncestorFolder(dir: File): String? {
            val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (dirCanonical == rootCanonical || !dirCanonical.startsWith(rootCanonical)) return null
            val parentId = dir.parentFile?.let { ensureAncestorFolder(it) }
            val id = realEntryId(dir)
            val entity = toUpsert[id] ?: existingById[id] ?: fileToEntity(dir, parentId = parentId, existing = null)
            toUpsert[id] = entity
            return id
        }

        files.forEach { file ->
            if (!file.exists() || !file.isFile || isInsideVaultRoot(file.absolutePath)) return@forEach
            val parentId = file.parentFile?.let { ensureAncestorFolder(it) }
            val id = realEntryId(file)
            val entity = fileToEntity(file, parentId = parentId, existing = existingById[id])
            toUpsert[id] = entity
            registeredFiles.add(entity)
            pathsToScan.add(file.absolutePath)
        }

        if (toUpsert.isNotEmpty()) {
            toUpsert.values.toList().chunked(400).forEach { chunk ->
                fileDao.upsertAll(chunk)
            }
        }
        scanPaths(pathsToScan)
        registeredFiles
    }

    suspend fun syncRealDirectory(folder: FileEntryEntity): Int = withContext(Dispatchers.IO) {
        if (!folder.isFolder || !folder.id.startsWith("real_")) return@withContext 0
        val dirPath = folder.diskPath ?: return@withContext 0
        if (isInsideVaultRoot(dirPath)) return@withContext 0
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return@withContext 0
        val children = dir.listFiles() ?: return@withContext 0

        val existingAll = fileDao.getAllNow()
        val existingById = existingAll.associateBy { it.id }
        val toUpsert = LinkedHashMap<String, FileEntryEntity>()
        val seenIds = mutableSetOf<String>()
        val isAndroidDir = dir.name.equals("Android", ignoreCase = true)

        // Single-pass stat caching eliminates O(N log N) FUSE syscalls during sort
        val metas = ArrayList<CachedFileMeta>(children.size)
        for (file in children) {
            currentCoroutineContext().ensureActive()
            val name = file.name
            if (name.startsWith(".") || name.equals(".thumbnails", true)) continue
            if (isAndroidDir && (name.equals("data", true) || name.equals("obb", true))) continue
            if (isInsideVaultRoot(file.absolutePath)) continue
            val isDir = file.isDirectory
            val mod = file.lastModified()
            val len = if (isDir) 0L else file.length().coerceAtLeast(0L)
            metas.add(CachedFileMeta(file, isDir, mod, len))
        }
        metas.sortWith(compareByDescending<CachedFileMeta> { it.isDir }.thenByDescending { it.modifiedAt })

        val limit = minOf(metas.size, 2_000)
        for (i in 0 until limit) {
            val m = metas[i]
            val id = realEntryId(m.file)
            val entity = fileToEntity(
                file = m.file,
                parentId = folder.id,
                existing = existingById[id],
                cachedIsDir = m.isDir,
                cachedModifiedAt = m.modifiedAt,
                cachedSize = m.sizeBytes
            )
            if (!entity.inVault && !entity.inTrash) {
                toUpsert[entity.id] = entity
                seenIds.add(entity.id)
            }
        }

        if (toUpsert.isNotEmpty()) {
            toUpsert.values.toList().chunked(400).forEach { chunk ->
                fileDao.upsertAll(chunk)
            }
        }

        val staleChildIds = mutableSetOf<String>()
        val folderChildren = existingAll.filter { entry ->
            entry.id.startsWith("real_") &&
                entry.parentId == folder.id &&
                !entry.inTrash &&
                !entry.inVault &&
                entry.diskPath != null
        }
        folderChildren.forEach { entry ->
            if (entry.id !in seenIds && !File(entry.diskPath!!).exists()) {
                staleChildIds.add(entry.id)
            }
        }
        val childCandidates = LinkedHashMap<String, FileEntryEntity>()
        existingAll.forEach { entry ->
            if (!entry.inTrash && !entry.inVault && !entry.isDecoy && entry.parentId == folder.id && entry.diskPath != null && entry.id !in staleChildIds) {
                childCandidates[entry.id] = entry
            }
        }
        toUpsert.values.forEach { childCandidates[it.id] = it }
        childCandidates.values
            .groupBy { entry -> runCatching { File(entry.diskPath!!).canonicalPath }.getOrElse { entry.diskPath!! } }
            .forEach { (canonicalPath, group) ->
                if (group.size > 1) {
                    val canonicalId = realEntryId(File(canonicalPath))
                    val keeper = group.firstOrNull { it.id == canonicalId }
                        ?: group.firstOrNull { it.id.startsWith("real_") }
                        ?: group.maxByOrNull { it.modifiedAt }!!
                    group.forEach { candidate ->
                        if (candidate.id != keeper.id) staleChildIds.add(candidate.id)
                    }
                }
            }
        if (staleChildIds.isNotEmpty()) {
            staleChildIds.toList().chunked(400).forEach { chunk ->
                fileDao.deleteByIds(chunk)
            }
        }

        toUpsert.size
    }

    private data class CachedFileMeta(
        val file: File,
        val isDir: Boolean,
        val modifiedAt: Long,
        val sizeBytes: Long
    )

    private fun fileToEntity(
        file: File,
        parentId: String?,
        existing: FileEntryEntity?,
        cachedIsDir: Boolean? = null,
        cachedModifiedAt: Long? = null,
        cachedSize: Long? = null
    ): FileEntryEntity {
        val id = realEntryId(file)
        val isDir = cachedIsDir ?: file.isDirectory
        val name = file.name.ifBlank { file.absolutePath }
        val mime = if (isDir) "inode/directory" else guessMimeType(name)
        val category = if (isDir) {
            when (name.lowercase()) {
                "dcim", "pictures", "screenshots" -> FileCategory.IMAGES
                "movies", "video", "videos" -> FileCategory.VIDEOS
                "music", "audio", "recordings", "podcasts", "ringtones" -> FileCategory.AUDIO
                "download", "downloads" -> FileCategory.DOWNLOADS
                "documents" -> FileCategory.DOCUMENTS
                else -> FileCategory.OTHER
            }
        } else {
            detectCategory(name, mime, parentId)
        }
        val modified = (cachedModifiedAt ?: file.lastModified()).takeIf { it > 0L } ?: System.currentTimeMillis()
        val size = if (isDir) 0L else (cachedSize ?: file.length()).coerceAtLeast(0L)
        return FileEntryEntity(
            id = id,
            name = name,
            isFolder = isDir,
            parentId = if (existing != null && !existing.inTrash && !existing.inVault) {
                parentId ?: existing.parentId
            } else {
                existing?.parentId ?: parentId
            },
            inVault = existing?.inVault ?: false,
            inTrash = existing?.inTrash ?: false,
            originalParentId = existing?.originalParentId,
            originalPath = file.absolutePath,
            originalInVault = existing?.originalInVault ?: false,
            deletedAt = existing?.deletedAt,
            sizeBytes = size,
            mimeType = mime,
            category = category.name,
            diskPath = file.absolutePath,
            sha256 = existing?.sha256 ?: "",
            createdAt = existing?.createdAt ?: modified,
            modifiedAt = modified,
            isLocked = existing?.isLocked ?: false,
            isHidden = existing?.isHidden ?: false,
            useCustomLock = existing?.useCustomLock ?: false,
            isFavorite = existing?.isFavorite ?: false,
            colorTag = existing?.colorTag,
            isDecoy = false,
            storageSource = StorageSource.INTERNAL.name,
            isEncryptedPackage = existing?.isEncryptedPackage ?: name.endsWith(".mgenc", true)
        )
    }

    suspend fun scanAllRecentRealFiles(
        dbFiles: List<FileEntryEntity>,
        rootDir: File = StoragePermissionHelper.getPrimaryExternalStorageDir()
    ): List<FileEntryEntity> = withContext(Dispatchers.IO) {
        val byId = dbFiles.associateBy { it.id }
        val byDiskPath = dbFiles.mapNotNull { entry ->
            entry.diskPath?.let { path -> path to entry }
        }.toMap()

        fun hasBlockedAncestor(entry: FileEntryEntity): Boolean {
            var cur = entry.parentId
            var guard = 0
            while (cur != null && guard < 64) {
                val p = byId[cur] ?: break
                if (p.inTrash || p.inVault || p.isHidden || p.isLocked || p.isDecoy) {
                    return true
                }
                cur = p.parentId
                guard++
            }
            return false
        }

        val collected = LinkedHashMap<String, FileEntryEntity>(dbFiles.size + 128)
        val primaryUserFolders = setOf("download", "downloads", "documents", "pictures", "dcim", "music")
        val rootCanonicalPrefix = runCatching { rootDir.canonicalPath }.getOrElse { rootDir.absolutePath }
            .trimEnd(File.separatorChar) + File.separatorChar

        // 1. Include eligible files tracked in DB (skip expensive FUSE re-stat for files inside primary folders scanned below)
        dbFiles.forEach { entry ->
            if (entry.isFolder || entry.inTrash || entry.inVault || entry.isHidden || entry.isDecoy) return@forEach
            if (isInsideVaultRoot(entry.diskPath)) return@forEach
            if (entry.mimeType.equals("inode/directory", ignoreCase = true) ||
                entry.mimeType.equals("vnd.android.document/directory", ignoreCase = true)
            ) {
                return@forEach
            }
            if (hasBlockedAncestor(entry)) return@forEach

            val path = entry.diskPath
            if (!path.isNullOrBlank()) {
                val underPrimaryScan = path.startsWith(rootCanonicalPrefix) &&
                    path.removePrefix(rootCanonicalPrefix).substringBefore(File.separatorChar).lowercase() in primaryUserFolders
                if (underPrimaryScan) {
                    collected[path] = entry
                } else {
                    val f = File(path)
                    if (f.exists() && f.isFile) {
                        collected[f.absolutePath] = entry
                    }
                }
            } else {
                collected[entry.id] = entry
            }
        }

        // 2. Fast shallow single-pass scan of primary user folders only (Download, Documents, Pictures, DCIM, Music) + root files.
        val maxSubDepthInsideUserFolder = 1 // e.g., DCIM/Camera, Download/MiGestor, Download/Proyectos
        val maxFilesPerUserFolder = 350
        if (rootDir.exists() && rootDir.isDirectory && rootDir.canRead()) {
            val visitedDirs = HashSet<String>(32)
            val rootChildren = rootDir.listFiles().orEmpty()

            suspend fun scanShallowUserDir(dir: File, depthInside: Int, budgetLeft: IntArray) {
                if (depthInside > maxSubDepthInsideUserFolder || budgetLeft[0] <= 0) return
                val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
                if (isInsideVaultRoot(dirCanonical) || !visitedDirs.add(dirCanonical)) return
                val children = dir.listFiles() ?: return

                // Single-pass stat caching: avoids O(N log N) FUSE lastModified()/isFile syscalls
                val fileMetas = ArrayList<CachedFileMeta>(minOf(children.size, 512))
                val subDirs = ArrayList<File>()
                for (child in children) {
                    currentCoroutineContext().ensureActive()
                    val name = child.name
                    if (name.startsWith(".") || name.equals(".thumbnails", true) || isInsideVaultRoot(child.absolutePath)) continue
                    if (child.isDirectory) {
                        if (depthInside < maxSubDepthInsideUserFolder) subDirs.add(child)
                    } else {
                        val mod = child.lastModified()
                        val len = child.length().coerceAtLeast(0L)
                        fileMetas.add(CachedFileMeta(child, isDir = false, modifiedAt = mod, sizeBytes = len))
                    }
                }
                fileMetas.sortByDescending { it.modifiedAt }

                for (m in fileMetas) {
                    if (budgetLeft[0] <= 0) break
                    val existing = byDiskPath[m.file.absolutePath] ?: byId[realEntryId(m.file)]
                    if (existing != null &&
                        (existing.isFolder || existing.inTrash || existing.inVault || existing.isHidden || existing.isDecoy || hasBlockedAncestor(existing))
                    ) {
                        continue
                    }
                    val parentEntityId = existing?.parentId ?: (byDiskPath[dir.absolutePath]?.id ?: realEntryId(dir))
                    val entity = fileToEntity(
                        file = m.file,
                        parentId = parentEntityId,
                        existing = existing,
                        cachedIsDir = false,
                        cachedModifiedAt = m.modifiedAt,
                        cachedSize = m.sizeBytes
                    )
                    if (!entity.isFolder && !entity.inTrash && !entity.inVault && !entity.isHidden && !entity.isDecoy) {
                        collected[m.file.absolutePath] = entity
                        budgetLeft[0]--
                    }
                }

                for (sub in subDirs) {
                    if (budgetLeft[0] <= 0) break
                    currentCoroutineContext().ensureActive()
                    val dirEntity = byDiskPath[sub.absolutePath] ?: byId[realEntryId(sub)]
                    val blocked = dirEntity != null &&
                        (dirEntity.inTrash || dirEntity.inVault || dirEntity.isHidden || dirEntity.isLocked || dirEntity.isDecoy || hasBlockedAncestor(dirEntity))
                    if (!blocked && sub.canRead()) {
                        scanShallowUserDir(sub, depthInside + 1, budgetLeft)
                    }
                }
            }

            for (child in rootChildren) {
                currentCoroutineContext().ensureActive()
                val name = child.name
                if (name.startsWith(".") || name.equals(".thumbnails", true) || isInsideVaultRoot(child.absolutePath)) continue
                if (child.isFile) {
                    val existing = byDiskPath[child.absolutePath] ?: byId[realEntryId(child)]
                    if (existing != null &&
                        (existing.isFolder || existing.inTrash || existing.inVault || existing.isHidden || existing.isDecoy || hasBlockedAncestor(existing))
                    ) {
                        continue
                    }
                    val mod = child.lastModified()
                    val len = child.length().coerceAtLeast(0L)
                    val entity = fileToEntity(
                        file = child,
                        parentId = null,
                        existing = existing,
                        cachedIsDir = false,
                        cachedModifiedAt = mod,
                        cachedSize = len
                    )
                    if (!entity.isFolder && !entity.inTrash && !entity.inVault && !entity.isHidden && !entity.isDecoy) {
                        collected[child.absolutePath] = entity
                    }
                } else if (child.isDirectory && name.lowercase() in primaryUserFolders && child.canRead()) {
                    val dirEntity = byDiskPath[child.absolutePath] ?: byId[realEntryId(child)]
                    val blocked = dirEntity != null &&
                        (dirEntity.inTrash || dirEntity.inVault || dirEntity.isHidden || dirEntity.isLocked || dirEntity.isDecoy || hasBlockedAncestor(dirEntity))
                    if (!blocked) {
                        scanShallowUserDir(child, depthInside = 0, budgetLeft = intArrayOf(maxFilesPerUserFolder))
                    }
                }
            }
        }

        com.example.ui.util.FileSortUtil.sortRecentFilesNewestFirst(collected.values.toList())
    }

    private fun realEntryId(file: File): String =
        "real_" + CryptoService.computeSha256(file.absolutePath.toByteArray(Charsets.UTF_8)).take(24)

    private fun sanitizeFilename(name: String): String =
        name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)

    private fun sanitizeFilenameKeepSpaces(name: String): String =
        File(name).name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "archivo_${System.currentTimeMillis()}" }

    private fun uniquePublicFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var i = 1
        while (candidate.exists() && i < 999) {
            candidate = File(dir, "$stem ($i)$ext")
            i++
        }
        return candidate
    }
}
