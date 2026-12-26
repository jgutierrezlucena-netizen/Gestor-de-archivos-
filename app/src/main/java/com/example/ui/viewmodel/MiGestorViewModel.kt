package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccentPalette
import com.example.data.model.ArchiveExtractMode
import com.example.data.model.ArchiveInspectionResult
import com.example.data.model.AuthChallenge
import com.example.data.model.AuthChallengeTarget
import com.example.data.model.AuthMethod
import com.example.data.model.CleanupScanResult
import com.example.data.model.ColorTag
import com.example.data.model.ExternalStorageStatus
import com.example.data.model.FileCategory
import com.example.data.model.FileEntryEntity
import com.example.data.model.IntegrityCheckResult
import com.example.data.model.LockoutState
import com.example.data.model.SecuritySettings
import com.example.data.model.ShareHistoryEntity
import com.example.data.model.SortField
import com.example.data.model.StorageSource
import com.example.data.model.TrashAutoPurge
import com.example.data.model.UpdateReleaseInfo
import com.example.data.model.ViewMode
import com.example.data.model.ZipCompressionLevel
import com.example.services.AllFilesAccessRequiredException
import com.example.services.ArchiveService
import com.example.services.AuthService
import com.example.services.CredentialVerifyResult
import com.example.services.DirectRadarMode
import com.example.services.DirectTransferService
import com.example.services.DirectTransferState
import com.example.services.DiscoveredPeer
import com.example.services.FileService
import com.example.services.ShareService
import com.example.services.StorageStats
import com.example.services.UpdateService
import com.example.services.WifiServerState
import com.example.services.WifiTransferService
import com.example.ui.util.FileSortUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

enum class MainTab(val route: String, val label: String) {
    INICIO("inicio", "Inicio"),
    EXPLORAR("explorar", "Explorar"),
    BOVEDA("boveda", "Bóveda"),
    PAPELERA("papelera", "Papelera"),
    AJUSTES("ajustes", "Ajustes")
}

enum class ClipboardMode {
    COPY,
    MOVE
}

data class ClipboardState(
    val ids: List<String>,
    val mode: ClipboardMode,
    val label: String
)

data class TextEditorTarget(
    val existingEntry: FileEntryEntity? = null,
    val initialName: String = "Nueva_Nota.txt",
    val initialContent: String = "",
    val inVault: Boolean = false,
    val parentId: String? = null,
    val isProtectedContext: Boolean = false
)

data class MiGestorUiState(
    val isInitialized: Boolean = false,
    val isAppUnlocked: Boolean = true,
    val isVaultUnlocked: Boolean = true,
    val isTrashUnlocked: Boolean = true,
    val isDecoyMode: Boolean = false,
    val currentTab: MainTab = MainTab.INICIO,
    val openTabs: List<MainTab> = listOf(MainTab.INICIO, MainTab.EXPLORAR),
    val explorerFolderId: String? = null,
    val vaultFolderId: String? = null,
    val activeCategoryFilter: FileCategory? = null,
    val selectedTagFilter: ColorTag? = null,
    val favoritesOnlyFilter: Boolean = false,
    val selectedStorageSource: StorageSource = StorageSource.INTERNAL,
    val externalStorages: List<ExternalStorageStatus> = emptyList(),
    val simulatedSdConnected: Boolean = false,
    val simulatedUsbConnected: Boolean = false,
    val searchQuery: String = "",
    val focusSearchBar: Boolean = false,
    val showGlobalSearchModal: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val isUsingRealStorage: Boolean = false,
    val sortField: SortField = SortField.DEFAULT,
    val sortAscending: Boolean = true,
    val viewMode: ViewMode = ViewMode.GRID,
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null,
    val activeChallenge: AuthChallenge? = null,
    val authErrorMessage: String? = null,
    val lockoutRemainingSeconds: Int = 0,
    val previewEntry: FileEntryEntity? = null,
    val detailsEntry: FileEntryEntity? = null,
    val integrityResult: IntegrityCheckResult? = null,
    val editorTarget: TextEditorTarget? = null,
    val showArchiveModal: Boolean = false,
    val archiveTargetEntry: FileEntryEntity? = null,
    val archiveInspection: ArchiveInspectionResult? = null,
    val isInspectingArchive: Boolean = false,
    val archiveProgress: Float? = null,
    val archiveProgressLabel: String? = null,
    val archiveError: String? = null,
    val cleanupScanResult: CleanupScanResult? = null,
    val isScanningCleanup: Boolean = false,
    val largeThresholdBytes: Long = 10L * 1024 * 1024,
    val showCleanupDialog: Boolean = false,
    val showWifiDialog: Boolean = false,
    val showSenderModal: Boolean = false,
    val showDirectRadar: Boolean = false,
    val directRadarQueuedFiles: List<FileEntryEntity> = emptyList(),
    val showNetworkModal: Boolean = false,
    val showAllToolsModal: Boolean = false,
    val showRecentFilesScreen: Boolean = false,
    val isRefreshing: Boolean = false,
    val storageStats: StorageStats = StorageStats(0L, 0L, 1L, 0L),
    val updateInfo: UpdateReleaseInfo? = null,
    val updateError: String? = null,
    val isCheckingUpdate: Boolean = false,
    val bannerDismissed: Boolean = false,
    val statusMessage: String? = null,
    val lastTrashedUndoIds: List<String> = emptyList(),
    val openAllFilesAccessEvent: Int = 0,
    val unlockedFolderIdsSession: Set<String> = emptySet()
)

