package com.example.services

import com.example.data.model.ArchiveEntryInfo
import com.example.data.model.ArchiveInspectionResult
import com.example.data.model.ZipCompressionLevel
import com.github.junrar.Archive
import com.github.junrar.exception.RarException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipFile as JavaZipFile
import java.util.zip.ZipInputStream

data class ExtractSummary(
    val extractedFiles: Int,
    val createdDirs: Int,
    val destinationPath: String,
    val extractedPaths: List<String> = emptyList()
)

object ArchiveService {
    private const val BUFFER_SIZE = 8192

    private val supportedExtensions = listOf(
        ".tar.gz", ".tar.bz2", ".tar.xz", ".tgz", ".tbz2", ".txz",
        ".zip", ".rar", ".7z", ".tar", ".gz", ".bz2", ".xz", ".iso", ".jar"
    )

    private val RAR5_SIGNATURE = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00)

    fun isArchiveFilename(name: String): Boolean {
        val lower = name.lowercase()
        return supportedExtensions.any { lower.endsWith(it) }
    }

    fun stripArchiveExtension(name: String): String {
        val lower = name.lowercase()
        val match = supportedExtensions.firstOrNull { lower.endsWith(it) }
        val base = if (match != null && name.length > match.length) {
            name.substring(0, name.length - match.length)
        } else {
            name.substringBeforeLast('.', name)
        }
        return base.trim().ifBlank { "Extraido" }
    }

    fun detectArchiveFormatLabel(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".tar.gz") -> "TAR.GZ"
            lower.endsWith(".tar.bz2") -> "TAR.BZ2"
            lower.endsWith(".tar.xz") -> "TAR.XZ"
            lower.endsWith(".tgz") -> "TGZ"
            lower.endsWith(".tbz2") -> "TBZ2"
            lower.endsWith(".txz") -> "TXZ"
            lower.endsWith(".zip") -> "ZIP"
            lower.endsWith(".jar") -> "JAR"
            lower.endsWith(".apk") -> "APK"
            lower.endsWith(".7z") -> "7Z"
            lower.endsWith(".tar") -> "TAR"
            lower.endsWith(".gz") -> "GZ"
            lower.endsWith(".bz2") -> "BZ2"
            lower.endsWith(".xz") -> "XZ"
            lower.endsWith(".rar") -> "RAR"
            lower.endsWith(".iso") -> "ISO"
            else -> "COMPRIMIDO"
        }
    }

    private fun isRar5Header(file: File): Boolean {
        if (!file.exists() || file.length() < RAR5_SIGNATURE.size) return false
        return try {
            val head = ByteArray(RAR5_SIGNATURE.size)
            FileInputStream(file).use { fis ->
                val read = fis.read(head)
                read == RAR5_SIGNATURE.size && head.contentEquals(RAR5_SIGNATURE)
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Resolves an archive entry path safely inside [destRoot], guarding against Zip Slip
     * (absolute paths, drive letters, and ".." traversal outside destination).
     */
    fun resolveSafeTarget(
        destRoot: File,
        destRootCanonical: String,
        rawEntryPath: String
    ): File? {
        val normalized = rawEntryPath.replace('\\', '/').trim()
        if (normalized.isEmpty() || normalized == ".") return null
        val cleaned = normalized.trimStart('/').trimEnd('/')
        if (cleaned.isEmpty()) return null
        val segments = cleaned.split('/')
        if (segments.any { it == ".." }) {
            throw SecurityException("Ruta insegura bloqueada (Zip Slip): $rawEntryPath")
        }
        val candidate = File(destRoot, cleaned)
        val candidateCanonical = candidate.canonicalPath
        if (candidateCanonical != destRootCanonical &&
            !candidateCanonical.startsWith(destRootCanonical + File.separator)
        ) {
            throw SecurityException("Ruta insegura bloqueada (Zip Slip): $rawEntryPath")
        }
        return candidate
    }

    private fun isEntrySelected(cleanPath: String, selectedPaths: Set<String>?): Boolean {
        if (selectedPaths.isNullOrEmpty()) return true
        val normalized = cleanPath.replace('\\', '/').trim('/')
        return selectedPaths.any { sel ->
            val s = sel.replace('\\', '/').trim('/')
            normalized == s || normalized.startsWith("$s/")
        }
    }

    private fun copyStreamToFile(
        input: InputStream,
        targetFile: File,
        checkActive: () -> Unit,
        onBytes: (Long) -> Unit = {}
    ): Long {
        targetFile.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw java.io.IOException("No se pudo crear la carpeta: ${parent.absolutePath}")
            }
        }
        var total = 0L
        val buffer = ByteArray(BUFFER_SIZE)
        FileOutputStream(targetFile).use { fos ->
            while (true) {
                checkActive()
                val read = input.read(buffer)
                if (read <= 0) break
                fos.write(buffer, 0, read)
                total += read
                onBytes(read.toLong())
            }
            fos.flush()
        }
        return total
    }

    private fun ensureDirWithTracking(
        dir: File,
        createdDirs: MutableList<File>
    ): Boolean {
        if (dir.exists()) return false
        val missingChain = mutableListOf<File>()
        var cursor: File? = dir
        while (cursor != null && !cursor.exists()) {
            missingChain.add(cursor)
            cursor = cursor.parentFile
        }
        if (!dir.mkdirs() && !dir.exists()) {
            throw java.io.IOException("No se pudo crear la carpeta: ${dir.absolutePath}")
        }
        // Record from shallowest to deepest so reverse cleanup removes empty nested dirs cleanly
        missingChain.asReversed().forEach { createdDirs.add(it) }
        return true
    }

    private fun cleanupPartialExtraction(
        createdFiles: List<File>,
        createdDirs: List<File>
    ) {
        createdFiles.asReversed().forEach { f ->
            runCatching { if (f.exists() && f.isFile) f.delete() }
        }
        createdDirs.asReversed().forEach { d ->
            runCatching {
                if (d.exists() && d.isDirectory && d.listFiles().isNullOrEmpty()) {
                    d.delete()
                }
            }
        }
    }

    suspend fun inspectArchive(
        file: File,
        archiveName: String = file.name,
        password: String? = null
    ): Result<ArchiveInspectionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val lower = archiveName.lowercase()
            val fmt = detectArchiveFormatLabel(archiveName)
            when {
                lower.endsWith(".zip") || lower.endsWith(".jar") -> {
                    val zip = ZipFile(file)
                    if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())
                    val headers = zip.fileHeaders
                    val entries = headers.map { fh ->
                        val clean = fh.fileName.replace('\\', '/').trimEnd('/')
                        ArchiveEntryInfo(
                            path = clean,
                            name = clean.substringAfterLast('/'),
                            isDirectory = fh.isDirectory,
                            sizeBytes = fh.uncompressedSize.coerceAtLeast(0L),
                            compressedSizeBytes = fh.compressedSize.coerceAtLeast(0L),
                            isEncrypted = fh.isEncrypted
                        )
                    }
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = entries,
                        isPasswordProtected = zip.isEncrypted
                    )
                }

                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    val entries = inspectTarStream(
                        GzipCompressorInputStream(BufferedInputStream(FileInputStream(file)))
                    )
                    ArchiveInspectionResult(formatLabel = fmt, entries = entries, isPasswordProtected = false)
                }

                lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> {
                    val entries = inspectTarStream(
                        BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file)))
                    )
                    ArchiveInspectionResult(formatLabel = fmt, entries = entries, isPasswordProtected = false)
                }

                lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                    val entries = inspectTarStream(
                        XZCompressorInputStream(BufferedInputStream(FileInputStream(file)))
                    )
                    ArchiveInspectionResult(formatLabel = fmt, entries = entries, isPasswordProtected = false)
                }

                lower.endsWith(".tar") -> {
                    val entries = inspectTarStream(BufferedInputStream(FileInputStream(file)))
                    ArchiveInspectionResult(formatLabel = fmt, entries = entries, isPasswordProtected = false)
                }

                lower.endsWith(".gz") -> {
                    val innerName = stripArchiveExtension(archiveName)
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = listOf(
                            ArchiveEntryInfo(
                                path = innerName,
                                name = innerName,
                                isDirectory = false,
                                sizeBytes = file.length(),
                                compressedSizeBytes = file.length()
                            )
                        ),
                        isPasswordProtected = false
                    )
                }

                lower.endsWith(".bz2") -> {
                    val innerName = stripArchiveExtension(archiveName)
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = listOf(
                            ArchiveEntryInfo(
                                path = innerName,
                                name = innerName,
                                isDirectory = false,
                                sizeBytes = file.length(),
                                compressedSizeBytes = file.length()
                            )
                        ),
                        isPasswordProtected = false
                    )
                }

                lower.endsWith(".xz") -> {
                    val innerName = stripArchiveExtension(archiveName)
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = listOf(
                            ArchiveEntryInfo(
                                path = innerName,
                                name = innerName,
                                isDirectory = false,
                                sizeBytes = file.length(),
                                compressedSizeBytes = file.length()
                            )
                        ),
                        isPasswordProtected = false
                    )
                }

                lower.endsWith(".7z") -> {
                    val sz = if (!password.isNullOrEmpty()) {
                        SevenZFile(file, password.toCharArray())
                    } else {
                        SevenZFile(file)
                    }
                    val entries = mutableListOf<ArchiveEntryInfo>()
                    sz.use { archive ->
                        var entry = archive.nextEntry
                        while (entry != null) {
                            val clean = entry.name.replace('\\', '/').trimEnd('/')
                            entries.add(
                                ArchiveEntryInfo(
                                    path = clean,
                                    name = clean.substringAfterLast('/'),
                                    isDirectory = entry.isDirectory,
                                    sizeBytes = entry.size.coerceAtLeast(0L)
                                )
                            )
                            entry = archive.nextEntry
                        }
                    }
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = entries,
                        isPasswordProtected = !password.isNullOrEmpty()
                    )
                }

                lower.endsWith(".rar") -> {
                    if (isRar5Header(file)) {
                        ArchiveInspectionResult(
                            formatLabel = "RAR5",
                            entries = listOf(
                                ArchiveEntryInfo(
                                    path = archiveName,
                                    name = archiveName,
                                    isDirectory = false,
                                    sizeBytes = file.length()
                                )
                            ),
                            isPasswordProtected = false,
                            requiresNativeEngine = true,
                            note = "Este archivo usa el formato RAR5 (no compatible con el extractor Java puro). Convierte a ZIP, 7Z, TAR o RAR4 para extraerlo en Android."
                        )
                    } else {
                        val rarArchive = if (!password.isNullOrEmpty()) {
                            Archive(file, password)
                        } else {
                            Archive(file)
                        }
                        rarArchive.use { arch ->
                            val entries = arch.fileHeaders.map { fh ->
                                val clean = fh.fileName.replace('\\', '/').trim('/')
                                ArchiveEntryInfo(
                                    path = clean,
                                    name = clean.substringAfterLast('/'),
                                    isDirectory = fh.isDirectory,
                                    sizeBytes = fh.fullUnpackSize.coerceAtLeast(0L),
                                    compressedSizeBytes = fh.fullPackSize.coerceAtLeast(0L),
                                    isEncrypted = fh.isEncrypted
                                )
                            }
                            ArchiveInspectionResult(
                                formatLabel = "RAR4",
                                entries = entries,
                                isPasswordProtected = arch.fileHeaders.any { it.isEncrypted }
                            )
                        }
                    }
                }

                lower.endsWith(".iso") -> {
                    ArchiveInspectionResult(
                        formatLabel = fmt,
                        entries = listOf(
                            ArchiveEntryInfo(
                                path = archiveName,
                                name = archiveName,
                                isDirectory = false,
                                sizeBytes = file.length()
                            )
                        ),
                        isPasswordProtected = false,
                        requiresNativeEngine = true,
                        note = "Imagen de disco ISO detectada. La extracción directa de ISO requiere un extractor nativo."
                    )
                }

                else -> error("Formato comprimido no soportado: $archiveName")
            }
        }.recoverCatching { e ->
            throw mapArchiveException(e, archiveName)
        }
    }

    /**
     * Streams archive contents directly to [destDir] on disk on [Dispatchers.IO].
     * Protects against Zip Slip by validating canonical destination paths.
     */
    suspend fun extractArchiveToDirectory(
        file: File,
        destDir: File,
        archiveName: String = file.name,
        selectedPaths: Set<String>? = null,
        password: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<ExtractSummary> = withContext(Dispatchers.IO) {
        val ctx = currentCoroutineContext()
        val checkActive: () -> Unit = { ctx.ensureActive() }
        val createdFiles = mutableListOf<File>()
        val createdDirs = mutableListOf<File>()
        val destExistedBefore = destDir.exists()

        try {
            checkActive()
            if (!file.exists()) {
                throw java.io.FileNotFoundException("El archivo comprimido no existe: ${file.name}")
            }
            if (!destDir.exists() && !destDir.mkdirs()) {
                throw java.io.IOException("No se pudo crear la carpeta de destino: ${destDir.absolutePath}")
            }
            if (!destExistedBefore) {
                createdDirs.add(destDir)
            }
            val destRootCanonical = destDir.canonicalPath
            val lower = archiveName.lowercase()
            onProgress(0.03f)

            val (filesCount, dirsCount) = when {
                lower.endsWith(".zip") || lower.endsWith(".jar") -> {
                    extractZipToDirectory(
                        file = file,
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        password = password,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    extractTarStreamToDirectory(
                        input = GzipCompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)),
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> {
                    extractTarStreamToDirectory(
                        input = BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)),
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                    extractTarStreamToDirectory(
                        input = XZCompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)),
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".tar") -> {
                    extractTarStreamToDirectory(
                        input = BufferedInputStream(FileInputStream(file), BUFFER_SIZE),
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".gz") -> {
                    val outName = stripArchiveExtension(archiveName)
                    val target = resolveSafeTarget(destDir, destRootCanonical, outName)
                        ?: error("Nombre de salida inválido para $archiveName")
                    target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                    if (!target.exists()) createdFiles.add(target)
                    GzipCompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)).use { gzis ->
                        copyStreamToFile(gzis, target, checkActive)
                    }
                    1 to 0
                }

                lower.endsWith(".bz2") -> {
                    val outName = stripArchiveExtension(archiveName)
                    val target = resolveSafeTarget(destDir, destRootCanonical, outName)
                        ?: error("Nombre de salida inválido para $archiveName")
                    target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                    if (!target.exists()) createdFiles.add(target)
                    BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)).use { bzis ->
                        copyStreamToFile(bzis, target, checkActive)
                    }
                    1 to 0
                }

                lower.endsWith(".xz") -> {
                    val outName = stripArchiveExtension(archiveName)
                    val target = resolveSafeTarget(destDir, destRootCanonical, outName)
                        ?: error("Nombre de salida inválido para $archiveName")
                    target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                    if (!target.exists()) createdFiles.add(target)
                    XZCompressorInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)).use { xzis ->
                        copyStreamToFile(xzis, target, checkActive)
                    }
                    1 to 0
                }

                lower.endsWith(".7z") -> {
                    extractSevenZToDirectory(
                        file = file,
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        password = password,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                lower.endsWith(".rar") -> {
                    extractRarToDirectory(
                        file = file,
                        destDir = destDir,
                        destRootCanonical = destRootCanonical,
                        selectedPaths = selectedPaths,
                        password = password,
                        createdFiles = createdFiles,
                        createdDirs = createdDirs,
                        checkActive = checkActive,
                        onProgress = onProgress
                    )
                }

                else -> error("Formato no compatible para extracción en Android: $archiveName")
            }

            checkActive()
            onProgress(1f)
            Result.success(
                ExtractSummary(
                    extractedFiles = filesCount,
                    createdDirs = dirsCount,
                    destinationPath = destDir.absolutePath,
                    extractedPaths = createdFiles.map { it.absolutePath }
                )
            )
        } catch (ce: CancellationException) {
            cleanupPartialExtraction(createdFiles, createdDirs)
            throw ce
        } catch (t: Throwable) {
            cleanupPartialExtraction(createdFiles, createdDirs)
            Result.failure(mapArchiveException(t, archiveName))
        }
    }

    private fun extractZipToDirectory(
        file: File,
        destDir: File,
        destRootCanonical: String,
        selectedPaths: Set<String>?,
        password: String?,
        createdFiles: MutableList<File>,
        createdDirs: MutableList<File>,
        checkActive: () -> Unit,
        onProgress: (Float) -> Unit
    ): Pair<Int, Int> {
        val zip4jProbe = try {
            ZipFile(file)
        } catch (_: Exception) {
            null
        }
        val needsZip4j = !password.isNullOrEmpty() || (zip4jProbe?.isEncrypted == true)
        if (!needsZip4j) {
            // Prefer java.util.zip.ZipFile for random-access stability, exact entry sizes, and clean ZIP64 support
            val openedZipFile = try {
                JavaZipFile(file)
            } catch (_: Exception) {
                null
            }
            if (openedZipFile != null) {
                openedZipFile.use { zf ->
                    val entriesList = zf.entries().toList()
                    val totalBytes = entriesList.sumOf { if (it.isDirectory || it.size < 0L) 0L else it.size }.coerceAtLeast(1L)
                    val totalCount = entriesList.size.coerceAtLeast(1)
                    var processedBytes = 0L
                    var processedCount = 0
                    var filesCount = 0
                    var dirsCount = 0
                    for (entry in entriesList) {
                        checkActive()
                        val clean = entry.name.replace('\\', '/').trim('/')
                        if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                            val target = resolveSafeTarget(destDir, destRootCanonical, entry.name)
                            if (target != null) {
                                if (entry.isDirectory) {
                                    if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                                } else {
                                    target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                                    val existed = target.exists()
                                    zf.getInputStream(entry).use { input ->
                                        if (!existed) createdFiles.add(target)
                                        try {
                                            copyStreamToFile(input, target, checkActive) { chunk ->
                                                processedBytes += chunk
                                                if (totalBytes > 1L) {
                                                    onProgress((0.05f + 0.9f * (processedBytes.toFloat() / totalBytes)).coerceAtMost(0.95f))
                                                }
                                            }
                                        } catch (t: Throwable) {
                                            if (existed) runCatching { target.delete() }
                                            throw t
                                        }
                                    }
                                    filesCount++
                                }
                            }
                        }
                        processedCount++
                        if (totalBytes <= 1L) {
                            onProgress((0.05f + 0.9f * (processedCount.toFloat() / totalCount)).coerceAtMost(0.95f))
                        }
                    }
                    return filesCount to dirsCount
                }
            }

            // Fallback streaming via ZipInputStream with 8192 buffer and strict Zip Slip guard
            val totalEntriesHint = zip4jProbe?.fileHeaders?.size?.coerceAtLeast(1) ?: 1
            var filesCount = 0
            var dirsCount = 0
            var processed = 0
            ZipInputStream(BufferedInputStream(FileInputStream(file), BUFFER_SIZE)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    checkActive()
                    val clean = entry.name.replace('\\', '/').trim('/')
                    if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                        val target = resolveSafeTarget(destDir, destRootCanonical, entry.name)
                        if (target != null) {
                            if (entry.isDirectory) {
                                if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                            } else {
                                target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                                if (!target.exists()) createdFiles.add(target)
                                copyStreamToFile(zis, target, checkActive)
                                filesCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    processed++
                    onProgress((0.05f + 0.9f * (processed.toFloat() / totalEntriesHint)).coerceAtMost(0.95f))
                    entry = zis.nextEntry
                }
            }
            return filesCount to dirsCount
        }

        // Encrypted or password-supplied ZIP via zip4j streaming
        val zip = ZipFile(file)
        if (!password.isNullOrEmpty()) {
            zip.setPassword(password.toCharArray())
        } else if (zip.isEncrypted) {
            error("Este archivo ZIP está protegido con contraseña. Ábrelo e introduce la clave para extraerlo.")
        }
        val headers = zip.fileHeaders
        val total = headers.size.coerceAtLeast(1)
        var filesCount = 0
        var dirsCount = 0
        headers.forEachIndexed { idx, fh ->
            checkActive()
            val clean = fh.fileName.replace('\\', '/').trim('/')
            if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                val target = resolveSafeTarget(destDir, destRootCanonical, fh.fileName)
                if (target != null) {
                    if (fh.isDirectory) {
                        if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                    } else {
                        target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                        if (!target.exists()) createdFiles.add(target)
                        zip.getInputStream(fh).use { input ->
                            copyStreamToFile(input, target, checkActive)
                        }
                        filesCount++
                    }
                }
            }
            onProgress((0.05f + 0.9f * ((idx + 1).toFloat() / total)).coerceAtMost(0.95f))
        }
        return filesCount to dirsCount
    }

    private fun extractTarStreamToDirectory(
        input: InputStream,
        destDir: File,
        destRootCanonical: String,
        selectedPaths: Set<String>?,
        createdFiles: MutableList<File>,
        createdDirs: MutableList<File>,
        checkActive: () -> Unit,
        onProgress: (Float) -> Unit
    ): Pair<Int, Int> {
        var filesCount = 0
        var dirsCount = 0
        TarArchiveInputStream(input).use { tis ->
            var entry = tis.nextTarEntry
            while (entry != null) {
                checkActive()
                val clean = entry.name.replace('\\', '/').trim('/')
                if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                    val target = resolveSafeTarget(destDir, destRootCanonical, entry.name)
                    if (target != null) {
                        if (entry.isDirectory) {
                            if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                        } else {
                            target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                            if (!target.exists()) createdFiles.add(target)
                            copyStreamToFile(tis, target, checkActive)
                            filesCount++
                            onProgress((0.1f + filesCount * 0.08f).coerceAtMost(0.95f))
                        }
                    }
                }
                entry = tis.nextTarEntry
            }
        }
        return filesCount to dirsCount
    }

    private fun extractSevenZToDirectory(
        file: File,
        destDir: File,
        destRootCanonical: String,
        selectedPaths: Set<String>?,
        password: String?,
        createdFiles: MutableList<File>,
        createdDirs: MutableList<File>,
        checkActive: () -> Unit,
        onProgress: (Float) -> Unit
    ): Pair<Int, Int> {
        val sz = if (!password.isNullOrEmpty()) {
            SevenZFile(file, password.toCharArray())
        } else {
            SevenZFile(file)
        }
        var filesCount = 0
        var dirsCount = 0
        val buffer = ByteArray(BUFFER_SIZE)
        sz.use { archive ->
            var entry = archive.nextEntry
            while (entry != null) {
                checkActive()
                val clean = entry.name.replace('\\', '/').trim('/')
                if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                    val target = resolveSafeTarget(destDir, destRootCanonical, entry.name)
                    if (target != null) {
                        if (entry.isDirectory) {
                            if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                        } else {
                            target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                            if (!target.exists()) createdFiles.add(target)
                            FileOutputStream(target).use { fos ->
                                while (true) {
                                    checkActive()
                                    val r = archive.read(buffer)
                                    if (r <= 0) break
                                    fos.write(buffer, 0, r)
                                }
                                fos.flush()
                            }
                            filesCount++
                            onProgress((0.1f + filesCount * 0.08f).coerceAtMost(0.95f))
                        }
                    }
                }
                entry = archive.nextEntry
            }
        }
        return filesCount to dirsCount
    }

    private fun extractRarToDirectory(
        file: File,
        destDir: File,
        destRootCanonical: String,
        selectedPaths: Set<String>?,
        password: String?,
        createdFiles: MutableList<File>,
        createdDirs: MutableList<File>,
        checkActive: () -> Unit,
        onProgress: (Float) -> Unit
    ): Pair<Int, Int> {
        if (isRar5Header(file)) {
            error("El formato RAR5 no es compatible con este extractor en Android. Convierte a ZIP, 7Z, TAR o RAR4.")
        }
        val rarArchive = if (!password.isNullOrEmpty()) {
            Archive(file, password)
        } else {
            Archive(file)
        }
        var filesCount = 0
        var dirsCount = 0
        rarArchive.use { arch ->
            val headers = arch.fileHeaders
            if (headers.any { it.isEncrypted } && password.isNullOrEmpty()) {
                error("Este archivo RAR está protegido con contraseña. Ábrelo e introduce la clave para extraerlo.")
            }
            val total = headers.size.coerceAtLeast(1)
            headers.forEachIndexed { idx, fh ->
                checkActive()
                val clean = fh.fileName.replace('\\', '/').trim('/')
                if (clean.isNotEmpty() && isEntrySelected(clean, selectedPaths)) {
                    val target = resolveSafeTarget(destDir, destRootCanonical, fh.fileName)
                    if (target != null) {
                        if (fh.isDirectory) {
                            if (ensureDirWithTracking(target, createdDirs)) dirsCount++
                        } else {
                            target.parentFile?.let { ensureDirWithTracking(it, createdDirs) }
                            if (!target.exists()) createdFiles.add(target)
                            FileOutputStream(target).use { fos ->
                                arch.extractFile(fh, fos)
                                fos.flush()
                            }
                            filesCount++
                        }
                    }
                }
                onProgress((0.05f + 0.9f * ((idx + 1).toFloat() / total)).coerceAtMost(0.95f))
            }
        }
        return filesCount to dirsCount
    }

    private fun mapArchiveException(e: Throwable, archiveName: String): Throwable {
        if (e is SecurityException || e is CancellationException) return e
        val msg = e.localizedMessage ?: e.message ?: "error desconocido"
        return when {
            e is ZipException && (msg.contains("password", true) || msg.contains("wrong", true) || msg.contains("decrypt", true)) ->
                IllegalArgumentException("Contraseña incorrecta o archivo ZIP protegido ($msg).", e)
            e is RarException ->
                IllegalStateException("No se pudo extraer $archiveName (RAR4): $msg", e)
            msg.contains("password", true) || msg.contains("encrypted", true) ->
                IllegalArgumentException("El archivo está protegido con contraseña o la clave no coincide ($msg).", e)
            msg.contains("ENOSPC", true) || msg.contains("No space left", true) ->
                java.io.IOException("No hay espacio suficiente en el almacenamiento para extraer $archiveName.", e)
            else -> IllegalStateException("No se pudo procesar $archiveName: $msg", e)
        }
    }

    private fun inspectTarStream(input: InputStream): List<ArchiveEntryInfo> {
        val entries = mutableListOf<ArchiveEntryInfo>()
        TarArchiveInputStream(input).use { tis ->
            var entry = tis.nextTarEntry
            while (entry != null) {
                val clean = entry.name.replace('\\', '/').trim('/')
                if (clean.isNotBlank() && !clean.split('/').any { it == ".." }) {
                    entries.add(
                        ArchiveEntryInfo(
                            path = clean,
                            name = clean.substringAfterLast('/'),
                            isDirectory = entry.isDirectory,
                            sizeBytes = entry.size.coerceAtLeast(0L)
                        )
                    )
                }
                entry = tis.nextTarEntry
            }
        }
        return entries
    }

    suspend fun extractArchiveToMap(
        file: File,
        archiveName: String = file.name,
        selectedPaths: Set<String>? = null,
        password: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<List<Pair<String, ByteArray>>> = withContext(Dispatchers.IO) {
        runCatching {
            val lower = archiveName.lowercase()
            val results = mutableListOf<Pair<String, ByteArray>>()
            onProgress(0.1f)

            when {
                lower.endsWith(".zip") || lower.endsWith(".jar") -> {
                    val zip = ZipFile(file)
                    if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())
                    val headers = zip.fileHeaders.filter { !it.isDirectory }
                    val targets = if (selectedPaths.isNullOrEmpty()) {
                        headers
                    } else {
                        headers.filter { fh ->
                            val clean = fh.fileName.replace('\\', '/').trim('/')
                            clean in selectedPaths
                        }
                    }
                    targets.forEachIndexed { idx, fh ->
                        val clean = fh.fileName.replace('\\', '/').trim('/')
                        if (!clean.split('/').any { it == ".." }) {
                            zip.getInputStream(fh).use { input ->
                                results.add(clean to input.readBytes())
                            }
                        }
                        onProgress(0.15f + 0.85f * ((idx + 1).toFloat() / targets.size.coerceAtLeast(1)))
                    }
                }

                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    extractTarStream(
                        GzipCompressorInputStream(BufferedInputStream(FileInputStream(file))),
                        selectedPaths,
                        results,
                        onProgress
                    )
                }

                lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> {
                    extractTarStream(
                        BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file))),
                        selectedPaths,
                        results,
                        onProgress
                    )
                }

                lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                    extractTarStream(
                        XZCompressorInputStream(BufferedInputStream(FileInputStream(file))),
                        selectedPaths,
                        results,
                        onProgress
                    )
                }

                lower.endsWith(".tar") -> {
                    extractTarStream(
                        BufferedInputStream(FileInputStream(file)),
                        selectedPaths,
                        results,
                        onProgress
                    )
                }

                lower.endsWith(".gz") -> {
                    val outName = stripArchiveExtension(archiveName)
                    GzipCompressorInputStream(BufferedInputStream(FileInputStream(file))).use { gzis ->
                        results.add(outName to gzis.readBytes())
                    }
                    onProgress(1f)
                }

                lower.endsWith(".bz2") -> {
                    val outName = stripArchiveExtension(archiveName)
                    BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file))).use { bzis ->
                        results.add(outName to bzis.readBytes())
                    }
                    onProgress(1f)
                }

                lower.endsWith(".xz") -> {
                    val outName = stripArchiveExtension(archiveName)
                    XZCompressorInputStream(BufferedInputStream(FileInputStream(file))).use { xzis ->
                        results.add(outName to xzis.readBytes())
                    }
                    onProgress(1f)
                }

                lower.endsWith(".7z") -> {
                    val sz = if (!password.isNullOrEmpty()) {
                        SevenZFile(file, password.toCharArray())
                    } else {
                        SevenZFile(file)
                    }
                    sz.use { archive ->
                        var entry = archive.nextEntry
                        while (entry != null) {
                            val clean = entry.name.replace('\\', '/').trim('/')
                            if (!entry.isDirectory && !clean.split('/').any { it == ".." } &&
                                (selectedPaths.isNullOrEmpty() || clean in selectedPaths)
                            ) {
                                val out = ByteArrayOutputStream()
                                val buf = ByteArray(8192)
                                while (true) {
                                    val r = archive.read(buf)
                                    if (r <= 0) break
                                    out.write(buf, 0, r)
                                }
                                results.add(clean to out.toByteArray())
                            }
                            entry = archive.nextEntry
                        }
                    }
                    onProgress(1f)
                }

                else -> error("Este formato requiere un códec nativo externo para extracción completa.")
            }

            onProgress(1f)
            results
        }
    }

    private fun extractTarStream(
        input: InputStream,
        selectedPaths: Set<String>?,
        results: MutableList<Pair<String, ByteArray>>,
        onProgress: (Float) -> Unit
    ) {
        TarArchiveInputStream(input).use { tis ->
            var entry = tis.nextTarEntry
            var count = 0
            while (entry != null) {
                val clean = entry.name.replace('\\', '/').trim('/')
                if (!entry.isDirectory && clean.isNotBlank() && !clean.split('/').any { it == ".." } &&
                    (selectedPaths.isNullOrEmpty() || clean in selectedPaths)
                ) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val r = tis.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                    }
                    results.add(clean to out.toByteArray())
                    count++
                    onProgress((0.2f + count * 0.1f).coerceAtMost(0.95f))
                }
                entry = tis.nextTarEntry
            }
        }
    }

    suspend fun createZipFromStreams(
        namedFiles: List<Pair<String, File>>,
        outputZipFile: File,
        level: ZipCompressionLevel = ZipCompressionLevel.NORMAL,
        password: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (outputZipFile.exists()) outputZipFile.delete()
            val zip = if (!password.isNullOrBlank()) {
                ZipFile(outputZipFile, password.toCharArray())
            } else {
                ZipFile(outputZipFile)
            }
            val z4jLevel = when (level) {
                ZipCompressionLevel.FAST -> CompressionLevel.FAST
                ZipCompressionLevel.NORMAL -> CompressionLevel.NORMAL
                ZipCompressionLevel.MAXIMUM -> CompressionLevel.MAXIMUM
            }

            namedFiles.forEachIndexed { idx, (entryName, diskFile) ->
                if (diskFile.exists()) {
                    val params = ZipParameters().apply {
                        compressionLevel = z4jLevel
                        fileNameInZip = entryName
                        if (!password.isNullOrBlank()) {
                            isEncryptFiles = true
                            encryptionMethod = EncryptionMethod.AES
                            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        }
                    }
                    FileInputStream(diskFile).use { fis ->
                        zip.addStream(fis, params)
                    }
                }
                onProgress(((idx + 1).toFloat() / namedFiles.size.coerceAtLeast(1)))
            }
            outputZipFile
        }
    }
}
