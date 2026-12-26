package com.example

import android.app.Activity
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.FileEntryEntity
import com.example.services.ArchiveService
import com.example.services.StoragePermissionHelper
import com.example.ui.components.AllToolsModal
import com.example.ui.components.ArchiveExplorerModal
import com.example.ui.components.AuthChallengeDialog
import com.example.ui.components.ExtractionProgressDialog
import com.example.ui.components.BulkRenameDialog
import com.example.ui.components.CleanupCenterDialog
import com.example.ui.components.ColorTagPickerDialog
import com.example.ui.components.CompressZipDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DestinationPickerDialog
import com.example.ui.components.DoubleConfirmPermanentDeleteDialog
import com.example.ui.components.FileDetailsDialog
import com.example.ui.components.FilePreviewModal
import com.example.ui.components.FolderLockConfigDialog
import com.example.ui.components.GlobalLockScreen
import com.example.ui.components.GlobalSearchModal
import com.example.ui.components.ImagesToPdfDialog
import com.example.ui.components.MiGestorBlueTopBar
import com.example.ui.components.MiGestorDrawerSheet
import com.example.ui.components.NetworkToolModal
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.SenderToolModal
import com.example.ui.components.TextEditorModal
import com.example.ui.components.TextInputDialog
import com.example.ui.components.UpdateAvailableBanner
import com.example.ui.components.VaultPinSetupDialog
import com.example.ui.components.WifiTransferModal
import com.example.services.DirectRadarMode
import com.example.ui.screens.DirectRadarScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RecentFilesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.MiGestorTheme
import com.example.ui.viewmodel.ClipboardMode
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MiGestorViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        val container = (application as MiGestorApp).container
        val factory = MiGestorViewModel.Factory(
            authService = container.authService,
            fileService = container.fileService,
            shareService = container.shareService,
            updateService = container.updateService,
            wifiTransferService = container.wifiTransferService,
            directTransferService = container.directTransferService
        )

        setContent {
            val vm: MiGestorViewModel = viewModel(factory = factory)
            val settings by vm.securitySettings.collectAsStateWithLifecycle()

            LaunchedEffect(settings.darkThemeEnabled) {
                (this@MainActivity as ComponentActivity).enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (settings.darkThemeEnabled) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            MiGestorTheme(
                darkTheme = settings.darkThemeEnabled,
                accentPalette = settings.accentPalette
            ) {
                MiGestorRoot(viewModel = vm)
            }
        }
    }
}

private sealed interface ActiveDialog {
    data class CreateFolder(val inVault: Boolean) : ActiveDialog
    data class RenameEntry(val entry: FileEntryEntity) : ActiveDialog
    data class BulkRename(val ids: List<String>) : ActiveDialog
    data class ImagesToPdf(val imageIds: List<String>, val inVault: Boolean) : ActiveDialog
    data class DeleteEntries(val ids: List<String>, val itemName: String?) : ActiveDialog
    data class LockFolder(val folder: FileEntryEntity) : ActiveDialog
    data class CompressZip(val ids: List<String>, val inVault: Boolean) : ActiveDialog
    data class DestinationMove(val ids: List<String>, val copyInstead: Boolean) : ActiveDialog
    data class PermanentDeleteTrashItem(val entry: FileEntryEntity) : ActiveDialog
    data object EmptyTrashDoubleConfirm : ActiveDialog
    data class PickColorTag(val entry: FileEntryEntity) : ActiveDialog
    data class EncryptMgencPrompt(val entry: FileEntryEntity) : ActiveDialog
    data class DecryptMgencPrompt(val entry: FileEntryEntity) : ActiveDialog
    data object ExportBackupPasswordPrompt : ActiveDialog
    data class RestoreBackupUriPrompt(val uri: Uri) : ActiveDialog
    data class RestoreBackupEntryPrompt(val entry: FileEntryEntity) : ActiveDialog
}

