package com.example

import android.accounts.AccountManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.SettingsRepository
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.SkinSource
import com.example.ui.MainViewModel
import com.example.ui.components.GamerProfileSheet
import com.example.ui.components.LauncherPlayBottomDock
import com.example.ui.components.MinecraftImportResultDialog
import com.example.ui.components.SupportedVersionsSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MySkinsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinEditorScreen
import com.example.ui.screens.SkinLibraryScreen
import com.example.ui.theme.BlockCraftTheme
import java.util.Locale
import kotlin.math.roundToInt

private object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val MY_SKINS = "my_skins"
    const val SETTINGS = "settings"
    const val EDITOR = "editor"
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
            maxRate.roundToInt()
        } catch (_: Exception) {
            60
        }
    }

    private fun applyPreferredRefreshRate(profile: PerformanceProfile) {
        try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val modes = display.supportedModes
            if (modes.isEmpty()) return

            val targetMode = when (profile) {
                PerformanceProfile.HIGH_REFRESH -> modes.maxByOrNull { it.refreshRate }
                PerformanceProfile.LOW_END_LITE -> modes.minByOrNull { it.refreshRate }
                PerformanceProfile.BALANCED -> null
            }
            val params = window.attributes
            params.preferredDisplayModeId = targetMode?.modeId ?: 0
            window.attributes = params
        } catch (_: Exception) {
            // Safe fallback on devices restricting mode switching
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

            var showVersionsSheet by remember { mutableStateOf(false) }
            var showProfileSheet by remember { mutableStateOf(false) }
            var pickedEmailFromDevice by remember { mutableStateOf<String?>(null) }
            val deviceRefreshRateHz = remember { getDeviceMaxRefreshRateHz() }
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            LaunchedEffect(settings.performanceProfile) {
                applyPreferredRefreshRate(settings.performanceProfile)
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
                val showTopLevelNav = currentRoute in listOf(
                    Routes.HOME, Routes.LIBRARY, Routes.MY_SKINS, Routes.SETTINGS
                )

                val (activeSkin, activePixels) = vm.getActiveSkin(settings.activeSkinId)
                val selectedVersion = vm.getSelectedVersion(settings.selectedVersionId)

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (showTopLevelNav && !useNavRail) {
                                Column {
                                    if (currentRoute != Routes.SETTINGS) {
                                        LauncherPlayBottomDock(
                                            activeSkin = activeSkin,
                                            activePixels = activePixels,
                                            selectedVersion = selectedVersion,
                                            installedInfo = installedInfo,
                                            onOpenVersionPicker = { showVersionsSheet = true },
                                            onLaunchMinecraft = { vm.launchMinecraft() }
                                        )
                                    }
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.HOME,
                                            onClick = {
                                                navController.navigate(Routes.HOME) {
                                                    popUpTo(Routes.HOME) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            },
                                            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_home)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.LIBRARY,
                                            onClick = {
                                                navController.navigate(Routes.LIBRARY) {
                                                    popUpTo(Routes.HOME)
                                                    launchSingleTop = true
                                                }
                                            },
                                            icon = { Icon(Icons.Filled.Collections, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_library)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.MY_SKINS,
                                            onClick = {
                                                navController.navigate(Routes.MY_SKINS) {
                                                    popUpTo(Routes.HOME)
                                                    launchSingleTop = true
                                                }
                                            },
                                            icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_my_skins)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == Routes.SETTINGS,
                                            onClick = {
                                                navController.navigate(Routes.SETTINGS) {
                                                    popUpTo(Routes.HOME)
                                                    launchSingleTop = true
                                                }
                                            },
                                            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_settings)) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (showTopLevelNav && useNavRail) {
                                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                    NavigationRailItem(
                                        selected = currentRoute == Routes.HOME,
                                        onClick = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.HOME) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_home)) }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == Routes.LIBRARY,
                                        onClick = {
                                            navController.navigate(Routes.LIBRARY) {
                                                popUpTo(Routes.HOME)
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Filled.Collections, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_library)) }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == Routes.MY_SKINS,
                                        onClick = {
                                            navController.navigate(Routes.MY_SKINS) {
                                                popUpTo(Routes.HOME)
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_my_skins)) }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == Routes.SETTINGS,
                                        onClick = {
                                            navController.navigate(Routes.SETTINGS) {
                                                popUpTo(Routes.HOME)
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_settings)) }
                                    )
                                }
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
                                            supportedVersions = vm.supportedVersions,
                                            performanceProfile = settings.performanceProfile,
                                            deviceRefreshRateHz = deviceRefreshRateHz,
                                            totalSavedCount = savedSkins.size,
                                            gamerEmail = settings.gamerEmail,
                                            gamerTag = settings.gamerTag,
                                            isProfileConnected = settings.isProfileConnected,
                                            isAnyModalOpen = showVersionsSheet || showProfileSheet || importDialogResult != null,
                                            onOpenProfile = { showProfileSheet = true },
                                            onLaunchMinecraft = { vm.launchMinecraft() },
                                            onOpenVersionPicker = { showVersionsSheet = true },
                                            onSelectPerformanceProfile = vm::setPerformanceProfile,
                                        onImportActiveSkin = {
                                            activeSkin?.let { vm.importSkinToMinecraft(it, activePixels) }
                                        },
                                        onRandomizeQuickSkin = {
                                            vm.openRandomSkinInEditor()
                                            navController.navigate(Routes.EDITOR)
                                        },
                                        onOpenSkinEditor = {
                                            if (activeSkin != null) {
                                                vm.openSkinInEditor(activeSkin)
                                            } else {
                                                vm.startNewBlankSkin()
                                            }
                                            navController.navigate(Routes.EDITOR)
                                        },
                                        onOpenSkinLibrary = {
                                            navController.navigate(Routes.LIBRARY)
                                        },
                                        onOpenMySkins = {
                                            navController.navigate(Routes.MY_SKINS)
                                        },
                                        onOpenDownloads = {
                                            navController.navigate(Routes.DOWNLOADS)
                                        }
                                    )
                                }

                                composable(Routes.EDITOR) {
                                    SkinEditorScreen(
                                        state = editorState,
                                        showGrid = settings.showEditorGrid,
                                        characterModels = vm.defaultCharacterModels,
                                        characterModelPreviews = vm.characterModelPreviews,
                                        onBack = { navController.popBackStack() },
                                        onUpdateName = vm::updateEditorName,
                                        onUpdateModel = vm::updateEditorModel,
                                        onSelectCharacterModel = vm::applyCharacterModel,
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
                                        onRandomize = vm::randomizeSkinInEditor,
                                        onNewBlank = { vm.startFromEmptyCanvas(editorState.modelType) },
                                        onSaveOnly = { vm.saveEditorSkin(andImportToMinecraft = false) },
                                        onSaveAndImportToMinecraft = { vm.saveEditorSkin(andImportToMinecraft = true) }
                                    )
                                }

                                composable(Routes.LIBRARY) {
                                    SkinLibraryScreen(
                                        skins = librarySkins,
                                        pixelPreviews = libraryPixelPreviews,
                                        onImportPngFromPhone = { importPngLauncher.launch(arrayOf("image/png")) },
                                        onSurpriseRandomSkin = {
                                            vm.openRandomSkinInEditor()
                                            navController.navigate(Routes.EDITOR)
                                        },
                                        onGenerateMoreSkins = { cat -> vm.generateMoreLibrarySkins(cat, 12) },
                                        onDownloadSkin = { item, fav -> vm.downloadLibrarySkin(item, fav) },
                                        onEditSkin = { item ->
                                            vm.openLibrarySkinInEditor(item)
                                            navController.navigate(Routes.EDITOR)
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
                                            vm.startNewBlankSkin()
                                            navController.navigate(Routes.EDITOR)
                                        },
                                        onEditSkin = { skin ->
                                            vm.openSkinInEditor(skin)
                                            navController.navigate(Routes.EDITOR)
                                        },
                                        onRenameSkin = vm::renameSavedSkin,
                                        onToggleFavorite = vm::toggleFavorite,
                                        onDuplicateSkin = vm::duplicateSavedSkin,
                                        onDeleteSkin = vm::deleteSavedSkin,
                                        onImportToMinecraft = { skin -> vm.importSkinToMinecraft(skin) }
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
                                if (useNavRail && showTopLevelNav && currentRoute != Routes.SETTINGS) {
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
                                    null,
                                    null,
                                    null,
                                    null,
                                    null,
                                    null,
                                    null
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
