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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.ui.screens.ClientAddonHubScreen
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
    const val ADDON = "addon"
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
            if (modes.size <= 1) return

            val effectiveTarget = if (thermalThrottled) 60f else targetFps.coerceIn(60, 300).toFloat()
            val chosen = if (thermalThrottled) {
                modes.minByOrNull { it.refreshRate }
            } else {
                modes.filter { it.refreshRate <= effectiveTarget + 1f }.maxByOrNull { it.refreshRate }
                    ?: modes.maxByOrNull { it.refreshRate }
            }
            val newModeId = chosen?.modeId ?: 0
            val params = window.attributes
            if (params.preferredDisplayModeId != newModeId) {
                params.preferredDisplayModeId = newModeId
                window.attributes = params
            }
        } catch (_: Exception) {
            // Safe fallback on devices restricting display mode switching
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce forced landscape orientation without triggering redundant WMS sync if already set via manifest
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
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
            val selectionState by vm.selectionState.collectAsStateWithLifecycle()
            val addonValidation by vm.addonValidation.collectAsStateWithLifecycle()
            val isAddonExporting by vm.isAddonExporting.collectAsStateWithLifecycle()
            val addonNeedsResync by vm.addonNeedsResync.collectAsStateWithLifecycle()
            val cacheStatusText by vm.cacheStatusText.collectAsStateWithLifecycle()

            var showVersionsSheet by remember { mutableStateOf(false) }
            var showProfileSheet by remember { mutableStateOf(false) }
            var showExitDialog by remember { mutableStateOf(false) }
            var pickedEmailFromDevice by remember { mutableStateOf<String?>(null) }
            val deviceRefreshRateHz = remember { getDeviceMaxRefreshRateHz() }
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val lifecycleOwner = LocalLifecycleOwner.current
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            BackHandler(
                enabled = currentRoute == Routes.HOME &&
                    !showVersionsSheet &&
                    !showProfileSheet &&
                    importDialogResult == null &&
                    !showExitDialog
            ) {
                showExitDialog = true
            }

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
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            vm.refreshOverlayPermission()
                            if (!active) {
                                active = true
                                frames = 0
                                startNs = 0L
                                Choreographer.getInstance().postFrameCallback(cb)
                            }
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            active = false
                            Choreographer.getInstance().removeFrameCallback(cb)
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose {
                    active = false
                    Choreographer.getInstance().removeFrameCallback(cb)
                    lifecycleOwner.lifecycle.removeObserver(obs)
                }
            }

            // Apply high refresh rate target (60–300 FPS) after first frame to avoid blocking SurfaceSyncGroup
            LaunchedEffect(settings.overlayConfig.targetFps, settings.overlayConfig.ecoFriendlyMode) {
                withFrameNanos { }
                applyPreferredRefreshRate(
                    targetFps = settings.overlayConfig.targetFps,
                    thermalThrottled = settings.overlayConfig.ecoFriendlyMode && settings.overlayConfig.targetFps > 80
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

            val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                vm.onLegacyStoragePermissionResult(granted)
            }

            LaunchedEffect(Unit) {
                vm.requestLegacyStoragePermission.collect {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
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

            val saveMcAddonSafLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                if (uri != null) vm.savePendingAddonToUri(uri)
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
                                selected = currentRoute == Routes.ADDON,
                                onClick = { navigateTab(Routes.ADDON) },
                                icon = { Icon(Icons.Filled.Extension, contentDescription = null) },
                                label = { Text("Add-on") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.OVERLAY,
                                onClick = { navigateTab(Routes.OVERLAY) },
                                icon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                label = { Text("HUD") }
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
                                        isAnyModalOpen = showVersionsSheet || showProfileSheet || showExitDialog || importDialogResult != null,
                                        cacheStatusText = cacheStatusText,
                                        onOpenProfile = { showProfileSheet = true },
                                        onLaunchMinecraft = { vm.launchMinecraft() },
                                        onOpenVersionPicker = { showVersionsSheet = true },
                                        onOpenOverlayEngine = { navigateTab(Routes.OVERLAY) },
                                        onOpenAddonHub = { navigateTab(Routes.ADDON) },
                                        addonStatusLabel = settings.addonStatus.installState.label,
                                        onToggleOverlayQuick = {
                                            if (isOverlayRunning) vm.stopFloatingOverlay()
                                            else requestStartOverlayWithPermissions()
                                        },
                                        onUpdateOverlayConfig = vm::updateOverlayConfig,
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

                                composable(Routes.ADDON) {
                                    ClientAddonHubScreen(
                                        overlayConfig = settings.overlayConfig,
                                        selection = selectionState,
                                        addonStatus = settings.addonStatus,
                                        addonValidation = addonValidation,
                                        isAddonExporting = isAddonExporting,
                                        addonNeedsResync = addonNeedsResync,
                                        onUpdateOverlayConfig = vm::updateOverlayConfig,
                                        onInstallImportAddon = vm::installOrImportBedrockAddon,
                                        onSaveAddonManual = {
                                            vm.prepareManualMcAddonExport { fileName ->
                                                saveMcAddonSafLauncher.launch(fileName)
                                            }
                                        },
                                        onCheckAddonStatus = vm::checkBedrockAddonStatus,
                                        onConfirmAddonInstalled = vm::confirmAddonInstalledInMinecraft,
                                        onStepPlayer = vm::stepPlayerPosition,
                                        onSetPlayerPos = vm::setPlayerPosition,
                                        onSelectPos1 = { vm.selectPosition1() },
                                        onSelectPos2 = { vm.selectPosition2() },
                                        onSelect3DArea = vm::select3DArea,
                                        onMarkArea = vm::markSelectedArea,
                                        onToggleLock = vm::toggleSelectionLock,
                                        onReselect = vm::reselectArea,
                                        onClearSelection = vm::clearSelection,
                                        onUndoSelection = vm::undoSelection,
                                        onRedoSelection = vm::redoSelection,
                                        onShowSelection = { vm.setSelectionVisibility(true) },
                                        onHideSelection = { vm.setSelectionVisibility(false) },
                                        onResetSelection = vm::resetSelection,
                                        onUpdateSelectionColor = vm::updateSelectionColor,
                                        onUpdateSelectionTransparency = vm::updateSelectionTransparency,
                                        onApplyPreset = vm::applyBuildingPreset,
                                        onSaveArea = vm::saveCurrentSelectedArea,
                                        onSavePresetArea = vm::savePresetBuildingArea,
                                        onLoadArea = vm::loadSavedArea,
                                        onApplySavedAtMyPosition = vm::applySavedAreaAtMyPosition,
                                        onSetAnchorMode = vm::setAnchorMode,
                                        onSetOrientation = vm::setPlacementOrientation,
                                        onSetSingleChunkMode = vm::setSingleChunkMode,
                                        onSetManualCoords = vm::setManualSelectionCoordinates,
                                        onDeleteArea = vm::deleteSavedArea,
                                        onShowCopiedToast = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        },
                                        onOpenOverlayTab = { navigateTab(Routes.OVERLAY) }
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
                                        onUpdateControlOpacity = vm::updateControlOpacity,
                                        onToggleControlVisibility = vm::toggleControlVisibility,
                                        onResetLayout = vm::resetCurrentControlLayout,
                                        onOptimizeCache = vm::optimizeMemoryNow,
                                        onOpenChunkAddonTab = { navigateTab(Routes.ADDON) }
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
                                        onClearExportCache = vm::clearExportCache,
                                        onSetAutoClearGameCache = vm::setAutoClearGameCache,
                                        onClearGameSkinCacheNow = vm::clearGameSkinCacheNow,
                                        onOpenGuidedCacheSettings = vm::openGuidedMinecraftCacheSettings,
                                        cacheStatusText = cacheStatusText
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
                        onSaveAndLaunch = { email, tag, xboxTag, linkXbox ->
                            vm.saveGamerProfile(
                                email = email,
                                gamertag = tag,
                                xboxLinkedGamertag = xboxTag,
                                linkWithXbox = linkXbox,
                                launchAfterSave = true
                            )
                        },
                        onSaveOnly = { email, tag, xboxTag, linkXbox ->
                            vm.saveGamerProfile(
                                email = email,
                                gamertag = tag,
                                xboxLinkedGamertag = xboxTag,
                                linkWithXbox = linkXbox,
                                launchAfterSave = false
                            )
                        },
                        onSyncGamertagOnXbox = { customTag ->
                            vm.openXboxChangeGamertagPortal(customTag)
                        },
                        onOpenXboxAccount = { vm.openXboxAccountManager() },
                        onExportActiveSkin = {
                            activeSkin?.let {
                                showProfileSheet = false
                                vm.importSkinToMinecraft(it, activePixels)
                            }
                        },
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
                        onOpenGuidedCacheClear = { vm.openGuidedMinecraftCacheSettings() },
                        onDismiss = vm::dismissImportDialog
                    )
                }

                if (showExitDialog) {
                    ExitConfirmationDialog(
                        isOverlayRunning = isOverlayRunning,
                        onConfirmExit = {
                            showExitDialog = false
                            finish()
                        },
                        onDismiss = { showExitDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExitConfirmationDialog(
    isOverlayRunning: Boolean,
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("exit_confirmation_dialog"),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                    )
                )
            ),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.cd_exit_app),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.exit_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(
                        if (isOverlayRunning) R.string.exit_dialog_message_overlay_active
                        else R.string.exit_dialog_message
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onConfirmExit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("exit_dialog_yes_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.exit_dialog_yes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("exit_dialog_no_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.exit_dialog_no),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
