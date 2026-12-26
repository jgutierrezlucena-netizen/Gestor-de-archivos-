package com.example.services

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.FragmentActivity
import com.example.data.local.FolderLockDao
import com.example.data.model.AccentPalette
import com.example.data.model.AuthMethod
import com.example.data.model.FolderLockEntity
import com.example.data.model.LockoutState
import com.example.data.model.SecuritySettings
import com.example.data.model.SortField
import com.example.data.model.TrashAutoPurge
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.securityDataStore by preferencesDataStore(name = "migestor_security_prefs")

enum class CredentialVerifyResult {
    INVALID,
    SUCCESS_REAL,
    SUCCESS_PANIC
}

class AuthService(
    private val context: Context,
    private val folderLockDao: FolderLockDao
) {
    private object Keys {
        val LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
        val AUTH_METHOD = stringPreferencesKey("auth_method")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_MINIMIZE = booleanPreferencesKey("auto_lock_minimize")
        val PROTECT_VAULT = booleanPreferencesKey("protect_vault")
        val PROTECT_TRASH = booleanPreferencesKey("protect_trash")
        val LOCKOUT_ENABLED = booleanPreferencesKey("lockout_enabled")
        val TRASH_AUTO_PURGE_DAYS = intPreferencesKey("trash_auto_purge_days")
        val CREDENTIAL_HASH = stringPreferencesKey("credential_hash")
        val CREDENTIAL_SALT = stringPreferencesKey("credential_salt")
        val PANIC_HASH = stringPreferencesKey("panic_hash")
        val PANIC_SALT = stringPreferencesKey("panic_salt")
        val PANIC_METHOD = stringPreferencesKey("panic_method")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val HIDE_RECENT_THUMBNAILS = booleanPreferencesKey("hide_recent_thumbnails")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASCENDING = booleanPreferencesKey("sort_ascending")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_LEVEL = intPreferencesKey("lockout_level")
        val LOCKOUT_UNTIL_MS = longPreferencesKey("lockout_until_ms")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
    }

    val settingsFlow: Flow<SecuritySettings> = context.securityDataStore.data.map { prefs ->
        val methodName = prefs[Keys.AUTH_METHOD] ?: AuthMethod.PIN_4.name
        val method = AuthMethod.entries.find { it.name == methodName } ?: AuthMethod.PIN_4
        val panicMethodName = prefs[Keys.PANIC_METHOD] ?: AuthMethod.PIN_4.name
        val panicMethod = AuthMethod.entries.find { it.name == panicMethodName } ?: AuthMethod.PIN_4
        val purgeDays = prefs[Keys.TRASH_AUTO_PURGE_DAYS] ?: TrashAutoPurge.DAYS_30.days
        val purge = TrashAutoPurge.entries.find { it.days == purgeDays } ?: TrashAutoPurge.DAYS_30
        val paletteName = prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.ESMERALDA.name
        val palette = AccentPalette.entries.find { it.name == paletteName } ?: AccentPalette.ESMERALDA
        val sortFieldName = prefs[Keys.SORT_FIELD] ?: SortField.DEFAULT.name
        val sortField = SortField.entries.find { it.name == sortFieldName } ?: SortField.DEFAULT
        val sortAscending = prefs[Keys.SORT_ASCENDING] ?: true
        SecuritySettings(
            isLockEnabled = prefs[Keys.LOCK_ENABLED] ?: false,
            authMethod = method,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockOnMinimize = prefs[Keys.AUTO_LOCK_MINIMIZE] ?: false,
            protectVault = prefs[Keys.PROTECT_VAULT] ?: false,
            protectTrash = prefs[Keys.PROTECT_TRASH] ?: false,
            lockoutEnabled = prefs[Keys.LOCKOUT_ENABLED] ?: false,
            hasCredentialConfigured = !prefs[Keys.CREDENTIAL_HASH].isNullOrBlank(),
            hasPanicPinConfigured = !prefs[Keys.PANIC_HASH].isNullOrBlank(),
            panicPinMethod = panicMethod,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: false,
            accentPalette = palette,
            hideRecentThumbnails = prefs[Keys.HIDE_RECENT_THUMBNAILS] ?: false,
            trashAutoPurge = purge,
            sortField = sortField,
            sortAscending = sortAscending,
            githubOwner = prefs[Keys.GITHUB_OWNER]
                ?.takeUnless { it.isBlank() || it == "migestor-app" }
                ?: "jgutierrezlucena-netizen",
            githubRepo = prefs[Keys.GITHUB_REPO]
                ?.takeUnless { it.isBlank() || it == "migestor-android" }
                ?: "Gestor-de-archivos-"
        )
    }

    val lockoutStateFlow: Flow<LockoutState> = context.securityDataStore.data.map { prefs ->
        LockoutState(
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutLevel = prefs[Keys.LOCKOUT_LEVEL] ?: 0,
            lockoutUntilMs = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
        )
    }

    suspend fun getCurrentSettings(): SecuritySettings = settingsFlow.first()
    suspend fun getCurrentLockoutState(): LockoutState = lockoutStateFlow.first()

    fun sha256(input: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$input".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun setGlobalCredential(
        rawSecret: String,
        method: AuthMethod,
        enableAppLock: Boolean? = null
    ) {
        val salt = generateSalt()
        val hash = sha256(rawSecret, salt)
        context.securityDataStore.edit { prefs ->
            prefs[Keys.CREDENTIAL_HASH] = hash
            prefs[Keys.CREDENTIAL_SALT] = salt
            prefs[Keys.AUTH_METHOD] = method.name
            if (enableAppLock != null) {
                prefs[Keys.LOCK_ENABLED] = enableAppLock
            }
        }
    }

    suspend fun setPanicCredential(rawSecret: String, method: AuthMethod) {
        val salt = generateSalt()
        val hash = sha256(rawSecret, salt)
        context.securityDataStore.edit { prefs ->
            prefs[Keys.PANIC_HASH] = hash
            prefs[Keys.PANIC_SALT] = salt
            prefs[Keys.PANIC_METHOD] = method.name
        }
    }

    suspend fun clearPanicCredential() {
        context.securityDataStore.edit { prefs ->
            prefs.remove(Keys.PANIC_HASH)
            prefs.remove(Keys.PANIC_SALT)
        }
    }

    suspend fun verifyGlobalCredential(rawSecret: String): Boolean {
        val prefs = context.securityDataStore.data.first()
        val storedHash = prefs[Keys.CREDENTIAL_HASH] ?: return false
        val salt = prefs[Keys.CREDENTIAL_SALT] ?: return false
        return MessageDigest.isEqual(
            sha256(rawSecret, salt).toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    suspend fun verifyGlobalOrPanic(rawSecret: String): CredentialVerifyResult {
        if (verifyGlobalCredential(rawSecret)) return CredentialVerifyResult.SUCCESS_REAL
        val prefs = context.securityDataStore.data.first()
        val panicHash = prefs[Keys.PANIC_HASH]
        val panicSalt = prefs[Keys.PANIC_SALT]
        if (!panicHash.isNullOrBlank() && !panicSalt.isNullOrBlank()) {
            val match = MessageDigest.isEqual(
                sha256(rawSecret, panicSalt).toByteArray(Charsets.UTF_8),
                panicHash.toByteArray(Charsets.UTF_8)
            )
            if (match) return CredentialVerifyResult.SUCCESS_PANIC
        }
        return CredentialVerifyResult.INVALID
    }

    /**
     * Bloqueo temporal progresivo tras 5 intentos fallidos consecutivos:
     * Nivel 1 -> 30 segundos, Nivel 2 -> 2 minutos, Nivel 3+ -> 10 minutos.
     */
    suspend fun recordFailedAttempt(nowMs: Long = System.currentTimeMillis()): LockoutState {
        var result = LockoutState()
        context.securityDataStore.edit { prefs ->
            val currentUntil = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
            if (currentUntil > nowMs) {
                result = LockoutState(
                    failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
                    lockoutLevel = prefs[Keys.LOCKOUT_LEVEL] ?: 0,
                    lockoutUntilMs = currentUntil
                )
                return@edit
            }
            val nextAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            if (nextAttempts >= 5) {
                val nextLevel = (prefs[Keys.LOCKOUT_LEVEL] ?: 0) + 1
                val durationMs = when (nextLevel) {
                    1 -> 30_000L
                    2 -> 120_000L
                    else -> 600_000L
                }
                val until = nowMs + durationMs
                prefs[Keys.FAILED_ATTEMPTS] = 0
                prefs[Keys.LOCKOUT_LEVEL] = nextLevel
                prefs[Keys.LOCKOUT_UNTIL_MS] = until
                result = LockoutState(0, nextLevel, until)
            } else {
                val level = prefs[Keys.LOCKOUT_LEVEL] ?: 0
                prefs[Keys.FAILED_ATTEMPTS] = nextAttempts
                result = LockoutState(nextAttempts, level, 0L)
            }
        }
        return result
    }

    suspend fun resetLockout() {
        context.securityDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_LEVEL] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun setLockEnabled(enabled: Boolean) {
        context.securityDataStore.edit {
            it[Keys.LOCK_ENABLED] = enabled
            if (!enabled) {
                it[Keys.AUTO_LOCK_MINIMIZE] = false
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockOnMinimize(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.AUTO_LOCK_MINIMIZE] = enabled }
    }

    suspend fun setProtectVault(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.PROTECT_VAULT] = enabled }
    }

    suspend fun setProtectTrash(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.PROTECT_TRASH] = enabled }
    }

    suspend fun setLockoutEnabled(enabled: Boolean) {
        context.securityDataStore.edit {
            it[Keys.LOCKOUT_ENABLED] = enabled
            if (!enabled) {
                it[Keys.FAILED_ATTEMPTS] = 0
                it[Keys.LOCKOUT_LEVEL] = 0
                it[Keys.LOCKOUT_UNTIL_MS] = 0L
            }
        }
    }

    suspend fun setBlockScreenshots(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.BLOCK_SCREENSHOTS] = enabled }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.DARK_THEME_ENABLED] = enabled }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.securityDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setHideRecentThumbnails(hidden: Boolean) {
        context.securityDataStore.edit { it[Keys.HIDE_RECENT_THUMBNAILS] = hidden }
    }

    suspend fun setTrashAutoPurge(purge: TrashAutoPurge) {
        context.securityDataStore.edit { it[Keys.TRASH_AUTO_PURGE_DAYS] = purge.days }
    }

    suspend fun setSortPreference(field: SortField, ascending: Boolean) {
        context.securityDataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_ASCENDING] = ascending
        }
    }

    suspend fun setGithubRepo(owner: String, repo: String) {
        context.securityDataStore.edit {
            it[Keys.GITHUB_OWNER] = owner.trim().ifEmpty { "jgutierrezlucena-netizen" }
            it[Keys.GITHUB_REPO] = repo.trim().ifEmpty { "Gestor-de-archivos-" }
        }
    }

    suspend fun setFolderCustomCredential(folderId: String, rawSecret: String, method: AuthMethod) {
        val salt = generateSalt()
        val hash = sha256(rawSecret, salt)
        folderLockDao.upsert(
            FolderLockEntity(
                folderId = folderId,
                method = method.name,
                credentialHash = hash,
                salt = salt
            )
        )
    }

    suspend fun getFolderLock(folderId: String): FolderLockEntity? =
        folderLockDao.getByFolderId(folderId)

    suspend fun removeFolderCustomCredential(folderId: String) {
        folderLockDao.deleteByFolderId(folderId)
    }

    suspend fun verifyFolderCredential(folderId: String, rawSecret: String): Boolean {
        val custom = folderLockDao.getByFolderId(folderId)
        return if (custom != null) {
            MessageDigest.isEqual(
                sha256(rawSecret, custom.salt).toByteArray(Charsets.UTF_8),
                custom.credentialHash.toByteArray(Charsets.UTF_8)
            )
        } else {
            verifyGlobalCredential(rawSecret)
        }
    }

    fun isBiometricAvailable(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Huella no reconocida. Inténtalo de nuevo.")
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Usar PIN / Contraseña")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(promptInfo)
    }
}