@Composable
private fun MiGestorRoot(viewModel: MiGestorViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val allFiles by viewModel.allFiles.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentRealFiles.collectAsStateWithLifecycle()
    val fullRecentFiles by viewModel.fullRecentFiles.collectAsStateWithLifecycle()
    val isScanningRecentFiles by viewModel.isScanningRecentFiles.collectAsStateWithLifecycle()
    val trashFiles by viewModel.trashFiles.collectAsStateWithLifecycle()
    val wifiState by viewModel.wifiState.collectAsStateWithLifecycle()
    val directTransferState by viewModel.directTransferState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val privacyService = remember(context) {
        (context.applicationContext as MiGestorApp).container.privacyService
    }

    LaunchedEffect(settings.blockScreenshots) {
        (context as? Activity)?.let { activity ->
            privacyService.applyScreenshotProtection(activity, settings.blockScreenshots)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    var importIntoVaultTarget by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }
    var showVaultPinDialog by remember { mutableStateOf(false) }

    // Legacy Android 10- runtime storage permissions launcher
    val legacyStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.updateAllFilesAccess(StoragePermissionHelper.hasAllFilesAccess(context))
    }

    val requestAllFilesAccess: () -> Unit = {
        if (StoragePermissionHelper.isAndroid11OrAbove()) {
            StoragePermissionHelper.openAllFilesAccessSettings(context)
        } else {
            legacyStorageLauncher.launch(StoragePermissionHelper.legacyStoragePermissions())
        }
    }

    var canInstallApks by remember {
        mutableStateOf(StoragePermissionHelper.hasInstallPackagesPermission(context))
    }
    var hasNotificationsPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasNotificationsPermission(context))
    }
    var hasNearbyDevicesPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasNearbyDevicesPermission(context))
    }
    var hasLocationPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasLocationPermission(context))
    }
    var hasPhotosVideosPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasPhotosAndVideosPermission(context))
    }
    var hasAudioPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasAudioPermission(context))
    }
    var hasCameraPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasCameraPermission(context))
    }
    var hasContactsPerm by remember {
        mutableStateOf(StoragePermissionHelper.hasContactsPermission(context))
    }
    var hasPhonePerm by remember {
        mutableStateOf(StoragePermissionHelper.hasPhonePermission(context))
    }

    val refreshAllPermissionStates: () -> Unit = {
        canInstallApks = StoragePermissionHelper.hasInstallPackagesPermission(context)
        hasNotificationsPerm = StoragePermissionHelper.hasNotificationsPermission(context)
        hasNearbyDevicesPerm = StoragePermissionHelper.hasNearbyDevicesPermission(context)
        hasLocationPerm = StoragePermissionHelper.hasLocationPermission(context)
        hasPhotosVideosPerm = StoragePermissionHelper.hasPhotosAndVideosPermission(context)
        hasAudioPerm = StoragePermissionHelper.hasAudioPermission(context)
        hasCameraPerm = StoragePermissionHelper.hasCameraPermission(context)
        hasContactsPerm = StoragePermissionHelper.hasContactsPermission(context)
        hasPhonePerm = StoragePermissionHelper.hasPhonePermission(context)
        if (uiState.isInitialized) {
            viewModel.updateAllFilesAccess(StoragePermissionHelper.hasAllFilesAccess(context))
        }
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshAllPermissionStates()
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshAllPermissionStates()
    }

    val requestInstallApks: () -> Unit = {
        StoragePermissionHelper.openInstallPackagesSettings(context)
    }

    val requestNotifications: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationsLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            StoragePermissionHelper.openAppDetailsSettings(context)
        }
    }

    val requestNearbyDevices: () -> Unit = {
        val perms = StoragePermissionHelper.nearbyDevicesPermissions()
        if (perms.isNotEmpty()) {
            multiPermissionLauncher.launch(perms)
        } else {
            StoragePermissionHelper.openAppDetailsSettings(context)
        }
    }

    val requestLocation: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.locationPermissions())
    }

    val requestPhotosVideos: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.photosAndVideosPermissions())
    }

    val requestAudio: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.audioPermissions())
    }

    val requestCamera: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.cameraPermissions())
    }

    val requestContacts: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.contactsPermissions())
    }

    val requestPhone: () -> Unit = {
        multiPermissionLauncher.launch(StoragePermissionHelper.phonePermissions())
    }

    val requestAllMissingRuntime: () -> Unit = {
        val missing = StoragePermissionHelper.missingRuntimePermissions(context)
        if (missing.isNotEmpty()) {
            multiPermissionLauncher.launch(missing)
        } else {
            StoragePermissionHelper.openAppDetailsSettings(context)
        }
    }

    // Check real storage access once initialization finishes
    LaunchedEffect(uiState.isInitialized) {
        if (uiState.isInitialized) {
            refreshAllPermissionStates()
        }
    }

    // Automatically open All Files Access settings when a real-storage operation requires it
    LaunchedEffect(uiState.openAllFilesAccessEvent) {
        if (uiState.openAllFilesAccessEvent > 0) {
            requestAllFilesAccess()
        }
    }

    // Auto-lock observer on minimize + automatic permission & storage re-scan on ON_RESUME
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uiState.isInitialized) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_RESUME -> {
                    refreshAllPermissionStates()
                    if (uiState.isInitialized) {
                        viewModel.onAppResumed()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Debounced MediaStore observer to detect new/modified/deleted files automatically while active
    DisposableEffect(lifecycleOwner, uiState.isInitialized, context) {
        if (!uiState.isInitialized) {
            return@DisposableEffect onDispose { }
        }
        var debounceJob: Job? = null
        var isRegistered = false
        val mainHandler = Handler(Looper.getMainLooper())
        val mediaObserver = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                debounceJob?.cancel()
                debounceJob = drawerScope.launch {
                    delay(900L)
                    viewModel.refreshAllData(silent = true)
                }
            }
        }
        val registerObserver = {
            if (!isRegistered) {
                runCatching {
                    context.contentResolver.registerContentObserver(
                        MediaStore.Files.getContentUri("external"),
                        true,
                        mediaObserver
                    )
                    isRegistered = true
                }
            }
        }
        val unregisterObserver = {
            debounceJob?.cancel()
            if (isRegistered) {
                runCatching {
                    context.contentResolver.unregisterContentObserver(mediaObserver)
                }
                isRegistered = false
            }
        }
        val lifecycleObs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerObserver()
                Lifecycle.Event.ON_PAUSE -> unregisterObserver()
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerObserver()
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObs)
            unregisterObserver()
        }
    }

    LaunchedEffect(uiState.statusMessage, uiState.lastTrashedUndoIds) {
        val msg = uiState.statusMessage
        if (msg != null) {
            val hasUndo = uiState.lastTrashedUndoIds.isNotEmpty()
            val needsPermissionAction = !hasUndo && msg.contains("Acceso a todos los archivos", ignoreCase = true)
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = when {
                    hasUndo -> "Deshacer"
                    needsPermissionAction -> "Permitir"
                    else -> null
                },
                duration = if (hasUndo || needsPermissionAction) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (hasUndo && result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastTrashMove()
            } else if (needsPermissionAction && result == SnackbarResult.ActionPerformed) {
                requestAllFilesAccess()
            } else if (hasUndo) {
                viewModel.clearTrashUndo()
            }
            viewModel.clearStatusMessage()
        }
    }

    // Zero-permission Photo Picker & Document Picker
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, inVault = importIntoVaultTarget)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, inVault = importIntoVaultTarget)
        }
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pwd = pendingBackupPassword
        pendingBackupPassword = null
        if (pwd != null) {
            viewModel.exportEncryptedBackup(pwd, uri)
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            activeDialog = ActiveDialog.RestoreBackupUriPrompt(uri)
        }
    }

    val radarFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            drawerScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val stageDir = java.io.File(context.cacheDir, "radar_send").apply { mkdirs() }
                val staged = uris.mapNotNull { uri ->
                    runCatching {
                        val cr = context.contentResolver
                        var name = "archivo"
                        var size = 0L
                        cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                name = c.getString(0)?.takeIf { it.isNotBlank() } ?: "archivo"
                                size = if (!c.isNull(1)) c.getLong(1) else 0L
                            }
                        }
                        val dest = java.io.File(stageDir, name)
                        cr.openInputStream(uri)?.use { inp ->
                            dest.outputStream().use { out -> inp.copyTo(out) }
                        } ?: return@runCatching null
                        val mime = cr.getType(uri) ?: "*/*"
                        FileEntryEntity(
                            id = "radar_${java.util.UUID.randomUUID()}",
                            name = name,
                            parentId = null,
                            isFolder = false,
                            mimeType = mime,
                            sizeBytes = if (size > 0L) size else dest.length(),
                            createdAt = System.currentTimeMillis(),
                            modifiedAt = System.currentTimeMillis(),
                            diskPath = dest.absolutePath
                        )
                    }.getOrNull()
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (staged.isNotEmpty()) {
                        viewModel.setDirectRadarQueuedFiles(staged)
                    }
                }
            }
        }
    }

    if (!uiState.isInitialized) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    // Optional Global Lock Gate (OFF by default — app opens straight into Inicio)
    if (!uiState.isAppUnlocked && settings.isLockEnabled && settings.hasCredentialConfigured) {
        GlobalLockScreen(
            settings = settings,
            errorMessage = uiState.authErrorMessage,
            lockoutRemainingSeconds = uiState.lockoutRemainingSeconds,
            biometricAvailable = viewModel.isBiometricAvailable,
            onSubmitSecret = { viewModel.verifyGlobalLockSecret(it) },
            onLaunchBiometric = { activity -> viewModel.launchGlobalBiometric(activity) }
        )
        return
    }

    val openEntrySmart: (FileEntryEntity) -> Unit = { entry ->
        if (ArchiveService.isArchiveFilename(entry.name)) {
            viewModel.openArchiveExplorer(entry)
        } else {
            viewModel.openPreview(entry)
        }
    }

    val visibleExplorerItems = remember(
        allFiles,
        uiState.explorerFolderId,
        uiState.activeCategoryFilter,
        uiState.selectedTagFilter,
        uiState.favoritesOnlyFilter,
        uiState.selectedStorageSource,
        uiState.searchQuery,
        uiState.showGlobalSearchModal,
        uiState.sortField,
        uiState.sortAscending
    ) {
        viewModel.getVisibleExplorerItems(
            all = allFiles,
            folderId = uiState.explorerFolderId,
            category = uiState.activeCategoryFilter,
            tagFilter = uiState.selectedTagFilter,
            favoritesOnly = uiState.favoritesOnlyFilter,
            storageSource = uiState.selectedStorageSource,
            query = if (uiState.showGlobalSearchModal) "" else uiState.searchQuery,
            sortField = uiState.sortField,
            ascending = uiState.sortAscending
        )
    }

    val vaultItems = remember(
        allFiles,
        uiState.vaultFolderId,
        uiState.isDecoyMode,
        uiState.sortField,
        uiState.sortAscending
    ) {
        viewModel.getVaultItems(
            all = allFiles,
            vaultFolderId = uiState.vaultFolderId,
            isDecoyMode = uiState.isDecoyMode,
            sortField = uiState.sortField,
            ascending = uiState.sortAscending
        )
    }

    val hiddenFolders = remember(allFiles, uiState.isDecoyMode) {
        viewModel.getHiddenFolders(allFiles, uiState.isDecoyMode)
    }
    val categoryCounts = remember(allFiles) { viewModel.getCategoryCounts(allFiles) }
    val categoryStorageBreakdown = remember(allFiles) { viewModel.getCategoryStorageBreakdown(allFiles) }
    val archiveFiles = remember(allFiles) { viewModel.getAllArchiveFiles(allFiles) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            MiGestorDrawerSheet(
                currentTab = uiState.currentTab,
                currentVersion = viewModel.currentVersion,
                darkThemeEnabled = settings.darkThemeEnabled,
                externalStorages = uiState.externalStorages,
                selectedStorageSource = uiState.selectedStorageSource,
                onSelectTab = { viewModel.selectTab(it) },
                onOpenArchiveExplorer = { viewModel.openArchiveExplorer(null) },
                onOpenReceiveClick = {
                    viewModel.openDirectRadar(files = emptyList(), mode = DirectRadarMode.RECEIVE)
                },
                onOpenCleanup = { viewModel.openCleanupDialog() },
                onToggleDarkTheme = { viewModel.setDarkThemeEnabled(it) },
                onSelectStorageSource = { viewModel.selectStorageSource(it) },
                onToggleSimulateStorage = { viewModel.toggleSimulatedStorage(it) },
                onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                onCloseDrawer = { drawerScope.launch { drawerState.close() } }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val isExplorerSelecting = uiState.currentTab == MainTab.EXPLORAR && uiState.selectedIds.isNotEmpty()
            val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isExplorerSelecting) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    WindowInsets.safeDrawing.exclude(WindowInsets.ime)
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = when {
                            isImeVisible -> Modifier.imePadding()
                            isExplorerSelecting -> Modifier.navigationBarsPadding().padding(bottom = 72.dp)
                            else -> Modifier
                        }
                    )
                },
                topBar = {
                    if (!isExplorerSelecting) {
                        val inVaultContext = uiState.currentTab == MainTab.BOVEDA
                        MiGestorBlueTopBar(
                            currentTab = uiState.currentTab,
                            openTabs = uiState.openTabs,
                            viewMode = uiState.viewMode,
                            onMenuClick = { drawerScope.launch { drawerState.open() } },
                            onSelectTab = { viewModel.selectTab(it) },
                            onCloseTab = { viewModel.closeWorkspaceTab(it) },
                            onVaultClick = { viewModel.selectTab(MainTab.BOVEDA) },
                            onSearchClick = { viewModel.openGlobalSearch() },
                            onCreateFolderClick = { activeDialog = ActiveDialog.CreateFolder(inVault = inVaultContext) },
                            onNewTextFileClick = { viewModel.openNewTextEditor(inVault = inVaultContext) },
                            onImportPhotosClick = {
                                importIntoVaultTarget = inVaultContext
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onImportFilesClick = {
                                importIntoVaultTarget = inVaultContext
                                documentPickerLauncher.launch(arrayOf("*/*"))
                            },
                            onOpenReceiveClick = {
                                viewModel.openDirectRadar(files = emptyList(), mode = DirectRadarMode.RECEIVE)
                            },
                            onSortChange = { viewModel.setSort(it) },
                            sortField = uiState.sortField,
                            sortAscending = uiState.sortAscending,
                            onToggleViewMode = { viewModel.toggleViewMode() }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !isExplorerSelecting && !isImeVisible) {
                        MiGestorBottomBar(
                            currentTab = uiState.currentTab,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !isExplorerSelecting) {
                        MiGestorNavRail(
                            currentTab = uiState.currentTab,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .imePadding()
                    ) {
                        UpdateAvailableBanner(
                            updateInfo = uiState.updateInfo,
                            dismissed = uiState.bannerDismissed,
                            onDownloadClick = { url -> viewModel.downloadUpdateApk(url) },
                            onDismiss = { viewModel.dismissUpdateBanner() }
                        )

                        val mergedRecentFiles = remember(fullRecentFiles, recentFiles) {
                            if (fullRecentFiles.isEmpty()) {
                                recentFiles
                            } else {
                                val map = LinkedHashMap<String, FileEntryEntity>(fullRecentFiles.size + recentFiles.size)
                                fullRecentFiles.forEach { map[it.diskPath ?: it.id] = it }
                                recentFiles.forEach { item ->
                                    val key = item.diskPath ?: item.id
                                    val prev = map[key]
                                    if (prev == null || item.modifiedAt >= prev.modifiedAt) {
                                        map[key] = item
                                    }
                                }
                                com.example.ui.util.FileSortUtil.sortRecentFilesNewestFirst(map.values.toList())
                            }
                        }

                        when (uiState.currentTab) {
                            MainTab.INICIO -> {
                                HomeScreen(
                                    storageStats = uiState.storageStats,
                                    categoryCounts = categoryCounts,
                                    categoryStorageBreakdown = categoryStorageBreakdown,
                                    recentFiles = mergedRecentFiles,
                                    allFiles = allFiles,
                                    hideRecentThumbnails = settings.hideRecentThumbnails,
                                    wifiServerRunning = wifiState.isRunning,
                                    hasAllFilesAccess = uiState.hasAllFilesAccess,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onCategoryClick = { viewModel.openCategoryFromHome(it) },
                                    onOpenInternalStorageClick = {
                                        viewModel.selectStorageSource(com.example.data.model.StorageSource.INTERNAL)
                                        viewModel.selectTab(MainTab.EXPLORAR)
                                    },
                                    onOpenCleanupClick = { viewModel.openCleanupDialog() },
                                    onOpenVaultClick = { viewModel.selectTab(MainTab.BOVEDA) },
                                    onOpenArchiveExplorerClick = { viewModel.openArchiveExplorer(null) },
                                    onOpenSenderClick = {
                                        viewModel.openDirectRadar(files = emptyList(), mode = DirectRadarMode.SEND)
                                    },
                                    onOpenReceiverClick = {
                                        viewModel.openDirectRadar(files = emptyList(), mode = DirectRadarMode.RECEIVE)
                                    },
                                    onOpenTextEditorClick = { viewModel.openNewTextEditor(inVault = false) },
                                    onOpenNetworkClick = { viewModel.openNetworkModal() },
                                    onOpenTrashClick = { viewModel.selectTab(MainTab.PAPELERA) },
                                    onOpenDownloadsClick = { viewModel.openDownloadsFolder() },
                                    onOpenWifiTransferClick = { viewModel.openWifiTransferDialog() },
                                    onOpenAllToolsClick = { viewModel.openAllToolsModal() },
                                    onToggleHideRecentThumbnails = { viewModel.toggleHideRecentThumbnails() },
                                    onOpenRecentAllClick = { viewModel.openRecentFilesScreen() },
                                    onOpenFilePreview = openEntrySmart,
                                    isRefreshing = uiState.isRefreshing,
                                    onRefresh = { viewModel.refreshAllData(silent = false) }
                                )
                            }

                            MainTab.EXPLORAR -> {
                                val storageUsedPercent = if (uiState.storageStats.deviceTotalBytes > 0L) {
                                    ((uiState.storageStats.deviceUsedBytes.toFloat() / uiState.storageStats.deviceTotalBytes.toFloat()) * 100f)
                                        .toInt().coerceIn(0, 100)
                                } else {
                                    15
                                }
                                ExplorerScreen(
                                    allFiles = allFiles,
                                    visibleItems = visibleExplorerItems,
                                    currentFolderId = uiState.explorerFolderId,
                                    activeCategory = uiState.activeCategoryFilter,
                                    selectedTagFilter = uiState.selectedTagFilter,
                                    favoritesOnly = uiState.favoritesOnlyFilter,
                                    selectedStorageSource = uiState.selectedStorageSource,
                                    externalStorages = uiState.externalStorages,
                                    storageUsedPercent = storageUsedPercent,
                                    hasAllFilesAccess = uiState.hasAllFilesAccess,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    sortField = uiState.sortField,
                                    sortAscending = uiState.sortAscending,
                                    viewMode = uiState.viewMode,
                                    selectedIds = uiState.selectedIds,
                                    clipboard = uiState.clipboard,
                                    onSelectStorageSource = { viewModel.selectStorageSource(it) },
                                    onToggleSimulateStorage = { viewModel.toggleSimulatedStorage(it) },
                                    onNavigateFolderId = { viewModel.navigateExplorerToFolderId(it) },
                                    onNavigateUp = { viewModel.navigateExplorerUp() },
                                    onClearCategory = { viewModel.clearCategoryFilter() },
                                    onToggleTagFilter = { viewModel.toggleTagFilter(it) },
                                    onToggleFavoritesFilter = { viewModel.toggleFavoritesFilter() },
                                    onSortChange = { viewModel.setSort(it) },
                                    onToggleViewMode = { viewModel.toggleViewMode() },
                                    onOpenFolder = { viewModel.openExplorerFolder(it) },
                                    onOpenFile = openEntrySmart,
                                    onToggleSelect = { viewModel.toggleSelection(it) },
                                    onSelectAll = { viewModel.selectAllVisible(it) },
                                    onSelectInterval = { viewModel.selectInterval(it) },
                                    onClearSelection = { viewModel.clearSelection() },
                                    onCreateFolderClick = { activeDialog = ActiveDialog.CreateFolder(inVault = false) },
                                    onNewNoteClick = { viewModel.openNewTextEditor(inVault = false) },
                                    onOpenWifiClick = { viewModel.openWifiTransferDialog() },
                                    onImportMediaClick = {
                                        importIntoVaultTarget = false
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    onImportDocsClick = {
                                        importIntoVaultTarget = false
                                        documentPickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    onShareEntries = { entries ->
                                        val filesOnly = entries.filter { !it.isFolder && !it.inTrash }
                                        viewModel.openDirectRadar(files = filesOnly, mode = DirectRadarMode.SEND)
                                    },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onColorTagClick = { activeDialog = ActiveDialog.PickColorTag(it) },
                                    onEditText = { viewModel.openEditTextFile(it) },
                                    onEncryptOrDecrypt = { entry ->
                                        activeDialog = if (entry.name.endsWith(".mgenc", true) || entry.isEncryptedPackage) {
                                            ActiveDialog.DecryptMgencPrompt(entry)
                                        } else {
                                            ActiveDialog.EncryptMgencPrompt(entry)
                                        }
                                    },
                                    onRestoreBackup = { entry ->
                                        activeDialog = ActiveDialog.RestoreBackupEntryPrompt(entry)
                                    },
                                    onRenameEntry = { activeDialog = ActiveDialog.RenameEntry(it) },
                                    onBulkRenameClick = { ids -> activeDialog = ActiveDialog.BulkRename(ids) },
                                    onCopyIds = { viewModel.setClipboard(it, ClipboardMode.COPY) },
                                    onMoveIds = { activeDialog = ActiveDialog.DestinationMove(it, copyInstead = false) },
                                    onMoveCopyPicker = { ids -> activeDialog = ActiveDialog.DestinationMove(ids, copyInstead = true) },
                                    onPasteHere = { viewModel.pasteClipboard(uiState.explorerFolderId, targetInVault = false) },
                                    onCancelClipboard = { viewModel.cancelClipboard() },
                                    onLockToggleFolder = { folder ->
                                        if (folder.isLocked) viewModel.unlockAndRemoveFolderLock(folder)
                                        else activeDialog = ActiveDialog.LockFolder(folder)
                                    },
                                    onHideToggleFolder = { folder ->
                                        viewModel.toggleFolderHidden(folder, hidden = !folder.isHidden)
                                    },
                                    onHideEntries = { ids -> viewModel.hideEntries(ids, hidden = true) },
                                    onPinShortcuts = { ids -> viewModel.pinShortcuts(ids) },
                                    onCompressIds = { activeDialog = ActiveDialog.CompressZip(it, inVault = false) },
                                    onExtractZip = { viewModel.openArchiveExplorer(it) },
                                    onExtractArchiveDirect = { entry, mode ->
                                        viewModel.extractArchive(entry, mode)
                                    },
                                    onImagesToPdfClick = { imgs ->
                                        activeDialog = ActiveDialog.ImagesToPdf(imgs.map { it.id }, inVault = false)
                                    },
                                    onDetailsEntry = { viewModel.openDetails(it) },
                                    onDeleteIds = { ids ->
                                        val singleName = if (ids.size == 1) allFiles.find { it.id == ids.first() }?.name else null
                                        activeDialog = ActiveDialog.DeleteEntries(ids, singleName)
                                    },
                                    onProtectSelectedToVault = { ids ->
                                        viewModel.moveEntriesToFolderDirect(ids, targetParentId = null, targetInVault = true)
                                    },
                                    isRefreshing = uiState.isRefreshing,
                                    onRefresh = { viewModel.refreshAllData(silent = false) }
                                )
                            }

                            MainTab.BOVEDA -> {
                                VaultScreen(
                                    allFiles = allFiles,
                                    vaultItems = vaultItems,
                                    hiddenFolders = hiddenFolders,
                                    currentVaultFolderId = uiState.vaultFolderId,
                                    clipboard = uiState.clipboard,
                                    hasVaultPinConfigured = settings.hasCredentialConfigured && settings.protectVault,
                                    onConfigurePinClick = { showVaultPinDialog = true },
                                    onNavigateVaultFolder = { viewModel.navigateVaultToFolderId(it) },
                                    onOpenVaultFolder = { viewModel.openVaultFolder(it) },
                                    onOpenHiddenFolderInExplorer = { folder ->
                                        viewModel.navigateExplorerToFolderId(folder.id)
                                        viewModel.selectTab(MainTab.EXPLORAR)
                                    },
                                    onUnhideFolder = { entry ->
                                        viewModel.hideEntries(listOf(entry.id), hidden = false)
                                    },
                                    onOpenFile = openEntrySmart,
                                    onCreateFolderClick = { activeDialog = ActiveDialog.CreateFolder(inVault = true) },
                                    onNewNoteClick = { viewModel.openNewTextEditor(inVault = true) },
                                    onImportMediaClick = {
                                        importIntoVaultTarget = true
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    onImportDocsClick = {
                                        importIntoVaultTarget = true
                                        documentPickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    onExportBackupClick = { activeDialog = ActiveDialog.ExportBackupPasswordPrompt },
                                    onRestoreBackupClick = { backupRestoreLauncher.launch(arrayOf("*/*")) },
                                    onPasteHere = { viewModel.pasteClipboard(uiState.vaultFolderId, targetInVault = true) },
                                    onShareEntries = { viewModel.shareEntries(it) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onColorTagClick = { activeDialog = ActiveDialog.PickColorTag(it) },
                                    onEditText = { viewModel.openEditTextFile(it) },
                                    onEncryptOrDecrypt = { entry ->
                                        activeDialog = if (entry.name.endsWith(".mgenc", true) || entry.isEncryptedPackage) {
                                            ActiveDialog.DecryptMgencPrompt(entry)
                                        } else {
                                            ActiveDialog.EncryptMgencPrompt(entry)
                                        }
                                    },
                                    onRestoreBackupEntry = { entry ->
                                        activeDialog = ActiveDialog.RestoreBackupEntryPrompt(entry)
                                    },
                                    onRenameEntry = { activeDialog = ActiveDialog.RenameEntry(it) },
                                    onCopyIds = { viewModel.setClipboard(it, ClipboardMode.COPY) },
                                    onMoveIds = { activeDialog = ActiveDialog.DestinationMove(it, copyInstead = false) },
                                    onRestoreFromVault = { entry -> viewModel.restoreFromVault(listOf(entry.id)) },
                                    onLockToggleFolder = { folder ->
                                        if (folder.isLocked) viewModel.unlockAndRemoveFolderLock(folder)
                                        else activeDialog = ActiveDialog.LockFolder(folder)
                                    },
                                    onHideToggleFolder = { folder ->
                                        viewModel.toggleFolderHidden(folder, hidden = !folder.isHidden)
                                    },
                                    onCompressIds = { activeDialog = ActiveDialog.CompressZip(it, inVault = true) },
                                    onExtractZip = { viewModel.openArchiveExplorer(it) },
                                    onDetailsEntry = { viewModel.openDetails(it) },
                                    onDeleteIds = { ids ->
                                        val singleName = if (ids.size == 1) allFiles.find { it.id == ids.first() }?.name else null
                                        activeDialog = ActiveDialog.DeleteEntries(ids, singleName)
                                    },
                                    onLockVaultClick = { viewModel.lockVault() }
                                )
                            }

                            MainTab.PAPELERA -> {
                                TrashScreen(
                                    trashItems = trashFiles,
                                    autoPurge = settings.trashAutoPurge,
                                    protectTrash = settings.protectTrash,
                                    onRestoreItem = { viewModel.restoreFromTrash(listOf(it.id)) },
                                    onPermanentDeleteItem = { activeDialog = ActiveDialog.PermanentDeleteTrashItem(it) },
                                    onEmptyTrashClick = { activeDialog = ActiveDialog.EmptyTrashDoubleConfirm }
                                )
                            }

                            MainTab.AJUSTES -> {
                                SettingsScreen(
                                    settings = settings,
                                    currentVersion = viewModel.currentVersion,
                                    biometricAvailable = viewModel.isBiometricAvailable,
                                    hasAllFilesAccess = uiState.hasAllFilesAccess,
                                    canInstallApks = canInstallApks,
                                    hasNotificationsPermission = hasNotificationsPerm,
                                    hasNearbyDevicesPermission = hasNearbyDevicesPerm,
                                    hasLocationPermission = hasLocationPerm,
                                    hasPhotosVideosPermission = hasPhotosVideosPerm,
                                    hasAudioPermission = hasAudioPerm,
                                    hasCameraPermission = hasCameraPerm,
                                    hasContactsPermission = hasContactsPerm,
                                    hasPhonePermission = hasPhonePerm,
                                    updateInfo = uiState.updateInfo,
                                    updateError = uiState.updateError,
                                    isCheckingUpdate = uiState.isCheckingUpdate,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onRequestInstallApks = requestInstallApks,
                                    onRequestNotifications = requestNotifications,
                                    onRequestNearbyDevices = requestNearbyDevices,
                                    onRequestLocation = requestLocation,
                                    onRequestPhotosVideos = requestPhotosVideos,
                                    onRequestAudio = requestAudio,
                                    onRequestCamera = requestCamera,
                                    onRequestContacts = requestContacts,
                                    onRequestPhone = requestPhone,
                                    onRequestAllMissingRuntime = requestAllMissingRuntime,
                                    onOpenAppDetailsSettings = { StoragePermissionHelper.openAppDetailsSettings(context) },
                                    onToggleDarkTheme = { viewModel.setDarkThemeEnabled(it) },
                                    onSelectAccentPalette = { viewModel.setAccentPalette(it) },
                                    onToggleLockEnabled = { viewModel.setLockEnabled(it) },
                                    onToggleAutoLockMinimize = { viewModel.setAutoLockOnMinimize(it) },
                                    onToggleProtectVault = { viewModel.setProtectVault(it) },
                                    onToggleProtectTrash = { viewModel.setProtectTrash(it) },
                                    onToggleLockoutEnabled = { viewModel.setLockoutEnabled(it) },
                                    onToggleBiometric = { viewModel.setBiometricEnabled(it) },
                                    onToggleBlockScreenshots = { viewModel.setBlockScreenshots(it) },
                                    onSelectTrashAutoPurge = { viewModel.setTrashAutoPurge(it) },
                                    onUpdateCredential = { secret, method -> viewModel.updateCredential(secret, method) },
                                    onOpenVaultPinDialog = { showVaultPinDialog = true },
                                    onSetPanicCredential = { secret, method -> viewModel.setPanicCredential(secret, method) },
                                    onClearPanicCredential = { viewModel.clearPanicCredential() },
                                    onExportBackupClick = { activeDialog = ActiveDialog.ExportBackupPasswordPrompt },
                                    onRestoreBackupClick = { backupRestoreLauncher.launch(arrayOf("*/*")) },
                                    onSaveGithubRepo = { owner, repo -> viewModel.setGithubRepo(owner, repo) },
                                    onCheckUpdatesNow = { owner, repo ->
                                        viewModel.checkForUpdates(
                                            silent = false,
                                            ownerOverride = owner,
                                            repoOverride = repo
                                        )
                                    },
                                    onDownloadUpdateApk = { url -> viewModel.downloadUpdateApk(url) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-screen Recent Files Screen (below preview/details/archive modals so tapped files open on top)
    if (uiState.showRecentFilesScreen) {
        val mergedRecentForModal = remember(fullRecentFiles, recentFiles) {
            if (fullRecentFiles.isEmpty()) {
                recentFiles
            } else {
                val map = LinkedHashMap<String, FileEntryEntity>(fullRecentFiles.size + recentFiles.size)
                fullRecentFiles.forEach { map[it.diskPath ?: it.id] = it }
                recentFiles.forEach { item ->
                    val key = item.diskPath ?: item.id
                    val prev = map[key]
                    if (prev == null || item.modifiedAt >= prev.modifiedAt) {
                        map[key] = item
                    }
                }
                com.example.ui.util.FileSortUtil.sortRecentFilesNewestFirst(map.values.toList())
            }
        }
        RecentFilesScreen(
            recentFiles = mergedRecentForModal,
            allFiles = allFiles,
            hideThumbnails = settings.hideRecentThumbnails,
            isScanning = isScanningRecentFiles,
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refreshAllData(silent = false) },
            onToggleHideThumbnails = { viewModel.toggleHideRecentThumbnails() },
            onOpenFile = openEntrySmart,
            onShareFile = { viewModel.shareEntries(listOf(it)) },
            onDetailsFile = { viewModel.openDetails(it) },
            onBack = { viewModel.closeRecentFilesScreen() }
        )
    }

    // Global Search Modal (launched from top bar magnifying glass)
    if (uiState.showGlobalSearchModal) {
        GlobalSearchModal(
            query = uiState.searchQuery,
            allFiles = allFiles,
            onQueryChange = { viewModel.setSearchQuery(it) },
            onOpenFolder = { folder ->
                viewModel.selectTab(MainTab.EXPLORAR)
                viewModel.openExplorerFolder(folder)
            },
            onOpenFile = openEntrySmart,
            onDismiss = { viewModel.closeGlobalSearch() }
        )
    }

    // Active Auth Challenge Dialog
    uiState.activeChallenge?.let { challenge ->
        AuthChallengeDialog(
            challenge = challenge,
            settings = settings,
            errorMessage = uiState.authErrorMessage,
            lockoutRemainingSeconds = uiState.lockoutRemainingSeconds,
            biometricAvailable = viewModel.isBiometricAvailable,
            onSubmitSecret = { viewModel.submitChallengeSecret(it) },
            onLaunchBiometric = { activity -> viewModel.launchChallengeBiometric(activity) },
            onDismiss = { viewModel.dismissChallenge() }
        )
    }

    // Vault PIN Setup / Change / Disable Modal
    if (showVaultPinDialog) {
        VaultPinSetupDialog(
            hasExistingCredential = settings.hasCredentialConfigured,
            vaultProtectionEnabled = settings.protectVault,
            currentMethod = settings.authMethod,
            onVerifyCurrentSecret = { secret -> viewModel.verifyCurrentCredential(secret) },
            onSavePin = { pin, method ->
                viewModel.configureVaultPin(pin, method)
                showVaultPinDialog = false
            },
            onDisableVaultPin = {
                viewModel.disableVaultPin()
                showVaultPinDialog = false
            },
            onDismiss = { showVaultPinDialog = false }
        )
    }

    // Preview Modal
    uiState.previewEntry?.let { entry ->
        FilePreviewModal(
            entry = entry,
            readText = { viewModel.readTextPreview(it) },
            onEditText = { viewModel.openEditTextFile(it) },
            onShare = { viewModel.shareEntries(listOf(it)) },
            onExtractZip = { viewModel.openArchiveExplorer(it) },
            onDismiss = { viewModel.closePreview() }
        )
    }

    // Integrated Text Editor Modal
    uiState.editorTarget?.let { target ->
        TextEditorModal(
            target = target,
            onSave = { name, content, encryptAsMgenc, password ->
                viewModel.saveTextEditor(name, content, encryptAsMgenc, password)
            },
            onDismiss = { viewModel.closeTextEditor() }
        )
    }

    // Details + Integrity Verifier Dialog
    uiState.detailsEntry?.let { entry ->
        FileDetailsDialog(
            entry = entry,
            readablePath = viewModel.getReadablePath(entry),
            integrityResult = uiState.integrityResult,
            onVerifyIntegrity = { password -> viewModel.verifyEntryIntegrity(entry, password) },
            onDismiss = { viewModel.closeDetails() }
        )
    }

    // Cleanup & Space Analyzer Modal
    if (uiState.showCleanupDialog) {
        CleanupCenterDialog(
            scanResult = uiState.cleanupScanResult,
            isScanning = uiState.isScanningCleanup,
            largeThresholdBytes = uiState.largeThresholdBytes,
            onChangeThreshold = { threshold -> viewModel.openCleanupDialog(threshold) },
            onSendToTrash = { ids -> viewModel.sendCleanupItemsToTrash(ids) },
            onDismiss = { viewModel.closeCleanupDialog() }
        )
    }

    // Local Wi-Fi Transfer Modal
    if (uiState.showWifiDialog) {
        WifiTransferModal(
            wifiState = wifiState,
            generateQr = { url -> viewModel.generateWifiQrBitmap(url) },
            onToggleServer = { viewModel.toggleWifiServer() },
            onDismiss = { viewModel.closeWifiTransferDialog() }
        )
    }

    // Universal Archive Explorer ("Comprimido")
    if (uiState.showArchiveModal) {
        val folders = remember(allFiles) {
            allFiles.filter { it.isFolder && !it.inTrash && !it.isDecoy }
        }
        ArchiveExplorerModal(
            archiveFiles = archiveFiles,
            allFolders = folders,
            targetEntry = uiState.archiveTargetEntry,
            inspection = uiState.archiveInspection,
            isInspecting = uiState.isInspectingArchive,
            progress = uiState.archiveProgress,
            errorMessage = uiState.archiveError,
            allowVaultDestination = uiState.isVaultUnlocked || !settings.protectVault || !settings.hasCredentialConfigured,
            onSelectArchive = { arch, pwd -> viewModel.inspectSelectedArchive(arch, pwd) },
            onBackToArchiveList = { viewModel.openArchiveExplorer(null) },
            onExtractArchive = { entry, mode, parentId, inVault, selectedPaths, pwd ->
                viewModel.extractArchive(entry, mode, parentId, inVault, selectedPaths, pwd)
            },
            onCompressFolderOrExplorer = {
                viewModel.closeArchiveExplorer()
                viewModel.selectTab(MainTab.EXPLORAR)
            },
            onCancelExtraction = { viewModel.cancelExtraction() },
            onDismiss = { viewModel.closeArchiveExplorer() }
        )
    }

    // Standalone extraction/compression progress dialog when triggered from Explorer directly
    val directProgress = uiState.archiveProgress
    if (directProgress != null && !uiState.showArchiveModal) {
        ExtractionProgressDialog(
            label = uiState.archiveProgressLabel ?: "Extrayendo archivos...",
            progress = directProgress,
            onCancel = { viewModel.cancelExtraction() }
        )
    }

    // Full-screen Radar Direct Send / Receive (theme-colored)
    if (uiState.showDirectRadar) {
        DirectRadarScreen(
            state = directTransferState,
            queuedFiles = uiState.directRadarQueuedFiles,
            onBack = { viewModel.closeDirectRadar() },
            onSwitchMode = { mode -> viewModel.switchDirectRadarMode(mode) },
            onSendToPeer = { peer -> viewModel.sendDirectToPeer(peer) },
            onCancelTransfer = { viewModel.cancelDirectTransfer() },
            onPickFilesClick = { radarFilePickerLauncher.launch(arrayOf("*/*")) },
            onShareViaAndroidSheet = {
                val queued = uiState.directRadarQueuedFiles
                if (queued.isNotEmpty()) {
                    viewModel.shareEntries(queued)
                } else {
                    radarFilePickerLauncher.launch(arrayOf("*/*"))
                }
            },
            onOpenQrIpFallback = {
                viewModel.closeDirectRadar()
                viewModel.openWifiTransferDialog()
            },
            onClearFeedback = { viewModel.clearDirectFeedback() },
            hasAllFilesAccess = uiState.hasAllFilesAccess,
            onRequestAllFilesAccess = requestAllFilesAccess
        )
    }

    // Remitente quick modal (kept for legacy references)
    if (uiState.showSenderModal) {
        SenderToolModal(
            recentFiles = recentFiles,
            onShareNormal = { file ->
                viewModel.closeSenderModal()
                viewModel.shareEntries(listOf(file))
            },
            onEncryptAndShareMgenc = { file ->
                viewModel.closeSenderModal()
                activeDialog = ActiveDialog.EncryptMgencPrompt(file)
            },
            onOpenExplorer = {
                viewModel.closeSenderModal()
                viewModel.selectTab(MainTab.EXPLORAR)
            },
            onDismiss = { viewModel.closeSenderModal() }
        )
    }

    // Red / External Storages quick modal
    if (uiState.showNetworkModal) {
        NetworkToolModal(
            wifiState = wifiState,
            externalStorages = uiState.externalStorages,
            onOpenWifiTransfer = {
                viewModel.closeNetworkModal()
                viewModel.openWifiTransferDialog()
            },
            onOpenReceiveDirect = {
                viewModel.closeNetworkModal()
                viewModel.openDirectRadar(files = emptyList(), mode = DirectRadarMode.RECEIVE)
            },
            onSelectStorageSource = { source ->
                viewModel.selectStorageSource(source)
                viewModel.selectTab(MainTab.EXPLORAR)
            },
            onToggleSimulateStorage = { viewModel.toggleSimulatedStorage(it) },
            onDismiss = { viewModel.closeNetworkModal() }
        )
    }

    // Todas las herramientas modal
    if (uiState.showAllToolsModal) {
        AllToolsModal(
            onExportBackup = { activeDialog = ActiveDialog.ExportBackupPasswordPrompt },
            onRestoreBackup = { backupRestoreLauncher.launch(arrayOf("*/*")) },
            onOpenArchiveExplorer = { viewModel.openArchiveExplorer(null) },
            onOpenCleanup = { viewModel.openCleanupDialog() },
            onOpenNetwork = { viewModel.openNetworkModal() },
            onOpenSecuritySettings = { viewModel.selectTab(MainTab.AJUSTES) },
            onDismiss = { viewModel.closeAllToolsModal() }
        )
    }

    // Operational Dialogs
    when (val dlg = activeDialog) {
        is ActiveDialog.CreateFolder -> {
            TextInputDialog(
                title = "Nueva carpeta",
                label = "Nombre de la carpeta",
                confirmLabel = "Crear",
                onConfirm = { name ->
                    viewModel.createFolder(name, inVault = dlg.inVault)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.RenameEntry -> {
            TextInputDialog(
                title = "Renombrar",
                label = "Nuevo nombre",
                initialValue = dlg.entry.name,
                confirmLabel = "Guardar",
                onConfirm = { newName ->
                    viewModel.renameEntryWithGuard(dlg.entry, newName)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.BulkRename -> {
            BulkRenameDialog(
                count = dlg.ids.size,
                onConfirm = { baseName, prefix, suffix ->
                    viewModel.bulkRename(dlg.ids, baseName, prefix, suffix)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.ImagesToPdf -> {
            ImagesToPdfDialog(
                imageCount = dlg.imageIds.size,
                onConfirm = { pdfName ->
                    viewModel.createPdfFromSelectedImages(dlg.imageIds, pdfName, dlg.inVault)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.CompressZip -> {
            CompressZipDialog(
                initialName = "archivo_${System.currentTimeMillis() / 1000}.zip",
                onConfirm = { zipName, level, pwd ->
                    viewModel.compressEntriesToZip(dlg.ids, zipName, dlg.inVault, level, pwd)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.DeleteEntries -> {
            DeleteConfirmDialog(
                count = dlg.ids.size,
                itemName = dlg.itemName,
                onMoveToTrash = {
                    viewModel.deleteEntries(dlg.ids, permanently = false)
                    activeDialog = null
                },
                onPermanentDeleteConfirmed = {
                    viewModel.deleteEntries(dlg.ids, permanently = true)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.LockFolder -> {
            FolderLockConfigDialog(
                folder = dlg.folder,
                onConfirmLock = { useCustom, secret, method ->
                    viewModel.lockFolder(dlg.folder, useCustom, secret, method)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.DestinationMove -> {
            val folders = remember(allFiles, dlg.ids) {
                allFiles.filter { it.isFolder && !it.inTrash && !it.isDecoy && it.id !in dlg.ids }
            }
            DestinationPickerDialog(
                title = if (dlg.copyInstead) "Copiar a..." else "Mover a...",
                folders = folders,
                allowVault = uiState.isVaultUnlocked || !settings.protectVault || !settings.hasCredentialConfigured,
                onSelectDestination = { parentId, inVault ->
                    viewModel.moveEntriesToFolderDirect(dlg.ids, parentId, inVault, dlg.copyInstead)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.PermanentDeleteTrashItem -> {
            DoubleConfirmPermanentDeleteDialog(
                title = "Eliminar definitivamente",
                message = "¿Seguro que deseas eliminar \"${dlg.entry.name}\"? Se sobrescribirán los datos en disco y no se podrá restaurar.",
                onConfirm = {
                    viewModel.permanentlyDeleteTrashItem(dlg.entry)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        ActiveDialog.EmptyTrashDoubleConfirm -> {
            DoubleConfirmPermanentDeleteDialog(
                title = "Vaciar Papelera Segura",
                message = "Se eliminarán y sobrescribirán de forma permanente todos los elementos de la Papelera (${trashFiles.size}).",
                onConfirm = {
                    viewModel.emptyTrash()
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.PickColorTag -> {
            ColorTagPickerDialog(
                currentTag = dlg.entry.colorTag,
                onSelectTag = { tag ->
                    viewModel.setColorTag(dlg.entry, tag)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.EncryptMgencPrompt -> {
            PasswordPromptDialog(
                title = "Cifrar \"${dlg.entry.name}\"",
                subtitle = "Se creará un paquete cifrado .mgenc con PBKDF2 y AES-256-GCM.",
                confirmLabel = "Cifrar",
                onConfirm = { pwd ->
                    viewModel.encryptFileToMgenc(dlg.entry, pwd)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.DecryptMgencPrompt -> {
            PasswordPromptDialog(
                title = "Descifrar \"${dlg.entry.name}\"",
                subtitle = "Introduce la contraseña AES-256-GCM para extraer el archivo original.",
                confirmLabel = "Descifrar",
                onConfirm = { pwd ->
                    viewModel.decryptMgencFile(dlg.entry, pwd)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        ActiveDialog.ExportBackupPasswordPrompt -> {
            PasswordPromptDialog(
                title = "Exportar respaldo cifrado (.mgbak)",
                subtitle = "Empaqueta tu bóveda, carpetas protegidas, favoritos, etiquetas y ajustes en AES-256-GCM.",
                confirmLabel = "Continuar",
                onConfirm = { pwd ->
                    pendingBackupPassword = pwd
                    activeDialog = null
                    backupCreateLauncher.launch("Respaldo_MiGestor.mgbak")
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.RestoreBackupUriPrompt -> {
            PasswordPromptDialog(
                title = "Restaurar respaldo (.mgbak)",
                subtitle = "Introduce la contraseña elegida al exportar este archivo .mgbak.",
                confirmLabel = "Restaurar",
                onConfirm = { pwd ->
                    viewModel.restoreEncryptedBackupFromUri(dlg.uri, pwd)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        is ActiveDialog.RestoreBackupEntryPrompt -> {
            PasswordPromptDialog(
                title = "Restaurar \"${dlg.entry.name}\"",
                subtitle = "Introduce la contraseña AES-256-GCM de este respaldo cifrado.",
                confirmLabel = "Restaurar",
                onConfirm = { pwd ->
                    viewModel.restoreEncryptedBackupFromEntry(dlg.entry, pwd)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        null -> Unit
    }
}

@Composable
private fun MiGestorBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        MainTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                MainTab.INICIO -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                MainTab.EXPLORAR -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
                MainTab.BOVEDA -> if (selected) Icons.Filled.Lock else Icons.Outlined.Lock
                MainTab.PAPELERA -> if (selected) Icons.Filled.Delete else Icons.Outlined.Delete
                MainTab.AJUSTES -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_tab_${tab.route}")
            )
        }
    }
}

@Composable
private fun MiGestorNavRail(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        MainTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                MainTab.INICIO -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                MainTab.EXPLORAR -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
                MainTab.BOVEDA -> if (selected) Icons.Filled.Lock else Icons.Outlined.Lock
                MainTab.PAPELERA -> if (selected) Icons.Filled.Delete else Icons.Outlined.Delete
                MainTab.AJUSTES -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag("rail_tab_${tab.route}")
            )
        }
    }
}
