package com.example

import android.Manifest
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.SettingsRepository
import com.example.domain.model.SkinSource
import com.example.ui.MainViewModel
import com.example.ui.components.GamerProfileSheet
import com.example.ui.components.LauncherPlayBottomDock
import com.example.ui.components.MinecraftImportResultDialog
import com.example.ui.components.SupportedVersionsSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MySkinsScreen
import com.example.ui.screens.OverlayEngineScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinEditorScreen
import com.example.ui.screens.SkinLibraryScreen
import com.example.ui.theme.BlockCraftTheme
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private object Routes {
    const val HOME = "home"
    const val OVERLAY = "overlay"
    const val EDITOR = "editor"
    const val LIBRARY = "library"
    const val MY_SKINS = "my_skins"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val tag = SettingsRepository.getSavedLanguageTagSync(newBase)
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    private fun getDeviceMaxRefreshRateHz(): Int {
        return try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val modes = display?.supportedModes
            val maxRate = modes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
            maxRate.roundToInt().coerceAtLeast(60)
        } catch (_: Exception) {
            60
        }
    }

    private fun applyPreferredRefreshRate(targetFps: Int, thermalThrottled: Boolean) {
        try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val modes = display.supportedModes
            if (modes.isEmpty()) return

            val effectiveTarget = if (thermalThrottled) 60f else targetFps.coerceIn(60, 300).toFloat()
            val chosen = if (thermalThrottled) {
                modes.minByOrNull { it.refreshRate }
            } else {
                modes.filter { it.refreshRate <= effectiveTarget + 1f }.maxByOrNull { it.refreshRate }
                    ?: modes.maxByOrNull { it.refreshRate }
            }
            val params = window.attributes
            params.preferredDisplayModeId = chosen?.modeId ?: 0
            window.attributes = params
        } catch (_: Exception) {
            // Safe fallback on devices restricting display mode switching
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce forced landscape orientation upon launch
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()

        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val savedSkins by vm.savedSkins.collectAsStateWithLifecycle()
            val pixelCache by vm.skinPixelCache.collectAsStateWithLifecycle()
            val exportedFiles by vm.exportedFiles.collectAsStateWithLifecycle()
            val storageStats by vm.storageStats.collectAsStateWithLifecycle()
            val installedInfo by vm.installedMinecraftInfo.collectAsStateWithLifecycle()
            val isMinecraftInstalled by vm.isMinecraftInstalled.collectAsStateWithLifecycle()
            val editorState by vm.editorState.collectAsStateWithLifecycle()
            val importDialogResult by vm.importDialogResult.collectAsStateWithLifecycle()
            val librarySkins by vm.librarySkins.collectAsStateWithLifecycle()
            val libraryPixelPreviews by vm.libraryPixelPreviewCache.collectAsStateWithLifecycle()
            val isWebImporting by vm.isWebImporting.collectAsStateWithLifecycle()
            val hasOverlayPermission by vm.hasOverlayPermission.collectAsStateWithLifecycle()
            val isOverlayRunning by vm.isOverlayRunning.collectAsStateWithLifecycle()
            val telemetry by vm.telemetry.collectAsStateWithLifecycle()

            var showVersionsSheet by remember { mutableStateOf(false) }
            var showProfileSheet by remember { mutableStateOf(false) }
            var pickedEmailFromDevice by remember { mutableStateOf<String?>(null) }
            val deviceRefreshRateHz = remember { getDeviceMaxRefreshRateHz() }
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val lifecycleOwner = LocalLifecycleOwner.current
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            // Real-time Choreographer FPS measurement inside the app
            DisposableEffect(lifecycleOwner) {
                vm.updateDeviceDisplayMetrics(deviceRefreshRateHz)
                var active = true
                var frames = 0
                var startNs = 0L
                val cb = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (!active) return
                        if (startNs == 0L) startNs = frameTimeNanos
                        frames++
                        val diff = frameTimeNanos - startNs
                        if (diff >= 800_000_000L) {
                            val fps = (frames * 1_000_000_000.0 / diff).roundToInt().coerceIn(1, 360)
                            vm.updateDeviceDisplayMetrics(deviceRefreshRateHz, fps)
                            frames = 0
                            startNs = frameTimeNanos
                        }
                        Choreographer.getInstance().postFrameCallback(this)
                    }
                }
                Choreographer.getInstance().postFrameCallback(cb)

                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        vm.refreshOverlayPermission()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose {
                    active = false
                    Choreographer.getInstance().removeFrameCallback(cb)
                    lifecycleOwner.lifecycle.removeObserver(obs)
                }
            }

            // Apply high refresh rate target (60–300 FPS) with automatic thermal guard step-down
            LaunchedEffect(settings.overlayConfig.targetFps, telemetry.thermalThrottleEngaged) {
                applyPreferredRefreshRate(
                    targetFps = settings.overlayConfig.targetFps,
                    thermalThrottled = telemetry.thermalThrottleEngaged
                )
            }

            LaunchedEffect(Unit) {
                vm.snackbarMessages.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            LaunchedEffect(Unit) {
                vm.recreateRequested.collect {
                    recreate()
                }
            }

            val overlayPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                vm.refreshOverlayPermission()
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    vm.startFloatingOverlay()
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                vm.startFloatingOverlay()
            }

            fun requestStartOverlayWithPermissions() {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    runCatching { overlayPermissionLauncher.launch(intent) }
                        .onFailure {
                            scope.launch {
                                snackbarHostState.showSnackbar("Enable 'Display over other apps' in Android Settings.")
                            }
                        }
                    return
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    vm.startFloatingOverlay()
                }
            }

            val pickSavedAccountLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val chosenEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                if (!chosenEmail.isNullOrBlank()) {
                    pickedEmailFromDevice = chosenEmail.trim()
                }
            }

            val importPngLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.importPngFromPhone(uri)
            }

            val savePngSafLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("image/png")
            ) { uri ->
                if (uri != null) vm.savePendingPngToUri(uri)
            }

            val saveMcPackSafLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                if (uri != null) vm.savePendingMcPackToUri(uri)
            }

            BlockCraftTheme(themeMode = settings.themeMode) {
                val (activeSkin, activePixels) = vm.getActiveSkin(settings.activeSkinId)
                val selectedVersion = vm.getSelectedVersion(settings.selectedVersionId)

                fun navigateTab(route: String) {
                    navController.navigate(route) {
                        popUpTo(Routes.HOME) { inclusive = (route == Routes.HOME) }
                        launchSingleTop = true
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Forced-Landscape Persistent Side NavigationRail
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            NavigationRailItem(
                                selected = currentRoute == Routes.HOME,
                                onClick = { navigateTab(Routes.HOME) },
                                icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_home)) }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.OVERLAY,
                                onClick = { navigateTab(Routes.OVERLAY) },
                                icon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                label = { Text("Overlay") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.EDITOR,
                                onClick = { navigateTab(Routes.EDITOR) },
                                icon = { Icon(Icons.Filled.Brush, contentDescription = null) },
                                label = { Text("Studio") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.LIBRARY,
                                onClick = { navigateTab(Routes.LIBRARY) },
                                icon = { Icon(Icons.Filled.Collections, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_library)) }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.MY_SKINS || currentRoute == Routes.DOWNLOADS,
                                onClick = { navigateTab(Routes.MY_SKINS) },
                                icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_my_skins)) }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.SETTINGS,
                                onClick = { navigateTab(Routes.SETTINGS) },
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_settings)) }
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.HOME,
                                modifier = Modifier.weight(1f)
                            ) {
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        activeSkin = activeSkin,
                                        activePixels = activePixels,
                                        installedInfo = installedInfo,
                                        selectedVersion = selectedVersion,
                                        performanceProfile = settings.performanceProfile,
                                        overlayConfig = settings.overlayConfig,
                                        telemetry = telemetry,
                                        hasOverlayPermission = hasOverlayPermission,
                                        isOverlayRunning = isOverlayRunning,
                                        gamerEmail = settings.gamerEmail,
                                        gamerTag = settings.gamerTag,
                                        isProfileConnected = settings.isProfileConnected,
                                        isAnyModalOpen = showVersionsSheet || showProfileSheet || importDialogResult != null,
                                        onOpenProfile = { showProfileSheet = true },
                                        onLaunchMinecraft = { vm.launchMinecraft() },
                                        onOpenVersionPicker = { showVersionsSheet = true },
                                        onOpenOverlayEngine = { navigateTab(Routes.OVERLAY) },
                                        onToggleOverlayQuick = {
                                            if (isOverlayRunning) vm.stopFloatingOverlay()
                                            else requestStartOverlayWithPermissions()
                                        },
                                        onUpdateOverlayConfig = vm::updateOverlayConfig,
                                        onOptimizeMemory = vm::optimizeMemoryNow,
                                        onImportActiveSkin = {
                                            activeSkin?.let { vm.importSkinToMinecraft(it, activePixels) }
                                        },
                                        onRandomizeQuickSkin = {
                                            vm.openRandomSkinInEditor()
                                            navigateTab(Routes.EDITOR)
                                        },
                                        onOpenCharacterStudio = {
                                            navigateTab(Routes.EDITOR)
                                        }
                                    )
                                }

                                composable(Routes.OVERLAY) {
                                    OverlayEngineScreen(
                                        config = settings.overlayConfig,
                                        telemetry = telemetry,
                                        hasOverlayPermission = hasOverlayPermission,
                                        isOverlayRunning = isOverlayRunning,
                                        onRequestOverlayPermission = { requestStartOverlayWithPermissions() },
                                        onStartOverlay = { requestStartOverlayWithPermissions() },
                                        onStopOverlay = vm::stopFloatingOverlay,
                                        onUpdateConfig = vm::updateOverlayConfig,
                                        onApplyPreset = vm::applyControlPreset,
                                        onMoveControl = vm::moveControlElement,
                                        onResizeControl = vm::resizeControlElement,
                                        onOptimizeMemory = vm::optimizeMemoryNow,
                                        onLaunchWithOverlay = { vm.launchMinecraft() }
                                    )
                                }

                                composable(Routes.EDITOR) {
                                    SkinEditorScreen(
                                        state = editorState,
                                        showGrid = settings.showEditorGrid,
                                        onSetDynamicMode = vm::setEditorDynamicMode,
                                        onUpdateCharacterBuild = vm::updateCharacterBuild,
                                        onUpdateName = vm::updateEditorName,
                                        onUpdateModel = vm::updateEditorModel,
                                        onSelectPart = vm::selectEditorPart,
                                        onSelectFace = vm::selectEditorFace,
                                        onSelectLayer = vm::selectEditorLayer,
                                        onSelectTool = vm::selectEditorTool,
                                        onSelectColor = vm::selectEditorColor,
                                        onToggleMirror = vm::toggleMirrorMode,
                                        onToggleOverlay3D = vm::toggleOverlayVisibility,
                                        onBeginStroke = vm::pushUndoSnapshotIfNeeded,
                                        onPixelInput = vm::applyPixelTap,
                                        onUndo = vm::undo,
                                        onRedo = vm::redo,
                                        onApplyWardrobe = vm::applyWardrobeItem,
                                        onRandomize = vm::randomizeCharacterBuild,
                                        onNewBlank = { vm.startFromEmptyCanvas(editorState.modelType) },
                                        onSaveOnly = { vm.saveEditorSkin(andImportToMinecraft = false) },
                                        onSaveAndImportToMinecraft = { vm.saveEditorSkin(andImportToMinecraft = true) }
                                    )
                                }

                                composable(Routes.LIBRARY) {
                                    SkinLibraryScreen(
                                        skins = librarySkins,
                                        pixelPreviews = libraryPixelPreviews,
                                        isWebImporting = isWebImporting,
                                        onImportPngFromPhone = { importPngLauncher.launch(arrayOf("image/png")) },
                                        onImportFromWebUrl = { url, name, model ->
                                            vm.importSkinFromWebUrl(url, name, model)
                                        },
                                        onImportByUsername = { username, model ->
                                            vm.importSkinByUsername(username, model)
                                        },
                                        onOpenExternalRepo = vm::openExternalSkinRepo,
                                        onOpenMarketplace = vm::openMinecraftMarketplace,
                                        onSurpriseRandomSkin = {
                                            vm.openRandomSkinInEditor()
                                            navigateTab(Routes.EDITOR)
                                        },
                                        onGenerateMoreSkins = { cat -> vm.generateMoreLibrarySkins(cat, 12) },
                                        onDownloadSkin = { item, fav -> vm.downloadLibrarySkin(item, fav) },
                                        onEditSkin = { item ->
                                            vm.openLibrarySkinInEditor(item)
                                            navigateTab(Routes.EDITOR)
                                        },
                                        onImportToMinecraft = { item -> vm.importLibrarySkinDirectly(item) }
                                    )
                                }

                                composable(Routes.MY_SKINS) {
                                    MySkinsScreen(
                                        skins = savedSkins,
                                        pixelCache = pixelCache,
                                        activeSkinId = activeSkin?.id,
                                        onSetActiveSkin = vm::setActiveSkin,
                                        onCreateNewSkin = {
                                            vm.startNewDynamicCharacter()
                                            navigateTab(Routes.EDITOR)
                                        },
                                        onEditSkin = { skin ->
                                            vm.openSkinInEditor(skin)
                                            navigateTab(Routes.EDITOR)
                                        },
                                        onRenameSkin = vm::renameSavedSkin,
                                        onToggleFavorite = vm::toggleFavorite,
                                        onDuplicateSkin = vm::duplicateSavedSkin,
                                        onDeleteSkin = vm::deleteSavedSkin,
                                        onImportToMinecraft = { skin -> vm.importSkinToMinecraft(skin) },
                                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) }
                                    )
                                }

                                composable(Routes.DOWNLOADS) {
                                    DownloadsScreen(
                                        exportedFiles = exportedFiles,
                                        downloadedSkins = savedSkins.filter { it.source == SkinSource.DOWNLOADED },
                                        onBack = { navController.popBackStack() },
                                        onOpenPackInMinecraft = vm::openExportedPackWithMinecraft,
                                        onDeleteExport = vm::deleteExportedFile,
                                        onExportDownloadedSkin = { skin -> vm.importSkinToMinecraft(skin) }
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        storageStats = storageStats,
                                        onSetThemeMode = vm::setThemeMode,
                                        onSetLanguage = vm::setLanguage,
                                        onSetShowGrid = vm::setShowEditorGrid,
                                        onClearExportCache = vm::clearExportCache
                                    )
                                }
                            }

                            if (currentRoute in listOf(Routes.LIBRARY, Routes.MY_SKINS)) {
                                LauncherPlayBottomDock(
                                    activeSkin = activeSkin,
                                    activePixels = activePixels,
                                    selectedVersion = selectedVersion,
                                    installedInfo = installedInfo,
                                    onOpenVersionPicker = { showVersionsSheet = true },
                                    onLaunchMinecraft = { vm.launchMinecraft() },
                                    modifier = Modifier.navigationBarsPadding()
                                )
                            }
                        }
                    }
                }

                if (showVersionsSheet) {
                    SupportedVersionsSheet(
                        selectedVersion = selectedVersion,
                        supportedVersions = vm.supportedVersions,
                        installedInfo = installedInfo,
                        onSelectVersion = vm::selectMinecraftVersion,
                        onDismiss = { showVersionsSheet = false }
                    )
                }

                if (showProfileSheet) {
                    GamerProfileSheet(
                        settings = settings,
                        activeSkin = activeSkin,
                        activePixels = activePixels,
                        installedInfo = installedInfo,
                        pickedSavedEmail = pickedEmailFromDevice,
                        onPickSavedEmail = {
                            runCatching {
                                val intent = AccountManager.newChooseAccountIntent(
                                    null, null, null, null, null, null, null
                                )
                                pickSavedAccountLauncher.launch(intent)
                            }.onFailure {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "No saved device email picker available — type your email below."
                                    )
                                }
                            }
                        },
                        onSaveAndLaunch = { email, tag ->
                            vm.saveGamerProfile(email, tag, launchAfterSave = true)
                        },
                        onSaveOnly = { email, tag ->
                            vm.saveGamerProfile(email, tag, launchAfterSave = false)
                        },
                        onOpenXboxAccount = { vm.openXboxAccountManager() },
                        onSignOut = {
                            pickedEmailFromDevice = null
                            vm.signOutGamerProfile()
                        },
                        onDismiss = { showProfileSheet = false }
                    )
                }

                importDialogResult?.let { result ->
                    MinecraftImportResultDialog(
                        result = result,
                        isMinecraftInstalled = isMinecraftInstalled,
                        onSavePngViaSaf = { savePngSafLauncher.launch("blockcraft_skin.png") },
                        onSaveMcPackViaSaf = { saveMcPackSafLauncher.launch(result.file.name) },
                        onInstallMinecraft = { vm.openMinecraftPlayStore() },
                        onDismiss = vm::dismissImportDialog
                    )
                }
            }
        }
    }
}
