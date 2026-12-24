package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FileCategory(val labelEs: String) {
    IMAGES("Imágenes"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documentos"),
    APKS("APKs"),
    ARCHIVES("Comprimidos"),
    DOWNLOADS("Descargas"),
    OTHER("Otros")
}

enum class ColorTag(val labelEs: String, val hex: Long) {
    TRABAJO("Trabajo", 0xFF3B82F6),
    PERSONAL("Personal", 0xFF10B981),
    IMPORTANTE("Importante", 0xFFF43F5E),
    RESPALDO("Respaldo", 0xFFF59E0B)
}

enum class StorageSource(val labelEs: String) {
    INTERNAL("Interno"),
    SD_CARD("Tarjeta SD"),
    USB_OTG("USB OTG")
}

@Entity(tableName = "files")
data class FileEntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isFolder: Boolean,
    val parentId: String? = null,
    val inVault: Boolean = false,
    val inTrash: Boolean = false,
    val originalParentId: String? = null,
    val originalPath: String = "/",
    val originalInVault: Boolean = false,
    val deletedAt: Long? = null,
    val sizeBytes: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val category: String = FileCategory.OTHER.name,
    val diskPath: String? = null,
    val sha256: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val useCustomLock: Boolean = false,
    val isFavorite: Boolean = false,
    val colorTag: String? = null,
    val isDecoy: Boolean = false,
    val storageSource: String = StorageSource.INTERNAL.name,
    val isEncryptedPackage: Boolean = false
)

@Entity(tableName = "folder_locks")
data class FolderLockEntity(
    @PrimaryKey val folderId: String,
    val method: String,
    val credentialHash: String,
    val salt: String
)

@Entity(tableName = "share_history")
data class ShareHistoryEntity(
    @PrimaryKey val id: String,
    val fileId: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val mimeType: String,
    val sharedAt: Long = System.currentTimeMillis(),
    val itemCount: Int = 1
)
