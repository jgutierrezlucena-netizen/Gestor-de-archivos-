package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.FileEntryEntity
import com.example.data.model.FolderLockEntity
import com.example.data.model.ShareHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FileItemDao {
    @Query("SELECT * FROM files ORDER BY isFolder DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM files")
    suspend fun getAllNow(): List<FileEntryEntity>

    @Query("SELECT * FROM files WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FileEntryEntity?

    @Query("SELECT * FROM files WHERE parentId = :parentId AND inTrash = 0 AND inVault = :inVault")
    suspend fun getChildren(parentId: String?, inVault: Boolean): List<FileEntryEntity>

    @Query("SELECT * FROM files WHERE parentId IS NULL AND inTrash = 0 AND inVault = :inVault")
    suspend fun getRootChildren(inVault: Boolean): List<FileEntryEntity>

    @Query("SELECT * FROM files WHERE inTrash = 1 ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM files WHERE inTrash = 1")
    suspend fun getTrashNow(): List<FileEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: FileEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<FileEntryEntity>)

    @Update
    suspend fun update(entry: FileEntryEntity)

    @Query("DELETE FROM files WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM files WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("SELECT COUNT(*) FROM files")
    suspend fun countAll(): Int
}

@Dao
interface FolderLockDao {
    @Query("SELECT * FROM folder_locks WHERE folderId = :folderId LIMIT 1")
    suspend fun getByFolderId(folderId: String): FolderLockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(lock: FolderLockEntity)

    @Query("DELETE FROM folder_locks WHERE folderId = :folderId")
    suspend fun deleteByFolderId(folderId: String)
}

@Dao
interface ShareHistoryDao {
    @Query("SELECT * FROM share_history ORDER BY sharedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<ShareHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ShareHistoryEntity)

    @Query("DELETE FROM share_history")
    suspend fun clearAll()
}