class MiGestorViewModel(
    private val authService: AuthService,
    private val fileService: FileService,
    private val shareService: ShareService,
    private val updateService: UpdateService,
    private val wifiTransferService: WifiTransferService,
    private val directTransferService: DirectTransferService? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MiGestorUiState())
    val uiState: StateFlow<MiGestorUiState> = _uiState.asStateFlow()

    val directTransferState: StateFlow<DirectTransferState> =
        directTransferService?.state ?: MutableStateFlow(DirectTransferState()).asStateFlow()

    val securitySettings: StateFlow<SecuritySettings> = authService.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SecuritySettings()
    )

    val lockoutState: StateFlow<LockoutState> = authService.lockoutStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LockoutState()
    )

    val allFiles: StateFlow<List<FileEntryEntity>> = fileService.allFilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val recentRealFiles: StateFlow<List<FileEntryEntity>> = allFiles
        .map { filterRecentRealFiles(it, verifyOnDisk = false, limit = Int.MAX_VALUE) }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private val _fullRecentFiles = MutableStateFlow<List<FileEntryEntity>>(emptyList())
    val fullRecentFiles: StateFlow<List<FileEntryEntity>> = _fullRecentFiles.asStateFlow()

    private val _isScanningRecentFiles = MutableStateFlow(false)
    val isScanningRecentFiles: StateFlow<Boolean> = _isScanningRecentFiles.asStateFlow()

    val trashFiles: StateFlow<List<FileEntryEntity>> = fileService.trashFilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val recentShares: StateFlow<List<ShareHistoryEntity>> = shareService.recentSharesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val wifiState: StateFlow<WifiServerState> = wifiTransferService.state

    private var pendingAuthCallback: (() -> Unit)? = null
    private var extractionJob: Job? = null
    private var refreshJob: Job? = null
    private var activeRefreshIsSilent: Boolean = true
    private var recentScanJob: Job? = null
    private var refreshGeneration: Long = 0L

    init {
        directTransferService?.setOnFilesReceivedListener { savedFiles, senderName ->
            onDirectFilesReceived(savedFiles, senderName)
        }
        viewModelScope.launch {
            fileService.ensureSeeded()
            val settings = authService.getCurrentSettings()
            fileService.purgeExpiredTrash(settings.trashAutoPurge.days)
            refreshStorageStats()
            refreshExternalStorages()

            val startUnlocked = !settings.isLockEnabled || !settings.hasCredentialConfigured
            _uiState.update {
                it.copy(
                    isInitialized = true,
                    isAppUnlocked = startUnlocked,
                    isVaultUnlocked = !settings.protectVault || !settings.hasCredentialConfigured,
                    isTrashUnlocked = !settings.protectTrash || !settings.hasCredentialConfigured,
                    sortField = settings.sortField,
                    sortAscending = settings.sortAscending
                )
            }
            checkForUpdates(silent = true)
        }

        // Countdown ticker for persisted progressive lockout
        viewModelScope.launch {
            while (true) {
                val until = lockoutState.value.lockoutUntilMs
                val remSec = if (until > System.currentTimeMillis()) {
                    ((until - System.currentTimeMillis() + 999L) / 1000L).toInt()
                } else 0
                if (_uiState.value.lockoutRemainingSeconds != remSec) {
                    _uiState.update { it.copy(lockoutRemainingSeconds = remSec) }
                }
                delay(500L)
            }
        }
    }

    val isBiometricAvailable: Boolean
        get() = authService.isBiometricAvailable()

    val currentVersion: String
        get() = updateService.currentVersion

    fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = fileService.getStorageStats()
            _uiState.update { it.copy(storageStats = stats) }
        }
    }

    private suspend fun refreshCurrentExplorerDirectory() {
        val currentFolderId = _uiState.value.explorerFolderId
        val currentExplorerFolder = currentFolderId?.let { id ->
            allFiles.value.firstOrNull { it.id == id }
        }
        if (currentExplorerFolder != null && currentExplorerFolder.id.startsWith("real_")) {
            fileService.syncRealDirectory(currentExplorerFolder)
        } else if (_uiState.value.isUsingRealStorage && currentFolderId == null) {
            fileService.syncRealDeviceStorage()
        }
    }

    fun onAppResumed() {
        if (!_uiState.value.isInitialized) return
        refreshAllData(silent = true)
    }

    private fun onDirectFilesReceived(savedFiles: List<File>, senderName: String) {
        if (savedFiles.isEmpty()) return
        viewModelScope.launch {
            try {
                val registered = fileService.registerPublicFiles(savedFiles)
                if (registered.isNotEmpty()) {
                    // Immediately update Recent Files state with fresh entries (newest first)
                    val merged = (_fullRecentFiles.value + registered)
                        .distinctBy { it.diskPath ?: it.id }
                    _fullRecentFiles.value = FileSortUtil.sortRecentFilesNewestFirst(merged)
                }
                // Refresh current Explorer directory if user is viewing Download / MiGestor
                val currentFolderId = _uiState.value.explorerFolderId
                val currentFolder = currentFolderId?.let { id -> allFiles.value.firstOrNull { it.id == id } }
                if (currentFolder != null && currentFolder.id.startsWith("real_")) {
                    withTimeoutOrNull(4_000L) {
                        fileService.syncRealDirectory(currentFolder)
                    }
                }
                val stats = fileService.getStorageStats()
                val msg = if (savedFiles.size == 1) {
                    "Guardado «${savedFiles.first().name}» en Download/MiGestor"
                } else {
                    "Guardados ${savedFiles.size} archivos de $senderName en Download/MiGestor"
                }
                _uiState.update {
                    it.copy(
                        storageStats = stats,
                        isUsingRealStorage = true,
                        statusMessage = msg
                    )
                }
            } catch (e: Exception) {
                handleStorageOperationError(e, "No se pudieron registrar los archivos recibidos")
            }
        }
    }

    fun refreshAllData(silent: Boolean = false) {
        // Never let a background silent observer cancel an active user pull-to-refresh
        if (silent && !activeRefreshIsSilent && refreshJob?.isActive == true) {
            return
        }
        // Cancel any previous refresh so pulling again restarts immediately and never stalls
        refreshJob?.cancel()
        val myGeneration = ++refreshGeneration
        activeRefreshIsSilent = silent
        val currentState = _uiState.value
        val inExplorerOnly = currentState.currentTab == MainTab.EXPLORAR && !currentState.showRecentFilesScreen

        if (!silent && inExplorerOnly && !currentState.hasAllFilesAccess) {
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    statusMessage = "Se requiere Acceso a todos los archivos",
                    openAllFilesAccessEvent = it.openAllFilesAccessEvent + 1
                )
            }
            return
        }

        refreshJob = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            if (!silent) {
                _uiState.update { it.copy(isRefreshing = true) }
            }
            if (!inExplorerOnly) {
                _isScanningRecentFiles.value = true
            }
            try {
                val timedResult = withTimeoutOrNull(4_500L) {
                    if (inExplorerOnly) {
                        // Fast path: reload ONLY the currently open directory (never recursive phone scan)
                        val folderId = _uiState.value.explorerFolderId
                        val currentFolder = folderId?.let { id ->
                            allFiles.value.firstOrNull { it.id == id }
                        }
                        if (currentFolder != null && currentFolder.id.startsWith("real_")) {
                            fileService.syncRealDirectory(currentFolder)
                        } else if (_uiState.value.hasAllFilesAccess && folderId == null) {
                            val rootCount = fileService.syncRealRootOnly()
                            if (rootCount > 0 && !_uiState.value.isUsingRealStorage) {
                                _uiState.update { it.copy(isUsingRealStorage = true) }
                            }
                        }
                        val stats = fileService.getStorageStats()
                        _uiState.update { it.copy(storageStats = stats) }
                    } else {
                        // Inicio / Archivos recientes: shallow scan of main user folders only
                        if (_uiState.value.hasAllFilesAccess && !_uiState.value.isUsingRealStorage) {
                            val rootCount = fileService.syncRealRootOnly()
                            if (rootCount > 0) {
                                _uiState.update { it.copy(isUsingRealStorage = true) }
                            }
                        }
                        val scanned = fileService.scanAllRecentRealFiles(allFiles.value)
                        _fullRecentFiles.value = scanned
                        val stats = fileService.getStorageStats()
                        _uiState.update { it.copy(storageStats = stats) }
                        refreshExternalStorages()
                    }
                    true
                }
                if (timedResult == null && !silent && myGeneration == refreshGeneration) {
                    _uiState.update {
                        it.copy(statusMessage = "Actualización finalizada parcialmente por tiempo de espera")
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Throwable) {
                if (!silent && myGeneration == refreshGeneration) {
                    handleStorageOperationError(e, "No se pudo actualizar la carpeta actual")
                }
            } finally {
                if (myGeneration == refreshGeneration) {
                    if (!silent) {
                        val elapsed = System.currentTimeMillis() - startedAt
                        if (elapsed < 220L) {
                            runCatching { delay(220L - elapsed) }
                        }
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                    if (!inExplorerOnly) {
                        _isScanningRecentFiles.value = false
                    }
                }
            }
        }
    }

    private fun handleStorageOperationError(e: Throwable, fallback: String) {
        if (e is CancellationException) throw e
        if (e is AllFilesAccessRequiredException) {
            _uiState.update {
                it.copy(
                    statusMessage = "Se requiere Acceso a todos los archivos",
                    openAllFilesAccessEvent = it.openAllFilesAccessEvent + 1
                )
            }
        } else {
            _uiState.update {
                it.copy(statusMessage = e.localizedMessage ?: e.message ?: fallback)
            }
        }
    }

    fun cancelExtraction() {
        extractionJob?.cancel()
        extractionJob = null
    }

    fun refreshExternalStorages() {
        val state = _uiState.value
        val list = fileService.detectExternalStorages(
            simulatedSd = state.simulatedSdConnected,
            simulatedUsb = state.simulatedUsbConnected
        )
        _uiState.update { it.copy(externalStorages = list) }
    }

    fun selectStorageSource(source: StorageSource) {
        _uiState.update {
            it.copy(
                selectedStorageSource = source,
                explorerFolderId = null,
                activeCategoryFilter = null
            )
        }
    }

    fun toggleSimulatedStorage(source: StorageSource) {
        _uiState.update {
            when (source) {
                StorageSource.SD_CARD -> it.copy(simulatedSdConnected = !it.simulatedSdConnected)
                StorageSource.USB_OTG -> it.copy(simulatedUsbConnected = !it.simulatedUsbConnected)
                StorageSource.INTERNAL -> it
            }
        }
        refreshExternalStorages()
    }

    fun selectTab(tab: MainTab) {
        val settings = securitySettings.value
        when (tab) {
            MainTab.BOVEDA -> {
                if (settings.protectVault && settings.hasCredentialConfigured && !_uiState.value.isVaultUnlocked) {
                    requestAuth(
                        challenge = AuthChallenge(
                            target = AuthChallengeTarget.VAULT_ACCESS,
                            title = "Acceder a la Bóveda E2EE",
                            subtitle = "Introduce tu credencial o huella para ver archivos privados y carpetas ocultas"
                        )
                    ) {
                        _uiState.update {
                            it.copy(
                                isVaultUnlocked = true,
                                currentTab = MainTab.BOVEDA,
                                openTabs = (it.openTabs + MainTab.BOVEDA).distinct(),
                                selectedIds = emptySet()
                            )
                        }
                    }
                    return
                }
            }
            MainTab.PAPELERA -> {
                if (settings.protectTrash && settings.hasCredentialConfigured && !_uiState.value.isTrashUnlocked) {
                    requestAuth(
                        challenge = AuthChallenge(
                            target = AuthChallengeTarget.TRASH_ACCESS,
                            title = "Papelera Protegida",
                            subtitle = "Autentícate para consultar los elementos eliminados"
                        )
                    ) {
                        _uiState.update {
                            it.copy(
                                isTrashUnlocked = true,
                                currentTab = MainTab.PAPELERA,
                                openTabs = (it.openTabs + MainTab.PAPELERA).distinct(),
                                selectedIds = emptySet()
                            )
                        }
                    }
                    return
                }
            }
            else -> Unit
        }
        _uiState.update {
            it.copy(
                currentTab = tab,
                openTabs = (it.openTabs + tab).distinct(),
                selectedIds = emptySet(),
                showRecentFilesScreen = false,
                isVaultUnlocked = if (tab != MainTab.BOVEDA && settings.protectVault && settings.hasCredentialConfigured) false else it.isVaultUnlocked,
                vaultFolderId = if (tab != MainTab.BOVEDA && settings.protectVault && settings.hasCredentialConfigured) null else it.vaultFolderId,
                isDecoyMode = if (tab != MainTab.BOVEDA && settings.protectVault && settings.hasCredentialConfigured) false else it.isDecoyMode,
                isTrashUnlocked = if (tab != MainTab.PAPELERA && settings.protectTrash && settings.hasCredentialConfigured) false else it.isTrashUnlocked
            )
        }
    }

    fun closeWorkspaceTab(tab: MainTab) {
        if (tab == MainTab.INICIO) return
        _uiState.update { state ->
            val remaining = state.openTabs.filter { it != tab }.ifEmpty { listOf(MainTab.INICIO) }
            val nextTab = if (state.currentTab == tab) MainTab.INICIO else state.currentTab
            state.copy(openTabs = remaining, currentTab = nextTab, selectedIds = emptySet())
        }
    }

    fun openGlobalSearch() {
        _uiState.update {
            it.copy(
                showGlobalSearchModal = true,
                searchQuery = ""
            )
        }
    }

    fun closeGlobalSearch() {
        _uiState.update {
            it.copy(
                showGlobalSearchModal = false,
                searchQuery = ""
            )
        }
    }

    fun updateAllFilesAccess(granted: Boolean) {
        val wasGranted = _uiState.value.hasAllFilesAccess
        _uiState.update { it.copy(hasAllFilesAccess = granted) }
        if (granted && (!wasGranted || !_uiState.value.isUsingRealStorage)) {
            syncRealInternalStorage()
        }
    }

    fun syncRealInternalStorage() {
        viewModelScope.launch {
            val count = fileService.syncRealDeviceStorage()
            if (count > 0) {
                refreshStorageStats()
                _uiState.update {
                    it.copy(
                        isUsingRealStorage = true,
                        explorerFolderId = if (it.explorerFolderId?.startsWith("real_") == true) it.explorerFolderId else null
                    )
                }
                refreshAllRecentFiles()
            } else {
                _uiState.update {
                    it.copy(
                        statusMessage = "Permiso concedido. No se encontraron archivos visibles en la raíz."
                    )
                }
            }
        }
    }

    fun consumeSearchFocusFlag() {
        if (_uiState.value.focusSearchBar) {
            _uiState.update { it.copy(focusSearchBar = false) }
        }
    }

    fun openDownloadsFolder() {
        val dl = allFiles.value.firstOrNull {
            it.isFolder && !it.inTrash &&
                (it.name.equals("Descargas", true) || it.name.equals("Download", true) || it.name.equals("Downloads", true))
        }
        if (dl != null && dl.id.startsWith("real_")) {
            viewModelScope.launch { fileService.syncRealDirectory(dl) }
        }
        _uiState.update {
            it.copy(
                currentTab = MainTab.EXPLORAR,
                openTabs = (it.openTabs + MainTab.EXPLORAR).distinct(),
                explorerFolderId = dl?.id,
                activeCategoryFilter = if (dl == null) FileCategory.DOWNLOADS else null,
                selectedTagFilter = null,
                favoritesOnlyFilter = false
            )
        }
    }

    fun onAppBackgrounded() {
        val settings = securitySettings.value
        if (settings.autoLockOnMinimize && settings.hasCredentialConfigured) {
            _uiState.update {
                it.copy(
                    isAppUnlocked = if (settings.isLockEnabled) false else it.isAppUnlocked,
                    isVaultUnlocked = if (settings.protectVault) false else it.isVaultUnlocked,
                    isDecoyMode = false,
                    isTrashUnlocked = if (settings.protectTrash) false else it.isTrashUnlocked,
                    unlockedFolderIdsSession = emptySet(),
                    previewEntry = null
                )
            }
        }
    }

    fun setupCredentialAndEnableLock(secret: String, method: AuthMethod, enableBiometric: Boolean) {
        viewModelScope.launch {
            authService.setGlobalCredential(secret, method, enableAppLock = true)
            authService.setBiometricEnabled(enableBiometric)
            authService.resetLockout()
            _uiState.update {
                it.copy(
                    isAppUnlocked = true,
                    authErrorMessage = null,
                    statusMessage = "Bloqueo al abrir activado con hash SHA-256"
                )
            }
        }
    }

    fun verifyGlobalLockSecret(secret: String) {
        viewModelScope.launch {
            if (_uiState.value.lockoutRemainingSeconds > 0) {
                _uiState.update { it.copy(authErrorMessage = "Demasiados intentos. Espera ${_uiState.value.lockoutRemainingSeconds}s.") }
                return@launch
            }
            when (authService.verifyGlobalOrPanic(secret)) {
                CredentialVerifyResult.SUCCESS_REAL -> {
                    authService.resetLockout()
                    _uiState.update {
                        it.copy(
                            isAppUnlocked = true,
                            isDecoyMode = false,
                            authErrorMessage = null
                        )
                    }
                }
                CredentialVerifyResult.SUCCESS_PANIC -> {
                    authService.resetLockout()
                    _uiState.update {
                        it.copy(
                            isAppUnlocked = true,
                            isDecoyMode = true,
                            isVaultUnlocked = false,
                            vaultFolderId = null,
                            authErrorMessage = null
                        )
                    }
                }
                CredentialVerifyResult.INVALID -> {
                    if (securitySettings.value.lockoutEnabled) {
                        val state = authService.recordFailedAttempt()
                        _uiState.update { it.copy(authErrorMessage = formatAttemptError(state)) }
                    } else {
                        _uiState.update { it.copy(authErrorMessage = "PIN o contraseña incorrectos") }
                    }
                }
            }
        }
    }

    fun launchGlobalBiometric(activity: FragmentActivity) {
        if (securitySettings.value.lockoutEnabled && _uiState.value.lockoutRemainingSeconds > 0) return
        authService.launchBiometricPrompt(
            activity = activity,
            title = "Desbloquear MiGestor",
            subtitle = "Usa tu huella digital para acceder a tus archivos",
            onSuccess = {
                viewModelScope.launch { authService.resetLockout() }
                _uiState.update { it.copy(isAppUnlocked = true, isDecoyMode = false, authErrorMessage = null) }
            },
            onError = { msg ->
                _uiState.update { it.copy(authErrorMessage = msg) }
            }
        )
    }

    fun requestAuth(challenge: AuthChallenge, onAuthenticated: () -> Unit) {
        if (!securitySettings.value.hasCredentialConfigured && !challenge.useCustomFolderCredential) {
            onAuthenticated()
            return
        }
        pendingAuthCallback = onAuthenticated
        _uiState.update { it.copy(activeChallenge = challenge, authErrorMessage = null) }
    }

    fun submitChallengeSecret(secret: String) {
        val challenge = _uiState.value.activeChallenge ?: return
        viewModelScope.launch {
            if (securitySettings.value.lockoutEnabled && _uiState.value.lockoutRemainingSeconds > 0) {
                _uiState.update { it.copy(authErrorMessage = "Bloqueado temporalmente (${_uiState.value.lockoutRemainingSeconds}s)") }
                return@launch
            }

            if (challenge.target == AuthChallengeTarget.VAULT_ACCESS) {
                when (authService.verifyGlobalOrPanic(secret)) {
                    CredentialVerifyResult.SUCCESS_REAL -> {
                        authService.resetLockout()
                        val cb = pendingAuthCallback
                        pendingAuthCallback = null
                        _uiState.update {
                            it.copy(
                                activeChallenge = null,
                                authErrorMessage = null,
                                isDecoyMode = false
                            )
                        }
                        cb?.invoke()
                        return@launch
                    }
                    CredentialVerifyResult.SUCCESS_PANIC -> {
                        authService.resetLockout()
                        pendingAuthCallback = null
                        _uiState.update {
                            it.copy(
                                activeChallenge = null,
                                authErrorMessage = null,
                                isDecoyMode = true,
                                isVaultUnlocked = true,
                                vaultFolderId = null,
                                currentTab = MainTab.BOVEDA,
                                openTabs = (it.openTabs + MainTab.BOVEDA).distinct()
                            )
                        }
                        return@launch
                    }
                    CredentialVerifyResult.INVALID -> {
                        if (securitySettings.value.lockoutEnabled) {
                            val st = authService.recordFailedAttempt()
                            _uiState.update { it.copy(authErrorMessage = formatAttemptError(st)) }
                        } else {
                            _uiState.update { it.copy(authErrorMessage = "PIN o contraseña incorrectos") }
                        }
                        return@launch
                    }
                }
            }

            val valid = if (challenge.folderId != null && challenge.useCustomFolderCredential) {
                authService.verifyFolderCredential(challenge.folderId, secret)
            } else {
                authService.verifyGlobalCredential(secret)
            }

            if (valid) {
                authService.resetLockout()
                val callback = pendingAuthCallback
                pendingAuthCallback = null
                _uiState.update { it.copy(activeChallenge = null, authErrorMessage = null) }
                callback?.invoke()
            } else {
                if (securitySettings.value.lockoutEnabled) {
                    val st = authService.recordFailedAttempt()
                    _uiState.update { it.copy(authErrorMessage = formatAttemptError(st)) }
                } else {
                    _uiState.update { it.copy(authErrorMessage = "PIN o contraseña incorrectos") }
                }
            }
        }
    }

    private fun formatAttemptError(state: LockoutState): String {
        return if (state.lockoutUntilMs > System.currentTimeMillis()) {
            val secs = ((state.lockoutUntilMs - System.currentTimeMillis() + 999L) / 1000L).toInt()
            "Bloqueo temporal activado (${secs}s)"
        } else {
            "PIN o contraseña incorrectos (${state.failedAttempts}/5)"
        }
    }

    fun launchChallengeBiometric(activity: FragmentActivity) {
        if (_uiState.value.lockoutRemainingSeconds > 0) return
        val challenge = _uiState.value.activeChallenge ?: return
        if (!challenge.allowBiometric) return
        authService.launchBiometricPrompt(
            activity = activity,
            title = challenge.title,
            subtitle = challenge.subtitle,
            onSuccess = {
                viewModelScope.launch { authService.resetLockout() }
                val callback = pendingAuthCallback
                pendingAuthCallback = null
                _uiState.update { it.copy(activeChallenge = null, authErrorMessage = null) }
                callback?.invoke()
            },
            onError = { msg ->
                _uiState.update { it.copy(authErrorMessage = msg) }
            }
        )
    }

    fun dismissChallenge() {
        pendingAuthCallback = null
        _uiState.update { it.copy(activeChallenge = null, authErrorMessage = null) }
    }

    // --- Explorer, Favorites & Tags ---

    fun openCategoryFromHome(category: FileCategory) {
        _uiState.update {
            it.copy(
                currentTab = MainTab.EXPLORAR,
                activeCategoryFilter = category,
                selectedTagFilter = null,
                favoritesOnlyFilter = false,
                explorerFolderId = null,
                searchQuery = "",
                selectedIds = emptySet()
            )
        }
    }

    fun openFavoritesFromHome() {
        _uiState.update {
            it.copy(
                currentTab = MainTab.EXPLORAR,
                activeCategoryFilter = null,
                selectedTagFilter = null,
                favoritesOnlyFilter = true,
                explorerFolderId = null,
                searchQuery = "",
                selectedIds = emptySet()
            )
        }
    }

    fun toggleTagFilter(tag: ColorTag?) {
        _uiState.update {
            it.copy(
                selectedTagFilter = if (it.selectedTagFilter == tag) null else tag,
                favoritesOnlyFilter = false
            )
        }
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(favoritesOnlyFilter = !it.favoritesOnlyFilter) }
    }

    fun clearCategoryFilter() {
        _uiState.update {
            it.copy(
                activeCategoryFilter = null,
                selectedTagFilter = null,
                favoritesOnlyFilter = false
            )
        }
    }

    fun toggleFavorite(entry: FileEntryEntity) {
        viewModelScope.launch {
            fileService.toggleFavorite(entry.id)
            _uiState.update {
                it.copy(
                    statusMessage = if (!entry.isFavorite) "Añadido a Favoritos" else "Quitado de Favoritos"
                )
            }
        }
    }

    fun setColorTag(entry: FileEntryEntity, tag: ColorTag?) {
        viewModelScope.launch {
            fileService.setColorTag(entry.id, tag)
            _uiState.update {
                it.copy(
                    statusMessage = if (tag != null) "Etiqueta «${tag.labelEs}» aplicada" else "Etiqueta eliminada"
                )
            }
        }
    }

    fun openExplorerFolder(folder: FileEntryEntity) {
        if (!folder.isFolder) return
        if (folder.isLocked) {
            viewModelScope.launch {
                val custom = if (folder.useCustomLock) authService.getFolderLock(folder.id) else null
                val customMethod = custom?.let { m -> AuthMethod.entries.find { it.name == m.method } }
                requestAuth(
                    challenge = AuthChallenge(
                        target = AuthChallengeTarget.FOLDER_OPEN,
                        title = "Carpeta protegida: ${folder.name}",
                        subtitle = if (custom != null) "Introduce el PIN o contraseña de esta carpeta" else "Autentícate para abrir esta carpeta",
                        folderId = folder.id,
                        useCustomFolderCredential = custom != null,
                        customMethod = customMethod,
                        allowBiometric = custom == null && securitySettings.value.biometricEnabled
                    )
                ) {
                    if (folder.id.startsWith("real_")) {
                        viewModelScope.launch { fileService.syncRealDirectory(folder) }
                    }
                    _uiState.update {
                        it.copy(
                            explorerFolderId = folder.id,
                            activeCategoryFilter = null,
                            selectedIds = emptySet(),
                            unlockedFolderIdsSession = it.unlockedFolderIdsSession + folder.id
                        )
                    }
                }
            }
        } else {
            if (folder.id.startsWith("real_")) {
                viewModelScope.launch { fileService.syncRealDirectory(folder) }
            }
            _uiState.update {
                it.copy(
                    explorerFolderId = folder.id,
                    activeCategoryFilter = null,
                    selectedIds = emptySet()
                )
            }
        }
    }

    fun navigateExplorerToFolderId(folderId: String?) {
        _uiState.update {
            it.copy(
                explorerFolderId = folderId,
                activeCategoryFilter = null,
                selectedIds = emptySet()
            )
        }
    }

    fun navigateExplorerUp(): Boolean {
        val state = _uiState.value
        if (state.activeCategoryFilter != null || state.selectedTagFilter != null || state.favoritesOnlyFilter) {
            _uiState.update {
                it.copy(
                    activeCategoryFilter = null,
                    selectedTagFilter = null,
                    favoritesOnlyFilter = false
                )
            }
            return true
        }
        val currentId = state.explorerFolderId ?: return false
        val parentId = allFiles.value.find { it.id == currentId }?.parentId
        _uiState.update { it.copy(explorerFolderId = parentId, selectedIds = emptySet()) }
        return true
    }

    fun openVaultFolder(folder: FileEntryEntity) {
        if (!folder.isFolder) return
        _uiState.update { it.copy(vaultFolderId = folder.id, selectedIds = emptySet()) }
    }

    fun navigateVaultToFolderId(folderId: String?) {
        _uiState.update { it.copy(vaultFolderId = folderId, selectedIds = emptySet()) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSort(field: SortField) {
        var savedField = SortField.DEFAULT
        var savedAscending = true
        _uiState.update { state ->
            val next = if (field == SortField.DEFAULT) {
                SortField.DEFAULT to true
            } else if (state.sortField == field) {
                field to !state.sortAscending
            } else {
                val defaultAsc = when (field) {
                    SortField.DATE, SortField.SIZE -> false // Newest / largest first by default
                    SortField.DEFAULT, SortField.NAME, SortField.TYPE -> true
                }
                field to defaultAsc
            }
            savedField = next.first
            savedAscending = next.second
            state.copy(sortField = savedField, sortAscending = savedAscending)
        }
        viewModelScope.launch {
            authService.setSortPreference(savedField, savedAscending)
        }
    }

    fun toggleViewMode() {
        _uiState.update {
            it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
        }
    }

    fun toggleSelection(id: String) {
        _uiState.update { state ->
            val next = if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id
            state.copy(selectedIds = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun selectAllVisible(ids: List<String>) {
        _uiState.update { it.copy(selectedIds = ids.toSet()) }
    }

    fun selectInterval(visibleIds: List<String>) {
        _uiState.update { state ->
            val indices = visibleIds.mapIndexedNotNull { index, id -> if (id in state.selectedIds) index else null }
            if (indices.size < 2) {
                state
            } else {
                val minIdx = indices.min()
                val maxIdx = indices.max()
                val rangeIds = visibleIds.subList(minIdx, maxIdx + 1).toSet()
                state.copy(selectedIds = state.selectedIds + rangeIds)
            }
        }
    }

    // --- File Operations & Text Editor ---

    fun openNewTextEditor(inVault: Boolean) {
        val parentId = if (inVault) _uiState.value.vaultFolderId else _uiState.value.explorerFolderId
        val parentLocked = parentId != null && allFiles.value.find { it.id == parentId }?.isLocked == true
        _uiState.update {
            it.copy(
                editorTarget = TextEditorTarget(
                    existingEntry = null,
                    initialName = "Nota_${System.currentTimeMillis() / 1000}.txt",
                    initialContent = "",
                    inVault = inVault,
                    parentId = parentId,
                    isProtectedContext = inVault || parentLocked
                )
            )
        }
    }

    fun openEditTextFile(entry: FileEntryEntity) {
        val text = fileService.readTextPreview(entry)
        val parentLocked = entry.parentId != null && allFiles.value.find { it.id == entry.parentId }?.isLocked == true
        _uiState.update {
            it.copy(
                previewEntry = null,
                editorTarget = TextEditorTarget(
                    existingEntry = entry,
                    initialName = entry.name,
                    initialContent = text,
                    inVault = entry.inVault,
                    parentId = entry.parentId,
                    isProtectedContext = entry.inVault || parentLocked
                )
            )
        }
    }

    fun closeTextEditor() {
        _uiState.update { it.copy(editorTarget = null) }
    }

    fun saveTextEditor(
        name: String,
        content: String,
        encryptAsMgenc: Boolean,
        encryptionPassword: String?
    ) {
        val target = _uiState.value.editorTarget ?: return
        viewModelScope.launch {
            val saved = fileService.createOrUpdateTextFile(
                existingId = target.existingEntry?.id,
                name = name,
                content = content,
                parentId = target.parentId,
                inVault = target.inVault,
                storageSource = _uiState.value.selectedStorageSource,
                isDecoy = _uiState.value.isDecoyMode && target.inVault
            )
            if (encryptAsMgenc && !encryptionPassword.isNullOrBlank()) {
                fileService.encryptFileToMgenc(saved.id, encryptionPassword)
            }
            if (!target.inVault) refreshAllRecentFiles()
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    editorTarget = null,
                    statusMessage = if (encryptAsMgenc && !encryptionPassword.isNullOrBlank()) {
                        "Nota guardada y cifrada con AES-256-GCM"
                    } else {
                        "Archivo \"${saved.name}\" guardado"
                    }
                )
            }
        }
    }

    fun createFolder(name: String, inVault: Boolean) {
        viewModelScope.launch {
            val parentId = if (inVault) _uiState.value.vaultFolderId else _uiState.value.explorerFolderId
            try {
                fileService.createFolder(
                    name = name,
                    parentId = parentId,
                    inVault = inVault,
                    storageSource = _uiState.value.selectedStorageSource,
                    isDecoy = _uiState.value.isDecoyMode && inVault
                )
                if (!inVault) refreshCurrentExplorerDirectory()
                _uiState.update { it.copy(statusMessage = "Carpeta \"$name\" creada") }
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudo crear la carpeta \"$name\"")
            }
        }
    }

    fun importUris(uris: List<Uri>, inVault: Boolean) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val parentId = if (inVault) _uiState.value.vaultFolderId else _uiState.value.explorerFolderId
            var ok = 0
            uris.forEach { uri ->
                if (fileService.importFromUri(
                        uri = uri,
                        parentId = parentId,
                        inVault = inVault,
                        storageSource = _uiState.value.selectedStorageSource,
                        isDecoy = _uiState.value.isDecoyMode && inVault
                    ).isSuccess
                ) ok++
            }
            if (!inVault) {
                refreshCurrentExplorerDirectory()
                refreshAllRecentFiles()
            }
            refreshStorageStats()
            _uiState.update {
                it.copy(statusMessage = "Importados $ok archivo(s) al almacenamiento seguro")
            }
        }
    }

    fun renameEntryWithGuard(entry: FileEntryEntity, newName: String) {
        runWithFolderGuardIfNeeded(entry, "Renombrar carpeta protegida") {
            viewModelScope.launch {
                fileService.renameEntry(entry.id, newName)
                _uiState.update { it.copy(statusMessage = "Renombrado a \"$newName\"") }
            }
        }
    }

    fun setClipboard(ids: List<String>, mode: ClipboardMode) {
        if (ids.isEmpty()) return
        val lockedFolders = allFiles.value.filter { it.id in ids && it.isFolder && it.isLocked }
        if (mode == ClipboardMode.MOVE && lockedFolders.isNotEmpty()) {
            val firstLocked = lockedFolders.first()
            runWithFolderGuardIfNeeded(firstLocked, "Mover carpeta protegida") {
                applyClipboard(ids, mode)
            }
        } else {
            applyClipboard(ids, mode)
        }
    }

    private fun applyClipboard(ids: List<String>, mode: ClipboardMode) {
        val label = if (mode == ClipboardMode.COPY) {
            "${ids.size} elemento(s) listo(s) para copiar"
        } else {
            "${ids.size} elemento(s) listo(s) para mover"
        }
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(ids, mode, label),
                selectedIds = emptySet(),
                statusMessage = label
            )
        }
    }

    fun pasteClipboard(targetParentId: String?, targetInVault: Boolean) {
        val clip = _uiState.value.clipboard ?: return
        viewModelScope.launch {
            try {
                if (clip.mode == ClipboardMode.COPY) {
                    fileService.copyEntries(clip.ids, targetParentId, targetInVault)
                    _uiState.update { it.copy(clipboard = null, statusMessage = "Copia completada") }
                } else {
                    fileService.moveEntries(clip.ids, targetParentId, targetInVault)
                    _uiState.update { it.copy(clipboard = null, statusMessage = "Elementos movidos") }
                }
                refreshCurrentExplorerDirectory()
                refreshAllRecentFiles()
                refreshStorageStats()
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudo completar la operación")
            }
        }
    }

    fun cancelClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun moveEntriesToFolderDirect(ids: List<String>, targetParentId: String?, targetInVault: Boolean, copyInstead: Boolean = false) {
        viewModelScope.launch {
            try {
                if (copyInstead) {
                    fileService.copyEntries(ids, targetParentId, targetInVault)
                    _uiState.update {
                        it.copy(
                            selectedIds = emptySet(),
                            statusMessage = if (targetInVault) "Copiado a la Bóveda privada" else "Elementos copiados"
                        )
                    }
                } else {
                    fileService.moveEntries(ids, targetParentId, targetInVault)
                    _uiState.update {
                        it.copy(
                            selectedIds = emptySet(),
                            statusMessage = if (targetInVault) "Movido y ocultado en la Bóveda privada" else "Elementos movidos"
                        )
                    }
                }
                refreshCurrentExplorerDirectory()
                refreshAllRecentFiles()
                refreshStorageStats()
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudo mover o copiar los elementos")
            }
        }
    }

    fun restoreFromVault(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val count = fileService.restoreFromVault(ids)
                refreshCurrentExplorerDirectory()
                refreshAllRecentFiles()
                refreshStorageStats()
                _uiState.update {
                    it.copy(
                        selectedIds = emptySet(),
                        statusMessage = if (count == 1) "Restaurado fuera de la Bóveda" else "Restaurados $count elementos fuera de la Bóveda"
                    )
                }
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudo sacar de la Bóveda")
            }
        }
    }

    fun bulkRename(ids: List<String>, baseName: String, prefix: String, suffix: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = fileService.bulkRename(ids, baseName, prefix, suffix)
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    statusMessage = "Renombrados $count elemento(s)"
                )
            }
        }
    }

    fun pinShortcuts(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            fileService.setEntriesFavorite(ids, true)
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    statusMessage = "${ids.size} elemento(s) añadidos al acceso directo"
                )
            }
        }
    }

    fun hideEntries(ids: List<String>, hidden: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            fileService.setEntriesHidden(ids, hidden)
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    statusMessage = if (hidden) {
                        "${ids.size} elemento(s) ocultados (solo visibles en Bóveda)"
                    } else {
                        "${ids.size} elemento(s) visibles de nuevo"
                    }
                )
            }
        }
    }

    fun createPdfFromSelectedImages(imageIds: List<String>, pdfName: String, inVault: Boolean) {
        if (imageIds.isEmpty()) return
        val parentId = if (inVault) _uiState.value.vaultFolderId else _uiState.value.explorerFolderId
        viewModelScope.launch {
            val res = fileService.createPdfFromImages(
                imageIds = imageIds,
                pdfName = pdfName,
                targetParentId = parentId,
                inVault = inVault,
                storageSource = _uiState.value.selectedStorageSource,
                isDecoy = _uiState.value.isDecoyMode && inVault
            )
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    statusMessage = res.fold(
                        onSuccess = { pdf -> "PDF creado: ${pdf.name}" },
                        onFailure = { e -> e.message ?: "No se pudo generar el PDF" }
                    )
                )
            }
        }
    }

    fun undoLastTrashMove() {
        val ids = _uiState.value.lastTrashedUndoIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            fileService.restoreFromTrash(ids)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    lastTrashedUndoIds = emptyList(),
                    statusMessage = "Restaurados ${ids.size} elemento(s)"
                )
            }
        }
    }

    fun clearTrashUndo() {
        if (_uiState.value.lastTrashedUndoIds.isNotEmpty()) {
            _uiState.update { it.copy(lastTrashedUndoIds = emptyList()) }
        }
    }

    fun deleteEntries(ids: List<String>, permanently: Boolean) {
        if (ids.isEmpty()) return
        val entries = allFiles.value.filter { it.id in ids }
        val lockedFolder = entries.firstOrNull { it.isFolder && it.isLocked }
        val executeDelete: () -> Unit = {
            viewModelScope.launch {
                try {
                    if (permanently) {
                        fileService.permanentlyDelete(ids)
                        _uiState.update {
                            it.copy(
                                selectedIds = emptySet(),
                                lastTrashedUndoIds = emptyList(),
                                statusMessage = "Eliminado definitivamente con sobrescritura segura"
                            )
                        }
                    } else {
                        fileService.moveToTrash(ids)
                        _uiState.update {
                            it.copy(
                                selectedIds = emptySet(),
                                lastTrashedUndoIds = ids,
                                statusMessage = "Movido a la Papelera (${ids.size})"
                            )
                        }
                    }
                    refreshCurrentExplorerDirectory()
                    refreshStorageStats()
                } catch (e: Throwable) {
                    handleStorageOperationError(e, "No se pudo eliminar el elemento")
                }
            }
        }

        if (lockedFolder != null) {
            runWithFolderGuardIfNeeded(lockedFolder, "Eliminar carpeta protegida", executeDelete)
        } else {
            executeDelete()
        }
    }

    // --- Cleanup & Duplicates ---

    fun openCleanupDialog(thresholdBytes: Long = _uiState.value.largeThresholdBytes) {
        _uiState.update { it.copy(showCleanupDialog = true, largeThresholdBytes = thresholdBytes, isScanningCleanup = true) }
        viewModelScope.launch {
            val res = fileService.scanCleanupCandidates(thresholdBytes)
            _uiState.update { it.copy(cleanupScanResult = res, isScanningCleanup = false) }
        }
    }

    fun closeCleanupDialog() {
        _uiState.update { it.copy(showCleanupDialog = false) }
    }

    fun sendCleanupItemsToTrash(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                fileService.moveToTrash(ids)
                refreshCurrentExplorerDirectory()
                val res = fileService.scanCleanupCandidates(_uiState.value.largeThresholdBytes)
                refreshStorageStats()
                _uiState.update {
                    it.copy(
                        cleanupScanResult = res,
                        statusMessage = "${ids.size} elemento(s) enviado(s) a la Papelera"
                    )
                }
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudieron mover los elementos a la Papelera")
            }
        }
    }

    // --- Encrypted .mgbak Backup & .mgenc Packages & Integrity ---

    fun exportEncryptedBackup(password: String, externalUri: Uri?) {
        viewModelScope.launch {
            val res = fileService.exportEncryptedBackup(password, securitySettings.value, externalUri)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { f -> "Respaldo cifrado guardado: ${f.name}" },
                        onFailure = { e -> "Error al exportar respaldo: ${e.message}" }
                    )
                )
            }
        }
    }

    fun restoreEncryptedBackupFromUri(uri: Uri, password: String) {
        viewModelScope.launch {
            val res = fileService.restoreEncryptedBackupFromUri(uri, password)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { s -> "Restaurados ${s.restoredItemsCount} elemento(s) desde respaldo .mgbak" },
                        onFailure = { "Contraseña incorrecta o archivo .mgbak dañado" }
                    )
                )
            }
        }
    }

    fun restoreEncryptedBackupFromEntry(entry: FileEntryEntity, password: String) {
        viewModelScope.launch {
            val res = fileService.restoreEncryptedBackupFromEntry(entry, password)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { s -> "Restaurados ${s.restoredItemsCount} elemento(s) desde ${entry.name}" },
                        onFailure = { "Contraseña incorrecta o archivo .mgbak dañado" }
                    )
                )
            }
        }
    }

    fun encryptFileToMgenc(entry: FileEntryEntity, password: String) {
        viewModelScope.launch {
            val res = fileService.encryptFileToMgenc(entry.id, password)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { f -> "Paquete cifrado creado: ${f.name}" },
                        onFailure = { e -> "No se pudo cifrar: ${e.message}" }
                    )
                )
            }
        }
    }

    fun decryptMgencFile(entry: FileEntryEntity, password: String) {
        viewModelScope.launch {
            val res = fileService.decryptMgencFile(entry.id, password)
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { f -> "Descifrado correctamente: ${f.name}" },
                        onFailure = { "Contraseña incorrecta o etiqueta GCM inválida" }
                    )
                )
            }
        }
    }

    fun verifyEntryIntegrity(entry: FileEntryEntity, password: String? = null) {
        viewModelScope.launch {
            val result = fileService.verifyFileIntegrity(entry, password)
            _uiState.update { it.copy(integrityResult = result) }
        }
    }

    // --- Wi-Fi Transfer Server ---

    fun openWifiTransferDialog() {
        _uiState.update { it.copy(showWifiDialog = true) }
    }

    fun closeWifiTransferDialog() {
        _uiState.update { it.copy(showWifiDialog = false) }
    }

    fun toggleWifiServer() {
        if (wifiState.value.isRunning) {
            wifiTransferService.stopServer()
        } else {
            wifiTransferService.startServer(viewModelScope)
        }
    }

    fun generateWifiQrBitmap(url: String): Bitmap? = wifiTransferService.generateQrBitmap(url)

    override fun onCleared() {
        super.onCleared()
        wifiTransferService.stopServer()
    }

    // --- Folder Security (Lock & Hide) ---

    fun lockFolder(
        folder: FileEntryEntity,
        useCustomSecret: Boolean,
        customSecret: String?,
        customMethod: AuthMethod?
    ) {
        viewModelScope.launch {
            if (useCustomSecret && !customSecret.isNullOrBlank() && customMethod != null) {
                authService.setFolderCustomCredential(folder.id, customSecret, customMethod)
                fileService.setFolderSecurity(folder.id, locked = true, useCustomLock = true)
            } else {
                authService.removeFolderCustomCredential(folder.id)
                fileService.setFolderSecurity(folder.id, locked = true, useCustomLock = false)
            }
            _uiState.update {
                it.copy(
                    unlockedFolderIdsSession = it.unlockedFolderIdsSession - folder.id,
                    statusMessage = "Carpeta \"${folder.name}\" bloqueada"
                )
            }
        }
    }

    fun unlockAndRemoveFolderLock(folder: FileEntryEntity) {
        runWithFolderGuardIfNeeded(folder, "Quitar bloqueo de carpeta") {
            viewModelScope.launch {
                authService.removeFolderCustomCredential(folder.id)
                fileService.setFolderSecurity(folder.id, locked = false, useCustomLock = false)
                _uiState.update { it.copy(statusMessage = "Bloqueo eliminado de \"${folder.name}\"") }
            }
        }
    }

    fun toggleFolderHidden(folder: FileEntryEntity, hidden: Boolean) {
        val apply = {
            viewModelScope.launch {
                fileService.setFolderSecurity(
                    folderId = folder.id,
                    locked = if (hidden) true else folder.isLocked,
                    hidden = hidden,
                    useCustomLock = folder.useCustomLock
                )
                _uiState.update {
                    it.copy(
                        statusMessage = if (hidden) {
                            "Carpeta ocultada. Solo visible desde la Bóveda"
                        } else {
                            "Carpeta visible de nuevo en Explorar"
                        }
                    )
                }
            }
        }
        if (folder.isLocked) {
            runWithFolderGuardIfNeeded(folder, if (hidden) "Ocultar carpeta" else "Mostrar carpeta") {
                apply()
            }
        } else {
            apply()
        }
    }

    // --- Trash Operations ---

    fun restoreFromTrash(ids: List<String>) {
        viewModelScope.launch {
            try {
                fileService.restoreFromTrash(ids)
                refreshCurrentExplorerDirectory()
                refreshStorageStats()
                _uiState.update { it.copy(statusMessage = "Restaurado en su ubicación original") }
            } catch (e: Throwable) {
                handleStorageOperationError(e, "No se pudo restaurar de la Papelera")
            }
        }
    }

    fun permanentlyDeleteTrashItem(entry: FileEntryEntity) {
        val execute = {
            viewModelScope.launch {
                try {
                    fileService.permanentlyDelete(listOf(entry.id))
                    refreshCurrentExplorerDirectory()
                    refreshStorageStats()
                    _uiState.update {
                        it.copy(statusMessage = "\"${entry.name}\" sobrescrito y eliminado definitivamente")
                    }
                } catch (e: Throwable) {
                    handleStorageOperationError(e, "No se pudo eliminar definitivamente \"${entry.name}\"")
                }
            }
        }
        if (securitySettings.value.protectTrash) {
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.TRASH_PERMANENT_DELETE,
                    title = "Confirmar borrado definitivo",
                    subtitle = "Autentícate para sobrescribir y destruir \"${entry.name}\""
                )
            ) { execute() }
        } else {
            execute()
        }
    }

    fun emptyTrash() {
        val execute = {
            viewModelScope.launch {
                try {
                    fileService.emptyTrash()
                    refreshCurrentExplorerDirectory()
                    refreshStorageStats()
                    _uiState.update {
                        it.copy(statusMessage = "Papelera vaciada con borrado seguro")
                    }
                } catch (e: Throwable) {
                    handleStorageOperationError(e, "No se pudo vaciar la Papelera")
                }
            }
        }
        if (securitySettings.value.protectTrash) {
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.TRASH_EMPTY,
                    title = "Vaciar Papelera Segura",
                    subtitle = "Autentícate para sobrescribir todos los archivos de la papelera"
                )
            ) { execute() }
        } else {
            execute()
        }
    }

    // --- Universal Archives & ZIP ---

    fun openArchiveExplorer(entry: FileEntryEntity?, password: String? = null) {
        _uiState.update {
            it.copy(
                showArchiveModal = true,
                archiveTargetEntry = entry,
                archiveInspection = null,
                archiveProgress = null,
                archiveProgressLabel = null,
                archiveError = null
            )
        }
        if (entry != null) {
            inspectSelectedArchive(entry, password)
        }
    }

    fun closeArchiveExplorer() {
        _uiState.update {
            it.copy(
                showArchiveModal = false,
                archiveTargetEntry = null,
                archiveInspection = null,
                archiveProgress = null,
                archiveProgressLabel = null,
                archiveError = null
            )
        }
    }

    fun inspectSelectedArchive(entry: FileEntryEntity, password: String? = null) {
        _uiState.update { it.copy(isInspectingArchive = true, archiveTargetEntry = entry, archiveError = null) }
        viewModelScope.launch {
            val res = fileService.inspectArchiveEntry(entry, password)
            _uiState.update { state ->
                res.fold(
                    onSuccess = { insp ->
                        state.copy(
                            isInspectingArchive = false,
                            archiveInspection = insp,
                            archiveError = null
                        )
                    },
                    onFailure = { e ->
                        state.copy(
                            isInspectingArchive = false,
                            archiveError = e.message ?: "No se pudo leer el archivo comprimido"
                        )
                    }
                )
            }
        }
    }

    fun extractArchive(
        entry: FileEntryEntity,
        mode: ArchiveExtractMode,
        customParentId: String? = null,
        customInVault: Boolean = false,
        selectedPaths: Set<String>? = null,
        password: String? = null
    ) {
        extractionJob?.cancel()
        val actionLabel = when (mode) {
            ArchiveExtractMode.SAME_FOLDER -> "Extrayendo ${entry.name} aquí..."
            ArchiveExtractMode.SUBFOLDER -> "Extrayendo ${entry.name} en carpeta..."
            ArchiveExtractMode.CUSTOM_DESTINATION -> "Extrayendo ${entry.name}..."
        }
        _uiState.update {
            it.copy(
                archiveProgress = 0.04f,
                archiveProgressLabel = actionLabel,
                archiveError = null
            )
        }
        extractionJob = viewModelScope.launch {
            try {
                val res = fileService.extractArchiveEntry(
                    entryId = entry.id,
                    mode = mode,
                    customTargetParentId = customParentId,
                    customTargetInVault = customInVault,
                    selectedPaths = selectedPaths,
                    password = password,
                    archiveEntryFallback = entry,
                    onProgress = { p -> _uiState.update { it.copy(archiveProgress = p) } }
                )
                refreshCurrentExplorerDirectory()
                refreshStorageStats()
                if (res.isSuccess) {
                    refreshAllRecentFiles()
                }
                _uiState.update { state ->
                    res.fold(
                        onSuccess = { extractRes ->
                            state.copy(
                                selectedIds = emptySet(),
                                archiveProgress = null,
                                archiveProgressLabel = null,
                                archiveError = null,
                                statusMessage = "Extraído(s) ${extractRes.extractedCount} archivo(s) en ${extractRes.destinationPath}"
                            )
                        },
                        onFailure = { e ->
                            val isPerm = e is AllFilesAccessRequiredException
                            val msg = if (isPerm) {
                                "Se requiere Acceso a todos los archivos"
                            } else {
                                e.localizedMessage ?: e.message ?: "Error al descomprimir (verifica la contraseña)"
                            }
                            state.copy(
                                archiveProgress = null,
                                archiveProgressLabel = null,
                                archiveError = msg,
                                statusMessage = msg,
                                openAllFilesAccessEvent = if (isPerm) state.openAllFilesAccessEvent + 1 else state.openAllFilesAccessEvent
                            )
                        }
                    )
                }
            } catch (_: CancellationException) {
                refreshCurrentExplorerDirectory()
                _uiState.update {
                    it.copy(
                        archiveProgress = null,
                        archiveProgressLabel = null,
                        archiveError = null,
                        statusMessage = "Extracción cancelada (archivos parciales eliminados)"
                    )
                }
            } finally {
                extractionJob = null
            }
        }
    }

    fun compressEntriesToZip(
        ids: List<String>,
        zipName: String,
        inVault: Boolean,
        level: ZipCompressionLevel = ZipCompressionLevel.NORMAL,
        password: String? = null
    ) {
        _uiState.update { it.copy(archiveProgress = 0.1f, archiveProgressLabel = "Comprimiendo en $zipName...") }
        viewModelScope.launch {
            val parentId = if (inVault) _uiState.value.vaultFolderId else _uiState.value.explorerFolderId
            val res = fileService.compressToZipAdvanced(
                ids = ids,
                archiveName = zipName,
                targetParentId = parentId,
                inVault = inVault,
                level = level,
                password = password,
                onProgress = { p -> _uiState.update { it.copy(archiveProgress = p) } }
            )
            refreshStorageStats()
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    archiveProgress = null,
                    archiveProgressLabel = null,
                    statusMessage = res.fold(
                        onSuccess = { z -> "Comprimido en ${z.name}" },
                        onFailure = { e -> "Error al comprimir: ${e.message}" }
                    )
                )
            }
        }
    }

    fun extractZip(entry: FileEntryEntity) {
        openArchiveExplorer(entry)
    }

    // --- Home Tool Modals ---

    fun openSenderModal() { _uiState.update { it.copy(showSenderModal = true) } }
    fun closeSenderModal() { _uiState.update { it.copy(showSenderModal = false) } }

    // --- Direct LAN Radar Send / Receive ---

    fun openDirectRadar(
        files: List<FileEntryEntity> = emptyList(),
        mode: DirectRadarMode = DirectRadarMode.SEND
    ) {
        val shareable = files.filter { !it.isFolder && !it.inTrash }
        _uiState.update {
            it.copy(
                showSenderModal = false,
                showDirectRadar = true,
                directRadarQueuedFiles = shareable
            )
        }
        directTransferService?.start(viewModelScope, mode)
    }

    fun closeDirectRadar() {
        directTransferService?.stop()
        _uiState.update { it.copy(showDirectRadar = false) }
    }

    fun setDirectRadarQueuedFiles(files: List<FileEntryEntity>) {
        _uiState.update { it.copy(directRadarQueuedFiles = files.filter { f -> !f.isFolder && !f.inTrash }) }
    }

    fun switchDirectRadarMode(mode: DirectRadarMode) {
        directTransferService?.switchMode(viewModelScope, mode)
    }

    fun sendDirectToPeer(peer: DiscoveredPeer) {
        val queued = _uiState.value.directRadarQueuedFiles
        if (queued.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Primero elige al menos un archivo para enviar") }
            return
        }
        directTransferService?.sendFilesToPeer(viewModelScope, peer, queued)
    }

    fun cancelDirectTransfer() {
        directTransferService?.cancelActiveTransfer()
    }

    fun clearDirectFeedback() {
        directTransferService?.clearFeedback()
    }

    fun openNetworkModal() { _uiState.update { it.copy(showNetworkModal = true) } }
    fun closeNetworkModal() { _uiState.update { it.copy(showNetworkModal = false) } }

    fun openAllToolsModal() { _uiState.update { it.copy(showAllToolsModal = true) } }
    fun closeAllToolsModal() { _uiState.update { it.copy(showAllToolsModal = false) } }

    fun openRecentFilesScreen() {
        _uiState.update { it.copy(showRecentFilesScreen = true) }
        refreshAllRecentFiles()
    }

    fun refreshAllRecentFiles() {
        recentScanJob?.cancel()
        recentScanJob = viewModelScope.launch {
            _isScanningRecentFiles.value = true
            try {
                withTimeoutOrNull(4_500L) {
                    val scanned = fileService.scanAllRecentRealFiles(allFiles.value)
                    _fullRecentFiles.value = scanned
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Keep previously loaded items on transient read error
            } finally {
                _isScanningRecentFiles.value = false
            }
        }
    }

    fun closeRecentFilesScreen() {
        _uiState.update { it.copy(showRecentFilesScreen = false) }
    }

    // --- Share ---

    fun shareEntries(entries: List<FileEntryEntity>) {
        if (entries.any { it.inTrash }) {
            _uiState.update { it.copy(statusMessage = "No se pueden compartir elementos en la Papelera") }
            return
        }
        val filesOnly = entries.filter { !it.isFolder }
        if (filesOnly.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Selecciona al menos un archivo para compartir") }
            return
        }
        viewModelScope.launch {
            val res = shareService.shareEntries(filesOnly)
            if (res.isFailure) {
                val err = res.exceptionOrNull()
                val detail = err?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: err?.javaClass?.simpleName
                    ?: "error desconocido"
                _uiState.update { it.copy(statusMessage = "Error al compartir: $detail") }
            }
        }
    }

    fun clearShareHistory() {
        viewModelScope.launch { shareService.clearHistory() }
    }

    // --- Preview & Details ---

    fun openPreview(entry: FileEntryEntity) {
        if (entry.inTrash) {
            _uiState.update { it.copy(statusMessage = "Restaura el archivo para previsualizarlo") }
            return
        }
        _uiState.update { it.copy(previewEntry = entry) }
    }

    fun closePreview() {
        _uiState.update { it.copy(previewEntry = null) }
    }

    fun readTextPreview(entry: FileEntryEntity): String = fileService.readTextPreview(entry)

    fun openDetails(entry: FileEntryEntity) {
        _uiState.update { it.copy(detailsEntry = entry, integrityResult = null) }
    }

    fun closeDetails() {
        _uiState.update { it.copy(detailsEntry = null, integrityResult = null) }
    }

    fun getReadablePath(entry: FileEntryEntity): String {
        val byId = allFiles.value.associateBy { it.id }
        return fileService.buildReadablePath(entry, byId)
    }

    // --- Settings & Updates ---

    fun updateCredential(secret: String, method: AuthMethod) {
        viewModelScope.launch {
            authService.setGlobalCredential(secret, method)
            _uiState.update { it.copy(statusMessage = "Credencial actualizada (${method.labelEs})") }
        }
    }

    suspend fun verifyCurrentCredential(secret: String): Boolean =
        authService.verifyGlobalCredential(secret)

    fun configureVaultPin(pin: String, method: AuthMethod) {
        viewModelScope.launch {
            authService.setGlobalCredential(pin, method)
            authService.setProtectVault(true)
            authService.resetLockout()
            _uiState.update {
                it.copy(
                    statusMessage = "PIN de la Bóveda guardado (${method.labelEs})"
                )
            }
        }
    }

    fun disableVaultPin() {
        viewModelScope.launch {
            authService.setProtectVault(false)
            _uiState.update {
                it.copy(
                    isVaultUnlocked = true,
                    statusMessage = "PIN de la Bóveda desactivado"
                )
            }
        }
    }

    fun lockVault() {
        _uiState.update {
            it.copy(
                isVaultUnlocked = false,
                isDecoyMode = false,
                vaultFolderId = null,
                currentTab = MainTab.INICIO,
                selectedIds = emptySet(),
                statusMessage = "Bóveda cerrada y bloqueada"
            )
        }
    }

    fun setPanicCredential(secret: String, method: AuthMethod) {
        viewModelScope.launch {
            if (authService.verifyGlobalCredential(secret)) {
                _uiState.update { it.copy(statusMessage = "El PIN de pánico debe ser distinto al PIN principal") }
                return@launch
            }
            authService.setPanicCredential(secret, method)
            _uiState.update { it.copy(statusMessage = "PIN de pánico configurado (bóveda señuelo activa)") }
        }
    }

    fun clearPanicCredential() {
        viewModelScope.launch {
            authService.clearPanicCredential()
            _uiState.update { it.copy(statusMessage = "PIN de pánico desactivado") }
        }
    }

    fun setLockEnabled(enabled: Boolean) {
        val settings = securitySettings.value
        if (!enabled && settings.isLockEnabled && settings.hasCredentialConfigured) {
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.DISABLE_SECURITY,
                    title = "Desactivar bloqueo global",
                    subtitle = "Confirma tu PIN o contraseña actual para desactivar el bloqueo"
                )
            ) {
                viewModelScope.launch {
                    authService.setLockEnabled(false)
                    _uiState.update { it.copy(isAppUnlocked = true, statusMessage = "Bloqueo al abrir desactivado") }
                }
            }
            return
        }
        viewModelScope.launch {
            authService.setLockEnabled(enabled)
            _uiState.update {
                it.copy(
                    isAppUnlocked = if (!enabled) true else it.isAppUnlocked,
                    statusMessage = if (enabled) "Bloqueo al abrir activado" else "Bloqueo al abrir desactivado"
                )
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { authService.setBiometricEnabled(enabled) }
    }

    fun setAutoLockOnMinimize(enabled: Boolean) {
        viewModelScope.launch { authService.setAutoLockOnMinimize(enabled) }
    }

    fun setProtectVault(enabled: Boolean) {
        val settings = securitySettings.value
        if (!enabled && settings.protectVault && settings.hasCredentialConfigured) {
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.DISABLE_SECURITY,
                    title = "Quitar protección de Bóveda",
                    subtitle = "Confirma tu credencial para desactivar el bloqueo de la Bóveda"
                )
            ) {
                viewModelScope.launch {
                    authService.setProtectVault(false)
                    _uiState.update { it.copy(isVaultUnlocked = true, statusMessage = "Protección de Bóveda desactivada") }
                }
            }
            return
        }
        viewModelScope.launch {
            authService.setProtectVault(enabled)
            if (!enabled) _uiState.update { it.copy(isVaultUnlocked = true) }
        }
    }

    fun setProtectTrash(enabled: Boolean) {
        val settings = securitySettings.value
        if (!enabled && settings.protectTrash && settings.hasCredentialConfigured) {
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.DISABLE_SECURITY,
                    title = "Quitar protección de Papelera",
                    subtitle = "Confirma tu credencial para desactivar el bloqueo de la Papelera"
                )
            ) {
                viewModelScope.launch {
                    authService.setProtectTrash(false)
                    _uiState.update { it.copy(isTrashUnlocked = true, statusMessage = "Protección de Papelera desactivada") }
                }
            }
            return
        }
        viewModelScope.launch {
            authService.setProtectTrash(enabled)
            if (!enabled) _uiState.update { it.copy(isTrashUnlocked = true) }
        }
    }

    fun setLockoutEnabled(enabled: Boolean) {
        viewModelScope.launch { authService.setLockoutEnabled(enabled) }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { authService.setDarkThemeEnabled(enabled) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { authService.setAccentPalette(palette) }
    }

    fun toggleHideRecentThumbnails() {
        val next = !securitySettings.value.hideRecentThumbnails
        viewModelScope.launch { authService.setHideRecentThumbnails(next) }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch {
            authService.setBlockScreenshots(enabled)
            _uiState.update {
                it.copy(
                    statusMessage = if (enabled) {
                        "Protección FLAG_SECURE activada contra capturas"
                    } else {
                        "Bloqueo de capturas desactivado"
                    }
                )
            }
        }
    }

    fun setTrashAutoPurge(purge: TrashAutoPurge) {
        viewModelScope.launch {
            authService.setTrashAutoPurge(purge)
            fileService.purgeExpiredTrash(purge.days)
            _uiState.update { it.copy(statusMessage = "Autovaciado: ${purge.labelEs}") }
        }
    }

    fun setGithubRepo(owner: String, repo: String) {
        viewModelScope.launch {
            authService.setGithubRepo(owner, repo)
            _uiState.update { it.copy(statusMessage = "Repositorio de actualizaciones guardado") }
        }
    }

    fun checkForUpdates(
        silent: Boolean = false,
        ownerOverride: String? = null,
        repoOverride: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateError = null) }
            val settings = authService.getCurrentSettings()
            val owner = ownerOverride?.trim()?.ifEmpty { null } ?: settings.githubOwner
            val repo = repoOverride?.trim()?.ifEmpty { null } ?: settings.githubRepo
            if (ownerOverride != null || repoOverride != null) {
                authService.setGithubRepo(owner, repo)
            }
            val res = updateService.checkForUpdates(owner, repo)
            res.fold(
                onSuccess = { info ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateInfo = info,
                            updateError = null,
                            bannerDismissed = false,
                            statusMessage = if (!silent) {
                                if (info.hasUpdate) "Nueva versión disponible: ${info.latestVersion}"
                                else "Ya tienes la última versión (${info.currentVersion})"
                            } else it.statusMessage
                        )
                    }
                },
                onFailure = { error ->
                    val exactError = error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: error.javaClass.simpleName
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateInfo = null,
                            updateError = exactError,
                            statusMessage = if (!silent) exactError else it.statusMessage
                        )
                    }
                }
            )
        }
    }

    fun downloadUpdateApk(url: String) {
        if (url.isBlank()) {
            _uiState.update { state ->
                state.copy(statusMessage = "Este lanzamiento aún no contiene un archivo .apk adjunto")
            }
            return
        }
        runCatching { updateService.openApkDownload(url) }.onFailure { error ->
            val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "No se pudo abrir el enlace de descarga"
            _uiState.update { state -> state.copy(statusMessage = detail) }
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(bannerDismissed = true) }
    }

    fun lockAppNow() {
        _uiState.update {
            it.copy(
                isAppUnlocked = false,
                isVaultUnlocked = false,
                isDecoyMode = false,
                isTrashUnlocked = false,
                unlockedFolderIdsSession = emptySet()
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun runWithFolderGuardIfNeeded(
        folder: FileEntryEntity,
        title: String,
        onAuthorized: () -> Unit
    ) {
        if (!folder.isLocked) {
            onAuthorized()
            return
        }
        viewModelScope.launch {
            val custom = if (folder.useCustomLock) authService.getFolderLock(folder.id) else null
            val customMethod = custom?.let { m -> AuthMethod.entries.find { it.name == m.method } }
            requestAuth(
                AuthChallenge(
                    target = AuthChallengeTarget.FOLDER_ACTION,
                    title = title,
                    subtitle = "Autentícate para modificar \"${folder.name}\"",
                    folderId = folder.id,
                    useCustomFolderCredential = custom != null,
                    customMethod = customMethod,
                    allowBiometric = custom == null && securitySettings.value.biometricEnabled
                )
            ) {
                onAuthorized()
            }
        }
    }

    // --- Filtered views helpers ---

    fun getVisibleExplorerItems(
        all: List<FileEntryEntity>,
        folderId: String?,
        category: FileCategory?,
        tagFilter: ColorTag?,
        favoritesOnly: Boolean,
        storageSource: StorageSource,
        query: String,
        sortField: SortField,
        ascending: Boolean
    ): List<FileEntryEntity> {
        val byId = all.associateBy { it.id }

        fun isBlockedFromExplorer(item: FileEntryEntity): Boolean {
            if (item.inTrash || item.inVault || item.isDecoy) return true
            if (item.storageSource != storageSource.name) return true
            if (item.isHidden) return true
            var cur = item.parentId
            var guard = 0
            while (cur != null && guard < 32) {
                val p = byId[cur] ?: break
                if (p.inTrash || p.inVault || p.isHidden || p.isDecoy) return true
                if ((query.isNotBlank() || category != null || tagFilter != null || favoritesOnly) && p.isLocked) {
                    return true
                }
                cur = p.parentId
                guard++
            }
            return false
        }

        val filtered = when {
            query.isNotBlank() -> {
                val q = query.trim().lowercase()
                all.filter { item ->
                    !isBlockedFromExplorer(item) && item.name.lowercase().contains(q)
                }
            }
            favoritesOnly -> {
                all.filter { item -> !isBlockedFromExplorer(item) && item.isFavorite }
            }
            tagFilter != null -> {
                all.filter { item -> !isBlockedFromExplorer(item) && item.colorTag == tagFilter.name }
            }
            category != null -> {
                all.filter { item ->
                    !isBlockedFromExplorer(item) && !item.isFolder && item.category == category.name
                }
            }
            else -> {
                all.filter { item ->
                    !isBlockedFromExplorer(item) && item.parentId == folderId
                }
            }
        }

        val folderSizes = if (sortField == SortField.SIZE) FileSortUtil.computeFolderSizeMap(all) else emptyMap()
        return sortEntries(filtered, sortField, ascending, folderSizes)
    }

    fun getVaultItems(
        all: List<FileEntryEntity>,
        vaultFolderId: String?,
        isDecoyMode: Boolean,
        sortField: SortField,
        ascending: Boolean
    ): List<FileEntryEntity> {
        val byId = all.associateBy { it.id }
        fun isNotInTrashChain(item: FileEntryEntity): Boolean {
            if (item.inTrash) return false
            var cur = item.parentId
            var guard = 0
            while (cur != null && guard < 32) {
                val p = byId[cur] ?: break
                if (p.inTrash) return false
                cur = p.parentId
                guard++
            }
            return true
        }

        val items = all.filter { item ->
            isNotInTrashChain(item) &&
                item.inVault &&
                item.isDecoy == isDecoyMode &&
                item.parentId == vaultFolderId
        }
        val folderSizes = if (sortField == SortField.SIZE) FileSortUtil.computeFolderSizeMap(all) else emptyMap()
        return sortEntries(items, sortField, ascending, folderSizes)
    }

    fun getHiddenFolders(all: List<FileEntryEntity>, isDecoyMode: Boolean): List<FileEntryEntity> {
        if (isDecoyMode) return emptyList()
        val byId = all.associateBy { it.id }
        return all.filter { item ->
            item.isHidden && !item.inTrash && !item.isDecoy && run {
                var cur = item.parentId
                var ok = true
                while (cur != null) {
                    val p = byId[cur]
                    if (p == null || p.inTrash) {
                        ok = false
                        break
                    }
                    cur = p.parentId
                }
                ok
            }
        }
    }

    fun getCategoryCounts(all: List<FileEntryEntity>): Map<FileCategory, Int> {
        val byId = all.associateBy { it.id }
        val counts = FileCategory.entries.associateWith { 0 }.toMutableMap()
        all.forEach { item ->
            if (item.isFolder || item.inTrash || item.inVault || item.isHidden || item.isDecoy) return@forEach
            var cur = item.parentId
            var blocked = false
            while (cur != null) {
                val p = byId[cur] ?: break
                if (p.inTrash || p.inVault || p.isHidden || p.isLocked || p.isDecoy) {
                    blocked = true
                    break
                }
                cur = p.parentId
            }
            if (!blocked) {
                val cat = FileCategory.entries.find { it.name == item.category } ?: FileCategory.OTHER
                counts[cat] = (counts[cat] ?: 0) + 1
            }
        }
        return counts
    }

    fun getFavoriteUnlockedItems(all: List<FileEntryEntity>): List<FileEntryEntity> {
        val byId = all.associateBy { it.id }
        return all.filter { item ->
            if (!item.isFavorite || item.inTrash || item.inVault || item.isHidden || item.isDecoy) return@filter false
            var cur = item.parentId
            while (cur != null) {
                val p = byId[cur] ?: break
                if (p.inTrash || p.inVault || p.isHidden || p.isLocked || p.isDecoy) return@filter false
                cur = p.parentId
            }
            true
        }.sortedWith { a, b ->
            val dateCmp = b.modifiedAt.compareTo(a.modifiedAt)
            if (dateCmp != 0) dateCmp else FileSortUtil.compareNamesEsNatural(a.name, b.name)
        }
    }

    fun getRecentUnlockedFiles(all: List<FileEntryEntity>): List<FileEntryEntity> {
        return filterRecentRealFiles(all, verifyOnDisk = false, limit = 12)
    }

    fun getCategoryStorageBreakdown(all: List<FileEntryEntity>): Map<FileCategory, Long> {
        val totals = FileCategory.entries.associateWith { 0L }.toMutableMap()
        all.filter { !it.isFolder && !it.inTrash && !it.inVault && !it.isHidden && !it.isDecoy }.forEach { item ->
            val cat = FileCategory.entries.find { it.name == item.category } ?: FileCategory.OTHER
            totals[cat] = (totals[cat] ?: 0L) + item.sizeBytes.coerceAtLeast(1L)
        }
        return totals
    }

    fun getAllArchiveFiles(all: List<FileEntryEntity>): List<FileEntryEntity> =
        all.filter { !it.isFolder && !it.inTrash && !it.inVault && !it.isHidden && !it.isDecoy && ArchiveService.isArchiveFilename(it.name) }
            .sortedWith { a, b ->
                val dateCmp = b.modifiedAt.compareTo(a.modifiedAt)
                if (dateCmp != 0) dateCmp else FileSortUtil.compareNamesEsNatural(a.name, b.name)
            }

    private fun sortEntries(
        items: List<FileEntryEntity>,
        field: SortField,
        ascending: Boolean,
        folderSizes: Map<String, Long> = emptyMap()
    ): List<FileEntryEntity> = FileSortUtil.sortEntries(items, field, ascending, folderSizes)

    companion object {
        /**
         * Default real ordering across Explorer and subfolders:
         * Folders first alphabetically A-Z (Spanish natural order),
         * then files ordered by modifiedAt descending (newest first).
         */
        fun sortExplorerDefault(items: List<FileEntryEntity>): List<FileEntryEntity> =
            FileSortUtil.sortExplorerDefault(items)

        fun isRealRecentFile(entry: FileEntryEntity, verifyOnDisk: Boolean = true): Boolean {
            if (entry.isFolder || entry.inTrash || entry.inVault || entry.isHidden || entry.isDecoy) return false
            if (entry.mimeType.equals("inode/directory", ignoreCase = true) ||
                entry.mimeType.equals("vnd.android.document/directory", ignoreCase = true)
            ) {
                return false
            }
            val path = entry.diskPath
            if (!path.isNullOrBlank()) {
                if (path.contains("${File.separator}migestor_vault${File.separator}") ||
                    path.endsWith("${File.separator}migestor_vault")
                ) {
                    return false
                }
                if (verifyOnDisk) {
                    val diskFile = File(path)
                    if (!diskFile.exists() || diskFile.isDirectory || !diskFile.isFile) {
                        return false
                    }
                }
            }
            return true
        }

        fun filterRecentRealFiles(
            all: List<FileEntryEntity>,
            verifyOnDisk: Boolean = true,
            limit: Int = Int.MAX_VALUE
        ): List<FileEntryEntity> {
            val byId = all.associateBy { it.id }
            val filtered = all.asSequence()
                .filter { item ->
                    if (!isRealRecentFile(item, verifyOnDisk = verifyOnDisk)) return@filter false
                    var cur = item.parentId
                    var guard = 0
                    while (cur != null && guard < 64) {
                        val p = byId[cur] ?: break
                        if (p.inTrash || p.inVault || p.isHidden || p.isLocked || p.isDecoy) {
                            return@filter false
                        }
                        cur = p.parentId
                        guard++
                    }
                    true
                }
                .map { item ->
                    val path = item.diskPath
                    if (verifyOnDisk && !path.isNullOrBlank()) {
                        val diskMod = File(path).lastModified()
                        if (diskMod > 0L && diskMod != item.modifiedAt) {
                            item.copy(modifiedAt = diskMod)
                        } else {
                            item
                        }
                    } else {
                        item
                    }
                }
                .sortedWith(
                    compareByDescending<FileEntryEntity> { it.modifiedAt }
                        .thenBy { it.name.lowercase() }
                )
            return if (limit == Int.MAX_VALUE) filtered.toList() else filtered.take(limit).toList()
        }
    }

    class Factory(
        private val authService: AuthService,
        private val fileService: FileService,
        private val shareService: ShareService,
        private val updateService: UpdateService,
        private val wifiTransferService: WifiTransferService,
        private val directTransferService: DirectTransferService? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MiGestorViewModel(
                authService = authService,
                fileService = fileService,
                shareService = shareService,
                updateService = updateService,
                wifiTransferService = wifiTransferService,
                directTransferService = directTransferService
            ) as T
        }
    }
}
