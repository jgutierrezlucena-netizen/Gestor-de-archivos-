package com.example.data.model

enum class AuthMethod(val labelEs: String, val pinLength: Int?) {
    PIN_4("PIN de 4 dígitos", 4),
    PIN_6("PIN de 6 dígitos", 6),
    PASSWORD("Contraseña alfanumérica", null)
}

enum class TrashAutoPurge(val labelEs: String, val days: Int) {
    NEVER("Nunca", 0),
    DAYS_7("7 días", 7),
    DAYS_15("15 días", 15),
    DAYS_30("30 días", 30)
}

enum class SortField(val labelEs: String) {
    DEFAULT("Predeterminado (Carpetas A-Z / Recientes)"),
    NAME("Nombre"),
    DATE("Fecha"),
    SIZE("Tamaño"),
    TYPE("Tipo")
}

enum class ViewMode {
    LIST,
    GRID
}

enum class ZipCompressionLevel(val labelEs: String, val levelInt: Int) {
    FAST("Rápida", 1),
    NORMAL("Normal", 5),
    MAXIMUM("Máxima", 9)
}

enum class ArchiveExtractMode {
    SAME_FOLDER,
    SUBFOLDER,
    CUSTOM_DESTINATION
}

enum class AccentPalette(
    val labelEs: String,
    val primaryHex: Long,
    val hoverHex: Long,
    val softHex: Long,
    val darkContainerHex: Long
) {
    ESMERALDA(
        labelEs = "Esmeralda",
        primaryHex = 0xFF0F766E,
        hoverHex = 0xFF14B8A6,
        softHex = 0xFFCCFBF1,
        darkContainerHex = 0xFF115E59
    ),
    MORADO(
        labelEs = "Morado",
        primaryHex = 0xFF6D28D9,
        hoverHex = 0xFF8B5CF6,
        softHex = 0xFFEDE9FE,
        darkContainerHex = 0xFF4C1D95
    ),
    TERRACOTA(
        labelEs = "Terracota",
        primaryHex = 0xFFC2410C,
        hoverHex = 0xFFEA580C,
        softHex = 0xFFFFEDD5,
        darkContainerHex = 0xFF7C2D12
    ),
    GRAFITO(
        labelEs = "Grafito",
        primaryHex = 0xFF334155,
        hoverHex = 0xFF64748B,
        softHex = 0xFFE2E8F0,
        darkContainerHex = 0xFF1E293B
    ),
    CARMESI(
        labelEs = "Carmesí",
        primaryHex = 0xFF9F1239,
        hoverHex = 0xFFE11D48,
        softHex = 0xFFFFE4E6,
        darkContainerHex = 0xFF881337
    ),
    OLIVA(
        labelEs = "Oliva",
        primaryHex = 0xFF3F6212,
        hoverHex = 0xFF65A30D,
        softHex = 0xFFECFCCB,
        darkContainerHex = 0xFF365314
    )
}

data class SecuritySettings(
    val isLockEnabled: Boolean = false,
    val authMethod: AuthMethod = AuthMethod.PIN_4,
    val biometricEnabled: Boolean = false,
    val autoLockOnMinimize: Boolean = false,
    val protectVault: Boolean = false,
    val protectTrash: Boolean = false,
    val lockoutEnabled: Boolean = false,
    val hasCredentialConfigured: Boolean = false,
    val hasPanicPinConfigured: Boolean = false,
    val panicPinMethod: AuthMethod = AuthMethod.PIN_4,
    val blockScreenshots: Boolean = false,
    val darkThemeEnabled: Boolean = false,
    val accentPalette: AccentPalette = AccentPalette.ESMERALDA,
    val hideRecentThumbnails: Boolean = false,
    val trashAutoPurge: TrashAutoPurge = TrashAutoPurge.DAYS_30,
    val sortField: SortField = SortField.DEFAULT,
    val sortAscending: Boolean = true,
    val githubOwner: String = "jgutierrezlucena-netizen",
    val githubRepo: String = "Gestor-de-archivos-"
)

data class LockoutState(
    val failedAttempts: Int = 0,
    val lockoutLevel: Int = 0,
    val lockoutUntilMs: Long = 0L
)

data class UpdateReleaseInfo(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val publishedAt: String
)

enum class AuthChallengeTarget {
    GLOBAL_UNLOCK,
    VAULT_ACCESS,
    TRASH_ACCESS,
    TRASH_EMPTY,
    TRASH_PERMANENT_DELETE,
    FOLDER_OPEN,
    FOLDER_ACTION,
    DISABLE_SECURITY
}

data class AuthChallenge(
    val target: AuthChallengeTarget,
    val title: String,
    val subtitle: String,
    val folderId: String? = null,
    val useCustomFolderCredential: Boolean = false,
    val customMethod: AuthMethod? = null,
    val allowBiometric: Boolean = true
)

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val items: List<FileEntryEntity>
)

data class CleanupScanResult(
    val duplicateGroups: List<DuplicateGroup>,
    val totalReclaimableDuplicateBytes: Long,
    val largeFiles: List<FileEntryEntity>,
    val emptyFolders: List<FileEntryEntity>,
    val oldApks: List<FileEntryEntity>
)

data class ExternalStorageStatus(
    val source: StorageSource,
    val isConnected: Boolean,
    val isSimulated: Boolean = false,
    val label: String,
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L
)

data class IntegrityCheckResult(
    val isValid: Boolean,
    val computedSha256: String,
    val expectedSha256: String,
    val gcmVerified: Boolean?,
    val summary: String
)

data class ArchiveEntryInfo(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedSizeBytes: Long = 0L,
    val isEncrypted: Boolean = false
)

data class ArchiveInspectionResult(
    val formatLabel: String,
    val entries: List<ArchiveEntryInfo>,
    val isPasswordProtected: Boolean,
    val requiresNativeEngine: Boolean = false,
    val note: String? = null
)
