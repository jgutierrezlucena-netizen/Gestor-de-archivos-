package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.FileEntryEntity
import com.example.data.model.FolderLockEntity
import com.example.data.model.ShareHistoryEntity

@Database(
    entities = [FileEntryEntity::class, FolderLockEntity::class, ShareHistoryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fileItemDao(): FileItemDao
    abstract fun folderLockDao(): FolderLockDao
    abstract fun shareHistoryDao(): ShareHistoryDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE files ADD COLUMN colorTag TEXT")
                db.execSQL("ALTER TABLE files ADD COLUMN isDecoy INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE files ADD COLUMN storageSource TEXT NOT NULL DEFAULT 'INTERNAL'")
                db.execSQL("ALTER TABLE files ADD COLUMN isEncryptedPackage INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "migestor_secure.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
