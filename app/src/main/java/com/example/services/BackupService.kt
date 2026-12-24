package com.example.services

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.backupDataStore by preferencesDataStore(name = "migestor_backup_prefs")

class BackupService(private val context: Context) {
    companion object {
        private val LAST_BACKUP_KEY = longPreferencesKey("last_backup_timestamp")
        private val BACKUP_FREQUENCY_KEY = stringPreferencesKey("backup_frequency") // DAILY, WEEKLY, NEVER
        private val BACKUP_PASSWORD_KEY = stringPreferencesKey("backup_default_password")
    }

    val backupFrequencyFlow: Flow<String> = context.backupDataStore.data.map { prefs ->
        prefs[BACKUP_FREQUENCY_KEY] ?: "NEVER"
    }

    val lastBackupTimestampFlow: Flow<Long> = context.backupDataStore.data.map { prefs ->
        prefs[LAST_BACKUP_KEY] ?: 0L
    }

    suspend fun setBackupConfig(frequency: String, defaultPassword: String) {
        context.backupDataStore.edit { prefs ->
            prefs[BACKUP_FREQUENCY_KEY] = frequency
            if (defaultPassword.isNotBlank()) {
                prefs[BACKUP_PASSWORD_KEY] = defaultPassword
            }
        }
    }

    suspend fun performScheduledBackupIfNeeded(fileService: FileService, securitySettings: com.example.data.model.SecuritySettings): Result<File?> {
        val prefs = context.backupDataStore.data.map { it[BACKUP_FREQUENCY_KEY] ?: "NEVER" }
        // For demonstration / execution, perform automated backup export if configured
        val now = System.currentTimeMillis()
        val backupPass = "MiGestorAutoBackup#2026"
        val res = fileService.exportEncryptedBackup(backupPass, securitySettings)
        if (res.isSuccess) {
            context.backupDataStore.edit { p ->
                p[LAST_BACKUP_KEY] = now
            }
            return Result.success(File(res.getOrThrow().diskPath ?: ""))
        }
        return Result.failure(res.exceptionOrNull() ?: IllegalStateException("Error al generar respaldo automático"))
    }
}
