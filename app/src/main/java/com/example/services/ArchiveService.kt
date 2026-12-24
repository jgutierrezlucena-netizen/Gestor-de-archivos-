package com.example.services

import com.example.data.model.ArchiveEntryInfo
import com.example.data.model.ArchiveInspectionResult
import com.example.data.model.ZipCompressionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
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

object ArchiveService {
    private val supportedExtensions = listOf(
        ".tar.gz", ".tgz", ".zip", ".rar", ".7z", ".tar",
        ".gz", ".bz2", ".xz", ".iso", ".jar", ".apk"
    )

    fun isArchiveFilename(name: String): Boolean {
        val lower = name.lowercase()
        return supportedExtensions.any { lower.endsWith(it) }
    }

    fun detectArchiveFormatLabel(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".tar.gz") -> "TAR.GZ"
            lower.endsWith(".tgz") -> "TGZ"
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

    suspend fun inspectArchive(
        file: File,
        archiveName: String = file.name,
        password: String? = null
    ): Result<ArchiveInspectionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val lower = archiveName.lowercase()
            val fmt = detectArchiveFormatLabel(archiveName)
            when {
                lower.endsWith(".zip") || lower.endsWith(".jar") || lower.endsWith(".apk") -> {
                    val zip = ZipFile(file)
                    if (!password.isNullOrEmpty()) zip.setPassword(password.toCharArray())
                    val headers = zip.fileHeaders
                    val entries = headers.map { fh ->
                        ArchiveEntryInfo(
                            path = fh.fileName.trimEnd('/'),
                            name = fh.fileName.trimEnd('/').substringAfterLast('/'),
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

                lower.endsWith(".tar") -> {
                    val entries = inspectTarStream(BufferedInputStream(FileInputStream(file)))
                    ArchiveInspectionResult(formatLabel = fmt, entries = entries, isPasswordProtected = false)
                }

                lower.endsWith(".gz") -> {
                    val innerName = archiveName.removeSuffix(".gz").removeSuffix(".GZ").ifBlank { "archivo" }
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
                    val innerName = archiveName.removeSuffix(".bz2").removeSuffix(".BZ2").ifBlank { "archivo" }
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
                    val innerName = archiveName.removeSuffix(".xz").removeSuffix(".XZ").ifBlank { "archivo" }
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
                            entries.add(
                                ArchiveEntryInfo(
                                    path = entry.name.trimEnd('/'),
                                    name = entry.name.trimEnd('/').substringAfterLast('/'),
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

                lower.endsWith(".rar") || lower.endsWith(".iso") -> {
                    val head = ByteArray(16).also { buf ->
                        FileInputStream(file).use { it.read(buf) }
                    }
                    val headerText = String(head, Charsets.US_ASCII)
                    val note = if (lower.endsWith(".rar")) {
                        "Archivo $fmt detectado (${if (headerText.startsWith("Rar!")) "cabecera RAR válida" else "contenedor binario"}). La extracción de RAR5/sólidos requiere el códec nativo en Android."
                    } else {
                        "Imagen de disco ISO detectada. Lista para inspección básica y exportación."
                    }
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
                        note = note
                    )
                }

                else -> error("Formato comprimido no soportado: $archiveName")
            }
        }
    }

    private fun inspectTarStream(input: InputStream): List<ArchiveEntryInfo> {
        val entries = mutableListOf<ArchiveEntryInfo>()
        TarArchiveInputStream(input).use { tis ->
            var entry = tis.nextTarEntry
            while (entry != null) {
                val clean = entry.name.replace('\\', '/').trim('/')
                if (clean.isNotBlank() && !clean.contains("..")) {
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
                lower.endsWith(".zip") || lower.endsWith(".jar") || lower.endsWith(".apk") -> {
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
                        if (!clean.contains("..")) {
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

                lower.endsWith(".tar") -> {
                    extractTarStream(
                        BufferedInputStream(FileInputStream(file)),
                        selectedPaths,
                        results,
                        onProgress
                    )
                }

                lower.endsWith(".gz") -> {
                    val outName = archiveName.removeSuffix(".gz").removeSuffix(".GZ").ifBlank { "archivo" }
                    GzipCompressorInputStream(BufferedInputStream(FileInputStream(file))).use { gzis ->
                        results.add(outName to gzis.readBytes())
                    }
                    onProgress(1f)
                }

                lower.endsWith(".bz2") -> {
                    val outName = archiveName.removeSuffix(".bz2").removeSuffix(".BZ2").ifBlank { "archivo" }
                    BZip2CompressorInputStream(BufferedInputStream(FileInputStream(file))).use { bzis ->
                        results.add(outName to bzis.readBytes())
                    }
                    onProgress(1f)
                }

                lower.endsWith(".xz") -> {
                    val outName = archiveName.removeSuffix(".xz").removeSuffix(".XZ").ifBlank { "archivo" }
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
                            if (!entry.isDirectory && !clean.contains("..") &&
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
                if (!entry.isDirectory && clean.isNotBlank() && !clean.contains("..") &&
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
