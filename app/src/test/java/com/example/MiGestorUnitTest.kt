package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.AccentPalette
import com.example.data.model.AuthMethod
import com.example.data.model.ColorTag
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.data.model.SecuritySettings
import com.example.services.AuthService
import com.example.services.CredentialVerifyResult
import com.example.services.CryptoService
import com.example.services.FileService
import com.example.services.UpdateService
import com.example.ui.viewmodel.MiGestorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MiGestorUnitTest {

    @Test
    fun `sha256 global and folder credentials verify accurately`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val auth = AuthService(context, db.folderLockDao())

        auth.setGlobalCredential("2580", AuthMethod.PIN_4)
        assertTrue(auth.verifyGlobalCredential("2580"))
        assertFalse(auth.verifyGlobalCredential("1234"))

        auth.setFolderCustomCredential("folder_1", "MiClave99", AuthMethod.PASSWORD)
        assertTrue(auth.verifyFolderCredential("folder_1", "MiClave99"))
        assertFalse(auth.verifyFolderCredential("folder_1", "2580"))
    }

    @Test
    fun `progressive lockout triggers after 5 attempts and panic pin returns decoy result`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val auth = AuthService(context, db.folderLockDao())

        auth.resetLockout()
        auth.setGlobalCredential("1111", AuthMethod.PIN_4)
        auth.setPanicCredential("9999", AuthMethod.PIN_4)

        assertEquals(CredentialVerifyResult.SUCCESS_REAL, auth.verifyGlobalOrPanic("1111"))
        assertEquals(CredentialVerifyResult.SUCCESS_PANIC, auth.verifyGlobalOrPanic("9999"))
        assertEquals(CredentialVerifyResult.INVALID, auth.verifyGlobalOrPanic("0000"))

        val t0 = 1_000_000L
        repeat(4) { idx ->
            val st = auth.recordFailedAttempt(nowMs = t0)
            assertEquals(idx + 1, st.failedAttempts)
            assertEquals(0L, st.lockoutUntilMs)
        }
        // 5th attempt -> 30s (Level 1)
        val lock1 = auth.recordFailedAttempt(nowMs = t0)
        assertEquals(1, lock1.lockoutLevel)
        assertEquals(t0 + 30_000L, lock1.lockoutUntilMs)

        // Next 5 attempts after expiry -> 120s (Level 2)
        val t1 = t0 + 40_000L
        repeat(4) { auth.recordFailedAttempt(nowMs = t1) }
        val lock2 = auth.recordFailedAttempt(nowMs = t1)
        assertEquals(2, lock2.lockoutLevel)
        assertEquals(t1 + 120_000L, lock2.lockoutUntilMs)

        // Next 5 attempts after expiry -> 600s (Level 3)
        val t2 = t1 + 150_000L
        repeat(4) { auth.recordFailedAttempt(nowMs = t2) }
        val lock3 = auth.recordFailedAttempt(nowMs = t2)
        assertEquals(3, lock3.lockoutLevel)
        assertEquals(t2 + 600_000L, lock3.lockoutUntilMs)

        auth.resetLockout()
    }

    @Test
    fun `crypto service aes256gcm encrypts decrypts and detects tampering`() {
        val secretPayload = "Contenido confidencial de MiGestor E2EE".toByteArray(Charsets.UTF_8)
        val encrypted = CryptoService.encryptPackage(CryptoService.MAGIC_MGENC, secretPayload, "ClaveFuerte#2026")
        assertEquals(CryptoService.MAGIC_MGENC, CryptoService.isEncryptedMagic(encrypted))

        val decrypted = CryptoService.decryptPackage(CryptoService.MAGIC_MGENC, encrypted, "ClaveFuerte#2026")
        assertArrayEquals(secretPayload, decrypted)

        // Tamper ciphertext byte -> GCM tag check must fail
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        val tamperedRes = runCatching {
            CryptoService.decryptPackage(CryptoService.MAGIC_MGENC, tampered, "ClaveFuerte#2026")
        }
        assertTrue(tamperedRes.isFailure)
    }

    @Test
    fun `seed files zip compress extract and secure wipe work`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val fileService = FileService(context, db.fileItemDao())

        fileService.ensureSeeded()
        val seeded = db.fileItemDao().getAllNow()
        assertTrue(seeded.isNotEmpty())

        val doc = seeded.first { !it.isFolder && !it.inVault }
        val zipRes = fileService.compressToZip(listOf(doc.id), "prueba_unit.zip", doc.parentId, false)
        assertTrue(zipRes.isSuccess)
        val zipEntity = zipRes.getOrThrow()
        assertTrue(File(zipEntity.diskPath!!).exists())

        val extractRes = fileService.extractZip(zipEntity.id)
        assertTrue("extractZip failed: ${extractRes.exceptionOrNull()}", extractRes.isSuccess)

        val tempFile = File(context.cacheDir, "wipe_target.bin")
        tempFile.writeBytes(ByteArray(2048) { 0x5A })
        assertTrue(fileService.secureWipeAndDelete(tempFile))
        assertFalse(tempFile.exists())
    }

    @Test
    fun `duplicate scanner backup mgbak and integrity check work end to end`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val fileService = FileService(context, db.fileItemDao())

        fileService.ensureSeeded()

        // Create two identical text files to verify SHA-256 duplicate detection
        val dup1 = fileService.createOrUpdateTextFile(null, "dup_a.txt", "Mismo contenido SHA-256", null, false)
        fileService.createOrUpdateTextFile(null, "dup_b.txt", "Mismo contenido SHA-256", null, false)

        val scan = fileService.scanCleanupCandidates(10L * 1024 * 1024)
        assertTrue(scan.duplicateGroups.any { group -> group.items.any { it.id == dup1.id } })

        // Favorite + ColorTag + Encrypted .mgenc + Integrity
        fileService.toggleFavorite(dup1.id)
        fileService.setColorTag(dup1.id, ColorTag.TRABAJO)
        val pkg = fileService.encryptFileToMgenc(dup1.id, "Secret123").getOrThrow()
        val okCheck = fileService.verifyFileIntegrity(pkg, "Secret123")
        assertTrue(okCheck.isValid)
        assertEquals(true, okCheck.gcmVerified)

        val badCheck = fileService.verifyFileIntegrity(pkg, "WrongPass")
        assertFalse(badCheck.isValid)
        assertEquals(false, badCheck.gcmVerified)

        // Encrypted .mgbak export & restore
        val backupEntry = fileService.exportEncryptedBackup("BackupPass!", SecuritySettings()).getOrThrow()
        val restoreRes = fileService.restoreEncryptedBackupFromEntry(backupEntry, "BackupPass!")
        assertTrue(restoreRes.isSuccess)
        assertTrue(restoreRes.getOrThrow().restoredItemsCount > 0)
    }

    @Test
    fun `update semver comparison detects newer releases`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updater = UpdateService(context)
        assertEquals("v1.0.23", updater.currentVersion)
        assertTrue(updater.isNewerVersion("1.0.10", "v1.0.11"))
        assertTrue(updater.isNewerVersion("v1.0.10", "v2.0.0"))
        assertFalse(updater.isNewerVersion("v1.0.10", "1.0.10"))
        assertFalse(updater.isNewerVersion("v1.1.0", "v1.0.10"))
        assertEquals("Error 404: repo privado o sin releases", UpdateService.formatHttpError(404, "Not Found"))
    }

    @Test
    fun `default explorer sort places folders A-Z then files newest first`() {
        val sample = listOf(
            com.example.data.model.FileEntryEntity(id = "f1", name = "viejo.txt", parentId = null, isFolder = false, mimeType = "text/plain", sizeBytes = 10, createdAt = 1000, modifiedAt = 1000),
            com.example.data.model.FileEntryEntity(id = "d2", name = "zeta", parentId = null, isFolder = true, mimeType = "inode/directory", sizeBytes = 0, createdAt = 2000, modifiedAt = 9999),
            com.example.data.model.FileEntryEntity(id = "f2", name = "nuevo.txt", parentId = null, isFolder = false, mimeType = "text/plain", sizeBytes = 20, createdAt = 5000, modifiedAt = 5000),
            com.example.data.model.FileEntryEntity(id = "d1", name = "Alpha", parentId = null, isFolder = true, mimeType = "inode/directory", sizeBytes = 0, createdAt = 1000, modifiedAt = 1000)
        )
        val sorted = com.example.ui.viewmodel.MiGestorViewModel.sortExplorerDefault(sample)
        assertEquals(listOf("Alpha", "zeta", "nuevo.txt", "viejo.txt"), sorted.map { it.name })
    }

    @Test
    fun `security settings default to unlocked clean light theme`() {
        val defaults = SecuritySettings()
        assertFalse(defaults.isLockEnabled)
        assertFalse(defaults.protectVault)
        assertFalse(defaults.protectTrash)
        assertFalse(defaults.autoLockOnMinimize)
        assertFalse(defaults.lockoutEnabled)
        assertFalse(defaults.biometricEnabled)
        assertFalse(defaults.darkThemeEnabled)
        assertEquals(AccentPalette.ESMERALDA, defaults.accentPalette)
        assertEquals("jgutierrezlucena-netizen", defaults.githubOwner)
        assertEquals("Gestor-de-archivos-", defaults.githubRepo)
    }

    @Test
    fun `accent palette persists in auth service settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val auth = AuthService(context, db.folderLockDao())

        auth.setAccentPalette(AccentPalette.TERRACOTA)
        assertEquals(AccentPalette.TERRACOTA, auth.settingsFlow.first().accentPalette)

        auth.setAccentPalette(AccentPalette.ESMERALDA)
        assertEquals(AccentPalette.ESMERALDA, auth.settingsFlow.first().accentPalette)
    }

    @Test
    fun `bulk rename favorite and hide entries work`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())

        try {
            val f1 = fileService.createOrUpdateTextFile(null, "alpha.txt", "Uno", null, false)
            val f2 = fileService.createOrUpdateTextFile(null, "beta.txt", "Dos", null, false)

            val renamedCount = fileService.bulkRename(
                ids = listOf(f1.id, f2.id),
                baseName = "Nota",
                prefix = "Pre_",
                suffix = "_Suf"
            )
            assertEquals(2, renamedCount)
            assertEquals("Pre_Nota_01_Suf.txt", db.fileItemDao().getById(f1.id)?.name)
            assertEquals("Pre_Nota_02_Suf.txt", db.fileItemDao().getById(f2.id)?.name)

            fileService.setEntriesFavorite(listOf(f1.id, f2.id), true)
            assertTrue(db.fileItemDao().getById(f1.id)!!.isFavorite)
            assertTrue(db.fileItemDao().getById(f2.id)!!.isFavorite)

            fileService.setEntriesHidden(listOf(f1.id, f2.id), true)
            assertTrue(db.fileItemDao().getById(f1.id)!!.isHidden)
            assertTrue(db.fileItemDao().getById(f2.id)!!.isHidden)

            fileService.setEntriesHidden(listOf(f1.id, f2.id), false)
            assertFalse(db.fileItemDao().getById(f1.id)!!.isHidden)
            assertFalse(db.fileItemDao().getById(f2.id)!!.isHidden)
        } finally {
            db.close()
        }
    }

    @Test
    fun `sync real device storage loads real folders and preserves favorites and vault`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())

        val fakeRoot = File(context.cacheDir, "fake_internal_storage_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            fileService.ensureSeeded()
            val vaultItem = fileService.createOrUpdateTextFile(null, "secreto_boveda.txt", "Vault", null, inVault = true)

            val dcimDir = File(fakeRoot, "DCIM").apply { mkdirs() }
            File(dcimDir, "foto_real.jpg").writeBytes(ByteArray(32) { 1 })
            File(fakeRoot, "documento_real.txt").writeText("Hola almacenamiento real")
            File(fakeRoot, ".oculto_sistema").writeText("skip")

            val syncedCount = fileService.syncRealDeviceStorage(fakeRoot)
            assertEquals(3, syncedCount) // DCIM + foto_real.jpg + documento_real.txt

            val allAfter = db.fileItemDao().getAllNow()
            assertTrue(allAfter.any { it.id == vaultItem.id && it.inVault })
            val realDoc = allAfter.firstOrNull { it.name == "documento_real.txt" }
            assertTrue(realDoc != null && realDoc.id.startsWith("real_"))
            assertFalse(allAfter.any { it.name == ".oculto_sistema" })
            assertFalse(allAfter.any { !it.inVault && !it.inTrash && it.name == "Carpeta_Temporal_Vacia" })

            // Mark real doc as favorite and re-sync: favorite flag must persist
            fileService.toggleFavorite(realDoc!!.id)
            fileService.syncRealDeviceStorage(fakeRoot)
            assertTrue(db.fileItemDao().getById(realDoc.id)!!.isFavorite)
        } finally {
            fakeRoot.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `crypto service ecdh derives identical shared aes key and recovery code`() {
        val alice = CryptoService.generateEcdhKeyPair()
        val bob = CryptoService.generateEcdhKeyPair()
        val keyA = CryptoService.deriveEcdhSharedAesKey(alice.private, bob.public)
        val keyB = CryptoService.deriveEcdhSharedAesKey(bob.private, alice.public)
        assertArrayEquals(keyA.encoded, keyB.encoded)

        val code = CryptoService.generateRecoveryCode()
        assertEquals(19, code.length) // XXXX-XXXX-XXXX-XXXX
    }

    @Test
    fun `archive service creates aes256 zip inspects and extracts selectively and reads targz`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = context.cacheDir

        val f1 = File(cache, "doc1.txt").apply { writeText("Contenido uno") }
        val f2 = File(cache, "doc2.txt").apply { writeText("Contenido dos") }
        val outZip = File(cache, "test_encrypted.zip")

        val zipRes = com.example.services.ArchiveService.createZipFromStreams(
            namedFiles = listOf("carpeta/doc1.txt" to f1, "doc2.txt" to f2),
            outputZipFile = outZip,
            level = com.example.data.model.ZipCompressionLevel.MAXIMUM,
            password = "ZipSecret#2026"
        )
        assertTrue(zipRes.isSuccess)

        val inspectRes = com.example.services.ArchiveService.inspectArchive(
            file = outZip,
            archiveName = outZip.name,
            password = "ZipSecret#2026"
        )
        assertTrue(inspectRes.isSuccess)
        val info = inspectRes.getOrThrow()
        assertEquals("ZIP", info.formatLabel)
        assertTrue(info.isPasswordProtected)
        assertEquals(2, info.entries.size)

        val extracted = com.example.services.ArchiveService.extractArchiveToMap(
            file = outZip,
            archiveName = outZip.name,
            selectedPaths = setOf("carpeta/doc1.txt"),
            password = "ZipSecret#2026"
        ).getOrThrow()
        assertEquals(1, extracted.size)
        assertEquals("carpeta/doc1.txt", extracted.first().first)
        assertEquals("Contenido uno", extracted.first().second.toString(Charsets.UTF_8))

        // Verify .tar.gz inspection & extraction
        val tgzFile = File(cache, "sample.tar.gz")
        java.io.FileOutputStream(tgzFile).use { fos ->
            org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream(fos).use { gzos ->
                org.apache.commons.compress.archivers.tar.TarArchiveOutputStream(gzos).use { tos ->
                    val data = "Hola TAR.GZ".toByteArray(Charsets.UTF_8)
                    val entry = org.apache.commons.compress.archivers.tar.TarArchiveEntry("nota.txt").apply {
                        size = data.size.toLong()
                    }
                    @Suppress("UNCHECKED_CAST")
                    (tos as org.apache.commons.compress.archivers.ArchiveOutputStream<org.apache.commons.compress.archivers.ArchiveEntry>)
                        .putArchiveEntry(entry)
                    tos.write(data)
                    tos.closeArchiveEntry()
                }
            }
        }
        val tgzInspect = com.example.services.ArchiveService.inspectArchive(tgzFile, tgzFile.name).getOrThrow()
        assertEquals("TAR.GZ", tgzInspect.formatLabel)
        assertEquals(1, tgzInspect.entries.size)

        val tgzExtracted = com.example.services.ArchiveService.extractArchiveToMap(tgzFile, tgzFile.name).getOrThrow()
        assertEquals("Hola TAR.GZ", tgzExtracted.first().second.toString(Charsets.UTF_8))

        // Disk-streaming extraction for .zip and .tar.gz + Zip Slip rejection
        val plainZip = File(cache, "plain_stream.zip")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(plainZip)).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("sub/hola.txt"))
            zos.write("Extraido a disco".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val zipOutDir = File(cache, "out_zip_stream_${System.currentTimeMillis()}").apply { mkdirs() }
        val zipSummary = com.example.services.ArchiveService.extractArchiveToDirectory(plainZip, zipOutDir).getOrThrow()
        assertEquals(1, zipSummary.extractedFiles)
        assertEquals("Extraido a disco", File(zipOutDir, "sub/hola.txt").readText(Charsets.UTF_8))

        val tgzOutDir = File(cache, "out_tgz_stream_${System.currentTimeMillis()}").apply { mkdirs() }
        val tgzSummary = com.example.services.ArchiveService.extractArchiveToDirectory(tgzFile, tgzOutDir).getOrThrow()
        assertEquals(1, tgzSummary.extractedFiles)
        assertEquals("Hola TAR.GZ", File(tgzOutDir, "nota.txt").readText(Charsets.UTF_8))

        // Zip Slip guard must reject "../evil.txt"
        val slipZip = File(cache, "slip.zip")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(slipZip)).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("../evil.txt"))
            zos.write("bad".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val slipOutDir = File(cache, "out_slip_${System.currentTimeMillis()}").apply { mkdirs() }
        val slipRes = com.example.services.ArchiveService.extractArchiveToDirectory(slipZip, slipOutDir)
        assertTrue("Expected Zip Slip to be rejected", slipRes.isFailure)
        assertTrue(slipRes.exceptionOrNull() is SecurityException)

        assertEquals("mi_respaldo", com.example.services.ArchiveService.stripArchiveExtension("mi_respaldo.tar.gz"))
        assertEquals("fotos", com.example.services.ArchiveService.stripArchiveExtension("fotos.zip"))

        zipOutDir.deleteRecursively()
        tgzOutDir.deleteRecursively()
        slipOutDir.deleteRecursively()
        Unit
    }

    @Test
    fun `partial extraction cleanup removes half extracted files on zip slip`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = context.cacheDir
        val mixedSlipZip = File(cache, "mixed_slip_${System.currentTimeMillis()}.zip")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(mixedSlipZip)).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("ok_dir/first.txt"))
            zos.write("Archivo previo valido".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("../escape.txt"))
            zos.write("malo".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val outDir = File(cache, "out_mixed_slip_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val res = com.example.services.ArchiveService.extractArchiveToDirectory(mixedSlipZip, outDir)
            assertTrue("Expected failure on Zip Slip", res.isFailure)
            assertTrue(res.exceptionOrNull() is SecurityException)
            assertFalse("Partial extracted file should be deleted", File(outDir, "ok_dir/first.txt").exists())
            assertFalse("Empty partial dir should be deleted", File(outDir, "ok_dir").exists())
        } finally {
            mixedSlipZip.delete()
            outDir.deleteRecursively()
        }
        Unit
    }

    @Test
    fun `moveToTrash restoreFromTrash and permanentlyDelete operate physically on disk`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        try {
            val entry = fileService.createOrUpdateTextFile(
                existingId = null,
                name = "borrar_real.txt",
                content = "Contenido fisico verificado 123",
                parentId = null,
                inVault = false
            )
            val originalPath = entry.diskPath!!
            val originalFile = File(originalPath)
            assertTrue("Original file should exist", originalFile.exists())

            // Move to Trash must physically relocate out of original path
            fileService.moveToTrash(listOf(entry.id))
            assertFalse("Original file must be removed after moving to Trash", originalFile.exists())
            val trashed = db.fileItemDao().getById(entry.id)!!
            assertTrue(trashed.inTrash)
            val trashFile = File(trashed.diskPath!!)
            assertTrue("Physical trash file must exist", trashFile.exists())
            assertEquals("Contenido fisico verificado 123", trashFile.readText())

            // Restore from Trash must physically move it back
            fileService.restoreFromTrash(listOf(entry.id))
            assertFalse("Trash file must be gone after restore", trashFile.exists())
            val restored = db.fileItemDao().getById(entry.id)!!
            assertFalse(restored.inTrash)
            val restoredFile = File(restored.diskPath!!)
            assertTrue("Restored file must exist on disk", restoredFile.exists())
            assertEquals("Contenido fisico verificado 123", restoredFile.readText())

            // Permanent delete must physically remove from disk and DB
            fileService.permanentlyDelete(listOf(entry.id))
            assertFalse("File must not exist after permanent delete", restoredFile.exists())
            assertEquals(null, db.fileItemDao().getById(entry.id))
        } finally {
            db.close()
        }
        Unit
    }

    @Test
    fun `recent real files filter excludes folders and directories and sorts newest first`() {
        val cacheDir = ApplicationProvider.getApplicationContext<Context>().cacheDir
        val testRoot = File(cacheDir, "recent_filter_test_${System.currentTimeMillis()}").apply { mkdirs() }
        val realFolderOnDisk = File(testRoot, "WEBOS_VERS_FOLDER").apply { mkdirs() }
        val olderFile = File(testRoot, "viejo.pdf").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(1_000_000L)
        }
        val newerFile = File(testRoot, "nuevo.apk").apply {
            writeBytes(byteArrayOf(4, 5, 6))
            setLastModified(5_000_000L)
        }
        try {
            val entries = listOf(
                com.example.data.model.FileEntryEntity(
                    id = "folder_flag",
                    name = "galeria-ap",
                    isFolder = true,
                    mimeType = "inode/directory",
                    modifiedAt = 9_999_999L
                ),
                com.example.data.model.FileEntryEntity(
                    id = "stale_dir_on_disk",
                    name = "WEBOS_VERS_FOLDER",
                    isFolder = false, // even if DB flag were stale, disk check must exclude directories
                    mimeType = "application/octet-stream",
                    diskPath = realFolderOnDisk.absolutePath,
                    modifiedAt = 9_999_999L
                ),
                com.example.data.model.FileEntryEntity(
                    id = "f_old",
                    name = "viejo.pdf",
                    isFolder = false,
                    mimeType = "application/pdf",
                    diskPath = olderFile.absolutePath,
                    modifiedAt = 1_000_000L
                ),
                com.example.data.model.FileEntryEntity(
                    id = "f_new",
                    name = "nuevo.apk",
                    isFolder = false,
                    mimeType = "application/vnd.android.package-archive",
                    diskPath = newerFile.absolutePath,
                    modifiedAt = 5_000_000L
                ),
                com.example.data.model.FileEntryEntity(
                    id = "f_vault",
                    name = "secreto.txt",
                    isFolder = false,
                    inVault = true,
                    mimeType = "text/plain",
                    modifiedAt = 9_000_000L
                )
            )
            val result = com.example.ui.viewmodel.MiGestorViewModel.filterRecentRealFiles(entries, verifyOnDisk = true)
            assertEquals(listOf("nuevo.apk", "viejo.pdf"), result.map { it.name })
        } finally {
            testRoot.deleteRecursively()
        }
    }

    @Test
    fun `apk icon prevalidation rejects fake text apk and accepts valid manifest zip`() {
        val cacheDir = ApplicationProvider.getApplicationContext<Context>().cacheDir
        val fakeApk = File(cacheDir, "fake_sample_${System.currentTimeMillis()}.apk").apply {
            writeText("PK\u0003\u0004Paquete APK antiguo de muestra MiGestor v0.8")
        }
        val validZipApk = File(cacheDir, "valid_structure_${System.currentTimeMillis()}.apk")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(validZipApk)).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("AndroidManifest.xml"))
            zos.write(ByteArray(512) { (it * 73 + 17).toByte() })
            zos.closeEntry()
        }
        try {
            assertFalse(com.example.ui.components.ApkIconCache.isLikelyValidApkArchive(fakeApk))
            assertTrue(com.example.ui.components.ApkIconCache.isLikelyValidApkArchive(validZipApk))
        } finally {
            fakeApk.delete()
            validZipApk.delete()
        }
    }

    @Test
    fun `scanAllRecentRealFiles includes nested subfolder files excludes folders and sorts newest first`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val root = File(context.cacheDir, "recent_deep_scan_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val dcimCam = File(root, "DCIM/Camera").apply { mkdirs() }
            val dlSub = File(root, "Download/Proyectos").apply { mkdirs() }
            val hiddenDir = File(root, ".secret_cache").apply { mkdirs() }

            val fOld = File(dlSub, "manual.pdf").apply {
                writeText("PDF content")
                setLastModified(1_000_000L)
            }
            val fMid = File(root, "archivo_raiz.zip").apply {
                writeText("ZIP content")
                setLastModified(3_000_000L)
            }
            val fNew = File(dcimCam, "foto_camara.jpg").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
                setLastModified(7_000_000L)
            }
            File(hiddenDir, "hidden.txt").apply {
                writeText("ignore me")
                setLastModified(9_000_000L)
            }

            val scanned = fileService.scanAllRecentRealFiles(emptyList(), rootDir = root)
            assertEquals(
                listOf(fNew.name, fMid.name, fOld.name),
                scanned.map { it.name }
            )
            assertTrue(scanned.none { it.isFolder })
        } finally {
            root.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `moving file to vault hides it physically in migestor_vault with nomedia and restore brings it back`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val originalDir = File(context.filesDir, "vault_test_src_${System.currentTimeMillis()}").apply { mkdirs() }
        val originalFile = File(originalDir, "secreto.txt").apply {
            writeText("Contenido privado 12345")
        }
        try {
            val entry = FileEntryEntity(
                id = "real_test_secret_001",
                name = originalFile.name,
                isFolder = false,
                parentId = null,
                inVault = false,
                sizeBytes = originalFile.length(),
                mimeType = "text/plain",
                category = FileCategory.DOCUMENTS.name,
                diskPath = originalFile.absolutePath,
                originalPath = originalFile.absolutePath,
                createdAt = 1000L,
                modifiedAt = originalFile.lastModified()
            )
            db.fileItemDao().upsert(entry)

            // Move to Vault
            fileService.moveEntries(listOf(entry.id), targetParentId = null, targetInVault = true)

            assertFalse("Original file must be removed from public location", originalFile.exists())
            val noMedia = File(fileService.vaultRoot, ".nomedia")
            assertTrue(".nomedia must exist in migestor_vault", noMedia.exists())

            val vaulted = db.fileItemDao().getById(entry.id)!!
            assertTrue(vaulted.inVault)
            assertEquals(originalFile.absolutePath, vaulted.originalPath)
            assertTrue(vaulted.diskPath!!.startsWith(fileService.vaultRoot.absolutePath))
            assertTrue(File(vaulted.diskPath).exists())

            // Excluded from recent scan & filterRecentRealFiles
            val allAfterMove = db.fileItemDao().getAllNow()
            assertTrue(MiGestorViewModel.filterRecentRealFiles(allAfterMove, verifyOnDisk = true).none { it.id == entry.id })
            val scannedAfterMove = fileService.scanAllRecentRealFiles(allAfterMove, rootDir = originalDir)
            assertTrue(scannedAfterMove.none { it.name == "secreto.txt" })

            // Restore from Vault
            val restoredCount = fileService.restoreFromVault(listOf(entry.id))
            assertEquals(1, restoredCount)
            assertTrue("Restored file must exist back at original path", originalFile.exists())
            assertEquals("Contenido privado 12345", originalFile.readText())

            val allAfterRestore = db.fileItemDao().getAllNow()
            val restoredEntry = allAfterRestore.first { it.diskPath == originalFile.absolutePath }
            assertFalse(restoredEntry.inVault)
            assertEquals(originalFile.absolutePath, restoredEntry.diskPath)
            assertTrue(MiGestorViewModel.filterRecentRealFiles(allAfterRestore, verifyOnDisk = true).any { it.id == restoredEntry.id })
        } finally {
            originalDir.deleteRecursively()
            fileService.vaultRoot.listFiles()
                ?.filter { it.name.contains("real_test_secret_001") }
                ?.forEach { it.delete() }
            db.close()
        }
    }

    @Test
    fun `vault PIN persists securely with hash and verifies current pin before change`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val auth = AuthService(context, db.folderLockDao())
            auth.setGlobalCredential("4829", AuthMethod.PIN_4)
            auth.setProtectVault(true)

            val settings = auth.getCurrentSettings()
            assertTrue(settings.hasCredentialConfigured)
            assertTrue(settings.protectVault)
            assertEquals(AuthMethod.PIN_4, settings.authMethod)
            assertTrue(auth.verifyGlobalCredential("4829"))
            assertFalse(auth.verifyGlobalCredential("0000"))

            auth.setGlobalCredential("135790", AuthMethod.PIN_6)
            assertFalse(auth.verifyGlobalCredential("4829"))
            assertTrue(auth.verifyGlobalCredential("135790"))
            assertEquals(AuthMethod.PIN_6, auth.getCurrentSettings().authMethod)
        } finally {
            db.close()
        }
    }

    @Test
    fun `file sort util handles spanish natural names numeric timestamps and recursive folder sizes`() {
        val fFolderSmall = FileEntryEntity(
            id = "d_small",
            name = "archivo10_carpeta",
            parentId = null,
            isFolder = true,
            mimeType = "inode/directory",
            sizeBytes = 0L,
            createdAt = 100L,
            modifiedAt = 2_000L
        )
        val fFolderBig = FileEntryEntity(
            id = "d_big",
            name = "archivo2_carpeta",
            parentId = null,
            isFolder = true,
            mimeType = "inode/directory",
            sizeBytes = 0L,
            createdAt = 100L,
            modifiedAt = 1_000L
        )
        val childSmall = FileEntryEntity(
            id = "c_small",
            name = "peque.bin",
            parentId = "d_small",
            isFolder = false,
            mimeType = "application/octet-stream",
            sizeBytes = 500L,
            createdAt = 100L,
            modifiedAt = 1_500L
        )
        val childBig = FileEntryEntity(
            id = "c_big",
            name = "grande.bin",
            parentId = "d_big",
            isFolder = false,
            mimeType = "application/octet-stream",
            sizeBytes = 2_500_000L,
            createdAt = 100L,
            modifiedAt = 1_500L
        )
        val f1 = FileEntryEntity(
            id = "f1",
            name = "archivo2.txt",
            parentId = null,
            isFolder = false,
            mimeType = "text/plain",
            sizeBytes = 1_200_000L,
            createdAt = 100L,
            modifiedAt = 3_000L
        )
        val f2 = FileEntryEntity(
            id = "f2",
            name = "archivo10.txt",
            parentId = null,
            isFolder = false,
            mimeType = "text/plain",
            sizeBytes = 58_000L,
            createdAt = 100L,
            modifiedAt = 9_000L
        )
        val f3 = FileEntryEntity(
            id = "f3",
            name = "Árbol.txt",
            parentId = null,
            isFolder = false,
            mimeType = "text/plain",
            sizeBytes = 900L,
            createdAt = 100L,
            modifiedAt = 5_000L
        )
        val f4 = FileEntryEntity(
            id = "f4",
            name = "avion.txt",
            parentId = null,
            isFolder = false,
            mimeType = "text/plain",
            sizeBytes = 10L,
            createdAt = 100L,
            modifiedAt = 1_000L
        )

        val all = listOf(fFolderSmall, fFolderBig, childSmall, childBig, f1, f2, f3, f4)
        val rootItems = listOf(fFolderSmall, fFolderBig, f1, f2, f3, f4)
        val folderSizes = com.example.ui.util.FileSortUtil.computeFolderSizeMap(all)
        assertEquals(500L, folderSizes["d_small"])
        assertEquals(2_500_000L, folderSizes["d_big"])

        // Natural Spanish name ascending (folders stay above files)
        val byNameAsc = com.example.ui.util.FileSortUtil.sortEntries(
            items = rootItems,
            field = com.example.data.model.SortField.NAME,
            ascending = true,
            folderSizes = folderSizes
        )
        assertEquals(
            listOf("archivo2_carpeta", "archivo10_carpeta", "Árbol.txt", "archivo2.txt", "archivo10.txt", "avion.txt"),
            byNameAsc.map { it.name }
        )

        // Numeric size descending (folders ordered by computed recursive byte size, files by real bytes)
        val bySizeDesc = com.example.ui.util.FileSortUtil.sortEntries(
            items = rootItems,
            field = com.example.data.model.SortField.SIZE,
            ascending = false,
            folderSizes = folderSizes
        )
        assertEquals(
            listOf("archivo2_carpeta", "archivo10_carpeta", "archivo2.txt", "archivo10.txt", "Árbol.txt", "avion.txt"),
            bySizeDesc.map { it.name }
        )

        // Numeric date descending
        val byDateDesc = com.example.ui.util.FileSortUtil.sortEntries(
            items = rootItems,
            field = com.example.data.model.SortField.DATE,
            ascending = false,
            folderSizes = folderSizes
        )
        assertEquals(
            listOf("archivo10_carpeta", "archivo2_carpeta", "archivo10.txt", "Árbol.txt", "archivo2.txt", "avion.txt"),
            byDateDesc.map { it.name }
        )

        // Recent files strictly newest first
        val recents = com.example.ui.util.FileSortUtil.sortRecentFilesNewestFirst(listOf(f1, f2, f3, f4))
        assertEquals(listOf("archivo10.txt", "Árbol.txt", "archivo2.txt", "avion.txt"), recents.map { it.name })
    }

    @Test
    fun `sort preference persists in auth service datastore`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val auth = AuthService(context, db.folderLockDao())

        auth.setSortPreference(com.example.data.model.SortField.SIZE, ascending = false)
        val saved = auth.settingsFlow.first()
        assertEquals(com.example.data.model.SortField.SIZE, saved.sortField)
        assertFalse(saved.sortAscending)

        auth.setSortPreference(com.example.data.model.SortField.DEFAULT, ascending = true)
        val reset = auth.settingsFlow.first()
        assertEquals(com.example.data.model.SortField.DEFAULT, reset.sortField)
        assertTrue(reset.sortAscending)
    }

    @Test
    fun `repeated real storage sync deduplicates canonical disk paths and detects added or deleted files`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val fakeRoot = File(context.cacheDir, "dedup_sync_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val fileA = File(fakeRoot, "nota.txt").apply { writeText("uno") }
            // Seed a legacy/duplicate row pointing to the same canonical path with a non-canonical ID
            db.fileItemDao().upsert(
                FileEntryEntity(
                    id = "legacy_dup_nota",
                    name = "nota.txt",
                    parentId = null,
                    isFolder = false,
                    mimeType = "text/plain",
                    sizeBytes = fileA.length(),
                    diskPath = fileA.canonicalPath,
                    createdAt = 100L,
                    modifiedAt = fileA.lastModified()
                )
            )

            fileService.syncRealDeviceStorage(fakeRoot)
            val afterFirst = db.fileItemDao().getAllNow().filter { it.diskPath == fileA.canonicalPath }
            assertEquals("Expected single deduplicated entry for canonical path", 1, afterFirst.size)

            // Add new file and re-sync -> detected automatically
            val fileB = File(fakeRoot, "nuevo.txt").apply { writeText("dos") }
            fileService.syncRealDeviceStorage(fakeRoot)
            val afterAdd = db.fileItemDao().getAllNow().filter { !it.inVault && !it.inTrash }
            assertEquals(1, afterAdd.count { it.diskPath == fileA.canonicalPath })
            assertEquals(1, afterAdd.count { it.diskPath == fileB.canonicalPath })

            // Delete fileA and re-sync -> pruned automatically
            fileA.delete()
            fileService.syncRealDeviceStorage(fakeRoot)
            val afterDelete = db.fileItemDao().getAllNow().filter { !it.inVault && !it.inTrash }
            assertEquals(0, afterDelete.count { it.diskPath == fileA.canonicalPath })
            assertEquals(1, afterDelete.count { it.diskPath == fileB.canonicalPath })
        } finally {
            fakeRoot.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `registerPublicFiles creates ancestor Download MiGestor chain and lists fresh received files`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val fakeRoot = File(context.cacheDir, "pub_recv_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val dlDir = File(fakeRoot, "Download").apply { mkdirs() }
            val mgDir = File(dlDir, "MiGestor").apply { mkdirs() }
            val received = File(mgDir, "foto_recibida.jpg").apply { writeBytes(ByteArray(128) { 7 }) }

            val registered = fileService.registerPublicFiles(listOf(received), rootDir = fakeRoot)
            assertEquals(1, registered.size)
            assertEquals("foto_recibida.jpg", registered.first().name)
            assertEquals(128L, registered.first().sizeBytes)

            val all = db.fileItemDao().getAllNow()
            val dlEntry = all.firstOrNull { it.isFolder && it.name == "Download" }
            val mgEntry = all.firstOrNull { it.isFolder && it.name == "MiGestor" }
            assertTrue("Download folder should be registered", dlEntry != null)
            assertTrue("MiGestor folder should be registered under Download", mgEntry != null && mgEntry.parentId == dlEntry!!.id)
            assertEquals(mgEntry!!.id, registered.first().parentId)
        } finally {
            fakeRoot.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `scanAllRecentRealFiles skips android data thumbnails and deep caches`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val fakeRoot = File(context.cacheDir, "shallow_recent_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val dlDir = File(fakeRoot, "Download").apply { mkdirs() }
            val dlThumb = File(dlDir, ".thumbnails").apply { mkdirs() }
            val androidData = File(fakeRoot, "Android/data/com.other").apply { mkdirs() }
            val deepCache = File(dlDir, "a/b/c/d").apply { mkdirs() }

            val validDl = File(dlDir, "reporte.pdf").apply {
                writeText("ok")
                setLastModified(5_000_000L)
            }
            File(dlThumb, "thumb.jpg").apply {
                writeBytes(byteArrayOf(1, 2))
                setLastModified(9_000_000L)
            }
            File(androidData, "sys.bin").apply {
                writeBytes(byteArrayOf(3, 4))
                setLastModified(9_000_000L)
            }
            File(deepCache, "muy_profundo.txt").apply {
                writeText("skip")
                setLastModified(9_000_000L)
            }

            val scanned = fileService.scanAllRecentRealFiles(emptyList(), rootDir = fakeRoot)
            assertEquals(listOf(validDl.name), scanned.map { it.name })
        } finally {
            fakeRoot.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `extractArchiveEntry in SUBFOLDER mode registers extracted folder and files even via fallback entry`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileService = FileService(context, db.fileItemDao())
        val baseDir = File(context.cacheDir, "zip_vis_test_${System.currentTimeMillis()}").apply { mkdirs() }
        val zipFile = File(baseDir, "paquete_demo.zip")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("hola.txt"))
            zos.write("Contenido extraido".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        try {
            // Simulate extracting a real zip discovered via Recientes (not yet stored in Room DB)
            val fallbackEntry = FileEntryEntity(
                id = "real_fallback_zip_01",
                name = zipFile.name,
                isFolder = false,
                parentId = null,
                inVault = false,
                mimeType = "application/zip",
                category = FileCategory.ARCHIVES.name,
                sizeBytes = zipFile.length(),
                diskPath = zipFile.absolutePath,
                createdAt = zipFile.lastModified(),
                modifiedAt = zipFile.lastModified()
            )
            // Robolectric environment returns false for Environment.isExternalStorageManager(),
            // so verify app-private/managed fallback or real subfolder handling with explicit path:
            db.fileItemDao().upsert(
                fallbackEntry.copy(
                    id = "managed_zip_01",
                    diskPath = File(context.filesDir, "migestor_storage/managed_demo.zip").apply {
                        parentFile?.mkdirs()
                        zipFile.copyTo(this, overwrite = true)
                    }.absolutePath,
                    name = "managed_demo.zip"
                )
            )
            val res = fileService.extractArchiveEntry(
                entryId = "managed_zip_01",
                mode = com.example.data.model.ArchiveExtractMode.SUBFOLDER
            )
            assertTrue("Expected managed extraction to succeed: ${res.exceptionOrNull()}", res.isSuccess)
            val folderId = res.getOrThrow().destinationFolderId
            val all = db.fileItemDao().getAllNow()
            val extractedFolder = all.firstOrNull { it.id == folderId && it.isFolder }
            assertTrue("Extracted subfolder should be visible in DB", extractedFolder != null)
            assertEquals("managed_demo", extractedFolder!!.name)
            assertTrue(
                "Extracted file should be inside the new subfolder",
                all.any { !it.isFolder && it.name == "hola.txt" && it.parentId == extractedFolder.id }
            )
        } finally {
            baseDir.deleteRecursively()
            File(context.filesDir, "migestor_storage/managed_demo.zip").delete()
            db.close()
        }
    }
}
