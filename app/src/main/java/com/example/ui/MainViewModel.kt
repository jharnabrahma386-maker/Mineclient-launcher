package com.example.ui

import android.app.Application
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AddonValidationReport
import com.example.data.BedrockAddonManager
import com.example.data.InstalledMinecraftInfo
import com.example.data.LaunchResult
import com.example.data.McPackExportResult
import com.example.data.MinecraftIntegrationManager
import com.example.data.MinecraftSyncManager
import com.example.data.SettingsRepository
import com.example.data.SkinRepository
import com.example.data.StorageStats
import com.example.data.SystemTelemetryManager
import com.example.data.UserSettings
import com.example.domain.model.AddonInstallState
import com.example.domain.model.AddonStatusInfo
import com.example.domain.model.AnchorMode
import com.example.domain.model.AppLanguage
import com.example.domain.model.BlockPos
import com.example.domain.model.BlockSelectionState
import com.example.domain.model.BodyPart
import com.example.domain.model.BuildingPresetType
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.CubeFace
import com.example.domain.model.EditorTool
import com.example.domain.model.ExportedPackFile
import com.example.domain.model.LibrarySkinItem
import com.example.domain.model.SavedBuildingArea
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.PlacementOrientation
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.model.SystemTelemetrySnapshot
import com.example.domain.model.ThemeMode
import com.example.domain.skin.CharacterBuildConfig
import com.example.domain.skin.CharacterCustomizationEngine
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.SkinUvMap
import com.example.domain.skin.UnlimitedSkinGenerator
import com.example.domain.skin.WardrobeItem
import com.example.overlay.OverlayHudService
import com.example.overlay.OverlayStateBus
import com.example.ui.components.trimThumbnailCaches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLEncoder

data class EditorUiState(
    val editingSkinId: String? = null,
    val skinName: String = "Custom Character",
    val isDynamicBuilderMode: Boolean = true,
    val buildConfig: CharacterBuildConfig = CharacterBuildConfig(),
    val modelType: SkinModelType = SkinModelType.CLASSIC,
    val pixels: IntArray = CharacterCustomizationEngine.buildPixels(CharacterBuildConfig()),
    val selectedPart: BodyPart = BodyPart.HEAD,
    val selectedFace: CubeFace = CubeFace.FRONT,
    val selectedLayer: SkinLayer = SkinLayer.BASE,
    val selectedTool: EditorTool = EditorTool.PAINT,
    val selectedColor: Int = Color.rgb(82, 196, 26),
    val mirrorMode: Boolean = false,
    val showOverlayIn3D: Boolean = true,
    val undoStack: List<IntArray> = emptyList(),
    val redoStack: List<IntArray> = emptyList(),
    val hasUnsavedChanges: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val skinRepo = SkinRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val mcManager = MinecraftIntegrationManager(application)
    private val syncManager = MinecraftSyncManager(application)
    private val telemetryManager = SystemTelemetryManager(application)
    private val addonManager = BedrockAddonManager(application)

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _savedSkins = MutableStateFlow<List<SavedSkin>>(emptyList())
    val savedSkins: StateFlow<List<SavedSkin>> = _savedSkins.asStateFlow()

    private val _skinPixelCache = MutableStateFlow<Map<String, IntArray>>(emptyMap())
    val skinPixelCache: StateFlow<Map<String, IntArray>> = _skinPixelCache.asStateFlow()

    private val _exportedFiles = MutableStateFlow<List<ExportedPackFile>>(emptyList())
    val exportedFiles: StateFlow<List<ExportedPackFile>> = _exportedFiles.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _installedMinecraftInfo = MutableStateFlow(InstalledMinecraftInfo())
    val installedMinecraftInfo: StateFlow<InstalledMinecraftInfo> = _installedMinecraftInfo.asStateFlow()

    private val _isMinecraftInstalled = MutableStateFlow(false)
    val isMinecraftInstalled: StateFlow<Boolean> = _isMinecraftInstalled.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _importDialogResult = MutableStateFlow<McPackExportResult?>(null)
    val importDialogResult: StateFlow<McPackExportResult?> = _importDialogResult.asStateFlow()

    private val _isWebImporting = MutableStateFlow(false)
    val isWebImporting: StateFlow<Boolean> = _isWebImporting.asStateFlow()

    private val _hasOverlayPermission = MutableStateFlow(Settings.canDrawOverlays(application))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    val isOverlayRunning: StateFlow<Boolean> = OverlayStateBus.isRunning

    private val _telemetry = MutableStateFlow(SystemTelemetrySnapshot())
    val telemetry: StateFlow<SystemTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _selectionState = MutableStateFlow(BlockSelectionState())
    val selectionState: StateFlow<BlockSelectionState> = _selectionState.asStateFlow()

    private val _addonValidation = MutableStateFlow<AddonValidationReport?>(null)
    val addonValidation: StateFlow<AddonValidationReport?> = _addonValidation.asStateFlow()

    private val _isAddonExporting = MutableStateFlow(false)
    val isAddonExporting: StateFlow<Boolean> = _isAddonExporting.asStateFlow()

    private val _addonNeedsResync = MutableStateFlow(false)
    val addonNeedsResync: StateFlow<Boolean> = _addonNeedsResync.asStateFlow()

    private val _cacheStatusText = MutableStateFlow<String?>(null)
    val cacheStatusText: StateFlow<String?> = _cacheStatusText.asStateFlow()

    @Volatile
    private var deviceMaxHz: Int = 60

    @Volatile
    private var inAppMeasuredFps: Int = 60

    var pendingSafPixels: IntArray? = null
    var pendingSafFile: File? = null
    var pendingAddonFile: File? = null
    private var pendingLegacyPngExport: Pair<SavedSkin, IntArray>? = null

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _recreateRequested = MutableSharedFlow<Unit>()
    val recreateRequested = _recreateRequested.asSharedFlow()

    private val _requestLegacyStoragePermission = MutableSharedFlow<Unit>()
    val requestLegacyStoragePermission = _requestLegacyStoragePermission.asSharedFlow()

    val supportedVersions: List<MinecraftVersionInfo> = SkinPresets.supportedMinecraftVersions

    private val _librarySkins = MutableStateFlow<List<LibrarySkinItem>>(SkinPresets.libraryCatalog)
    val librarySkins: StateFlow<List<LibrarySkinItem>> = _librarySkins.asStateFlow()

    private val _libraryPixelPreviewCache = MutableStateFlow<Map<String, IntArray>>(emptyMap())
    val libraryPixelPreviewCache: StateFlow<Map<String, IntArray>> = _libraryPixelPreviewCache.asStateFlow()

    private val defaultFallbackPixels: IntArray =
        CharacterCustomizationEngine.buildPixels(CharacterBuildConfig())

    private var generatedCounter = 1
    private var lastAutoTrimMs = 0L

    init {
        loadInitialLibraryPreviews()
        refreshAll()
        observeOverlayConfigSync()
        startTelemetryLoop()
    }

    fun updateDeviceDisplayMetrics(maxHz: Int, measuredFps: Int? = null) {
        deviceMaxHz = maxHz.coerceAtLeast(60)
        if (measuredFps != null) {
            inAppMeasuredFps = measuredFps.coerceIn(1, 360)
        }
    }

    fun refreshOverlayPermission() {
        _hasOverlayPermission.value = Settings.canDrawOverlays(getApplication())
    }

    private fun observeOverlayConfigSync() {
        viewModelScope.launch {
            settings.collect { s ->
                OverlayStateBus.updateConfig(s.overlayConfig)
                _selectionState.update { cur ->
                    if (cur.savedAreas != s.savedBuildingAreas) cur.copy(savedAreas = s.savedBuildingAreas) else cur
                }
            }
        }
        viewModelScope.launch {
            OverlayStateBus.config.drop(1).collect { busConfig ->
                if (busConfig != settings.value.overlayConfig) {
                    settingsRepo.saveOverlayConfig(busConfig)
                }
            }
        }
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val cfg = settings.value.overlayConfig
                val snap = if (OverlayStateBus.isRunning.value && OverlayStateBus.telemetry.value.totalRamMb > 0L) {
                    OverlayStateBus.telemetry.value
                } else {
                    telemetryManager.captureSnapshot(
                        measuredFps = inAppMeasuredFps,
                        displayMaxHz = deviceMaxHz,
                        thermalGuardEnabled = cfg.ecoFriendlyMode
                    )
                }
                _telemetry.value = snap

                // In Eco-Friendly Mode, periodically trim thumbnail caches under low RAM
                val now = System.currentTimeMillis()
                if (cfg.ecoFriendlyMode && snap.isLowMemory && now - lastAutoTrimMs > 20_000L) {
                    lastAutoTrimMs = now
                    trimThumbnailCaches()
                }
                delay(if (cfg.ecoFriendlyMode) 2800L else 1600L)
            }
        }
    }

    private fun loadInitialLibraryPreviews() {
        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            val app = getApplication<Application>()
            val opts = BitmapFactory.Options().apply { inScaled = false }
            val initialMap = SkinPresets.libraryCatalog.associate { item ->
                val pixels = if (item.assetPath != null) {
                    runCatching {
                        app.assets.open(item.assetPath).use { stream ->
                            val bmp = BitmapFactory.decodeStream(stream, null, opts)
                            if (bmp != null) {
                                val px = SkinPixelUtils.bitmapToPixels(bmp)
                                bmp.recycle()
                                px
                            } else {
                                SkinPresets.generateLibrarySkinPixels(item.id)
                            }
                        }
                    }.getOrElse { SkinPresets.generateLibrarySkinPixels(item.id) }
                } else {
                    SkinPresets.generateLibrarySkinPixels(item.id)
                }
                item.id to pixels
            }
            _libraryPixelPreviewCache.value = initialMap
        }
    }

    fun generateMoreLibrarySkins(category: SkinCategory, count: Int = 12) {
        viewModelScope.launch(Dispatchers.Default) {
            val batch = UnlimitedSkinGenerator.generateUnlimitedBatch(
                category = category,
                startNumber = generatedCounter,
                count = count
            )
            generatedCounter += count
            val newItems = batch.map { it.first }
            val newPixels = batch.associate { it.first.id to it.second }
            _libraryPixelPreviewCache.update { it + newPixels }
            _librarySkins.update { it + newItems }
            emitMessage("Generated $count new ${category.displayName} skins!")
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            refreshOverlayPermission()
            val info = mcManager.getInstalledMinecraftInfo()
            _installedMinecraftInfo.value = info
            _isMinecraftInstalled.value = info.isAnyInstalled
            val skins = skinRepo.loadAllSkins()
            _savedSkins.value = skins
            val pixelMap = mutableMapOf<String, IntArray>()
            skins.forEach { skin ->
                pixelMap[skin.id] = skinRepo.loadSkinPixels(skin.fileName)
            }
            _skinPixelCache.value = pixelMap
            _exportedFiles.value = skinRepo.listExportedFiles()
            _storageStats.value = skinRepo.computeStorageStats()
        }
    }

    fun getSelectedVersion(versionId: String): MinecraftVersionInfo {
        return supportedVersions.firstOrNull { it.id == versionId } ?: supportedVersions.first()
    }

    fun selectMinecraftVersion(version: MinecraftVersionInfo) {
        viewModelScope.launch {
            settingsRepo.setSelectedVersionId(version.id)
            emitMessage("Selected profile: Minecraft ${version.versionName}")
        }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        viewModelScope.launch {
            settingsRepo.setPerformanceProfile(profile)
            emitMessage("Performance Profile: ${profile.label}")
        }
    }

    fun updateOverlayConfig(transform: (OverlayHudConfig) -> OverlayHudConfig) {
        val next = transform(settings.value.overlayConfig)
        OverlayStateBus.updateConfig(next)
        viewModelScope.launch {
            settingsRepo.saveOverlayConfig(next)
        }
    }

    fun applyControlPreset(preset: ControlLayoutPreset) {
        updateOverlayConfig {
            it.copy(
                controlPreset = preset,
                controlElements = OverlayHudConfig.defaultControlsForPreset(preset)
            )
        }
        emitMessage("Applied control layout: ${preset.label}")
    }

    fun moveControlElement(elementId: String, xFraction: Float, yFraction: Float) {
        updateOverlayConfig { cfg ->
            cfg.copy(
                controlElements = cfg.controlElements.map { el ->
                    if (el.id == elementId) {
                        el.copy(
                            xFraction = xFraction.coerceIn(0.06f, 0.94f),
                            yFraction = yFraction.coerceIn(0.10f, 0.90f)
                        )
                    } else el
                }
            )
        }
    }

    fun resizeControlElement(elementId: String, sizeDp: Float) {
        updateOverlayConfig { cfg ->
            cfg.copy(
                controlElements = cfg.controlElements.map { el ->
                    if (el.id == elementId) el.copy(sizeDp = sizeDp.coerceIn(30f, 96f)) else el
                }
            )
        }
    }

    fun updateControlOpacity(elementId: String, opacity: Float) {
        updateOverlayConfig { cfg ->
            cfg.copy(
                controlElements = cfg.controlElements.map { el ->
                    if (el.id == elementId) el.copy(opacity = opacity.coerceIn(0.25f, 1.0f)) else el
                }
            )
        }
    }

    fun toggleControlVisibility(elementId: String) {
        updateOverlayConfig { cfg ->
            cfg.copy(
                controlElements = cfg.controlElements.map { el ->
                    if (el.id == elementId) el.copy(visible = !el.visible) else el
                }
            )
        }
    }

    fun resetCurrentControlLayout() {
        val preset = settings.value.overlayConfig.controlPreset
        applyControlPreset(preset)
    }

    // ---- 3D Block Selection & Building Area Manager ----

    private fun mutateSelection(transform: (BlockSelectionState) -> BlockSelectionState) {
        _selectionState.update { cur ->
            val next = transform(cur)
            OverlayStateBus.updateSelection(next)
            next
        }
    }

    fun setPlayerPosition(x: Int, y: Int, z: Int) {
        mutateSelection {
            it.copy(playerPos = BlockPos(x, y.coerceIn(BlockPos.WORLD_MIN_Y, BlockPos.WORLD_MAX_Y), z))
        }
    }

    fun stepPlayerPosition(dx: Int, dy: Int, dz: Int) {
        val p = _selectionState.value.playerPos
        setPlayerPosition(p.x + dx, p.y + dy, p.z + dz)
    }

    fun selectPosition1(pos: BlockPos? = null) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to modify Position 1.")
            return
        }
        mutateSelection { it.selectPosition1(pos ?: it.playerPos) }
        emitMessage("Position 1 set to ${_selectionState.value.pos1?.formatted()}")
    }

    fun selectPosition2(pos: BlockPos? = null) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to modify Position 2.")
            return
        }
        mutateSelection { it.selectPosition2(pos ?: it.playerPos) }
        emitMessage("Position 2 set to ${_selectionState.value.pos2?.formatted()}")
    }

    fun select3DArea() {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to change the area.")
            return
        }
        mutateSelection { it.select3DArea() }
        val m = _selectionState.value.measurement
        emitMessage("Selected 3D area: ${m?.widthX}×${m?.lengthZ}×${m?.heightY} (${m?.totalSelectedBlocks} blocks)")
    }

    fun markSelectedArea() {
        mutateSelection { it.markArea() }
        emitMessage("3D area marked.")
    }

    fun toggleSelectionLock() {
        mutateSelection { it.toggleLock() }
        emitMessage(
            if (_selectionState.value.isLocked) "Selection locked (protected from accidental edits)."
            else "Selection unlocked."
        )
    }

    fun reselectArea() {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to reselect.")
            return
        }
        mutateSelection { it.reselect() }
        emitMessage("Reselecting: Position 1 set to ${_selectionState.value.pos1?.formatted()}. Pick Position 2.")
    }

    fun clearSelection() {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to clear.")
            return
        }
        mutateSelection { it.clearSelection() }
        emitMessage("Selection cleared.")
    }

    fun resetSelection() {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to reset.")
            return
        }
        mutateSelection { it.resetSelection() }
        emitMessage("Selection reset to active 16×16 chunk.")
    }

    fun undoSelection() {
        if (_selectionState.value.undoStack.isEmpty()) {
            emitMessage("Nothing to undo.")
            return
        }
        mutateSelection { it.undo() }
    }

    fun redoSelection() {
        if (_selectionState.value.redoStack.isEmpty()) {
            emitMessage("Nothing to redo.")
            return
        }
        mutateSelection { it.redo() }
    }

    fun setSelectionVisibility(visible: Boolean) {
        mutateSelection { it.copy(isVisible = visible) }
        emitMessage(if (visible) "Selection visible." else "Selection hidden.")
    }

    fun updateSelectionColor(colorHex: Int) {
        mutateSelection { it.copy(selectionColorHex = colorHex) }
    }

    fun updateSelectionTransparency(transparency: Float) {
        mutateSelection { it.copy(selectionTransparency = transparency.coerceIn(0.1f, 0.85f)) }
    }

    fun setAnchorMode(mode: AnchorMode) {
        mutateSelection { it.copy(anchorMode = mode) }
        emitMessage("Anchor Mode: ${mode.label}")
    }

    fun setPlacementOrientation(orientation: PlacementOrientation) {
        mutateSelection { it.copy(orientation = orientation) }
        emitMessage("Orientation: ${orientation.label}")
    }

    fun setSingleChunkMode(enabled: Boolean) {
        mutateSelection { it.copy(singleChunkMode = enabled) }
        val warning = _selectionState.value.singleChunkWarning
        if (warning != null) {
            emitMessage(warning)
        } else {
            emitMessage("Single Chunk Mode ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun setManualSelectionCoordinates(start: BlockPos, end: BlockPos) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to edit coordinates.")
            return
        }
        mutateSelection { it.setManualCoordinates(start, end) }
        val m = _selectionState.value.measurement
        val warning = _selectionState.value.singleChunkWarning
        if (warning != null) {
            emitMessage(warning)
        } else if (m != null) {
            emitMessage("Updated selection: ${m.widthX}×${m.lengthZ}×${m.heightY} (${m.totalSelectedBlocks} blks • ${m.chunksCovered} ch)")
        }
    }

    fun applyBuildingPreset(
        preset: BuildingPresetType,
        widthX: Int = preset.defaultWidthX,
        lengthZ: Int = preset.defaultLengthZ,
        heightY: Int = preset.defaultHeightY
    ) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to apply a template.")
            return
        }
        mutateSelection { it.applyPreset(preset, widthX, lengthZ, heightY) }
        val blocks = widthX.coerceAtLeast(1).toLong() * lengthZ.coerceAtLeast(1).toLong() * heightY.coerceAtLeast(1).toLong()
        val warning = _selectionState.value.singleChunkWarning
        if (warning != null) {
            emitMessage(warning)
        } else {
            val st = _selectionState.value
            emitMessage("Applied ${preset.label} at My Position (${st.pos1?.formatted()} • ${widthX}×${lengthZ}×${heightY} • $blocks blocks)")
        }
    }

    /**
     * Saves a building template (or customized W×L×H) into Saved Building Areas ONLY.
     * Never changes active selection (pos1/pos2/isAreaSelected/isMarked) or triggers Apply.
     */
    fun savePresetBuildingArea(
        name: String,
        presetType: BuildingPresetType,
        widthX: Int = presetType.defaultWidthX,
        lengthZ: Int = presetType.defaultLengthZ,
        heightY: Int = presetType.defaultHeightY
    ) {
        val prev = _selectionState.value
        val next = prev.savePresetWithoutApplying(
            name = name,
            preset = presetType,
            widthX = widthX,
            lengthZ = lengthZ,
            heightY = heightY
        )
        mutateSelection { it.copy(savedAreas = next.savedAreas) }
        val savedEntry = next.savedAreas.firstOrNull()
        persistAndStageAddonSync(next.savedAreas)
        val dimText = "${widthX.coerceAtLeast(1)}×${lengthZ.coerceAtLeast(1)}×${heightY.coerceAtLeast(1)}"
        emitMessage("Saved '${savedEntry?.name ?: name}' ($dimText). Package updated — tap 'Sync .mcaddon to Minecraft' to refresh in-game.")
    }

    /**
     * Saves the active Position 1 → Position 2 selection ONLY.
     * Does not modify selection state or trigger Apply.
     */
    fun saveCurrentSelectedArea(name: String, presetType: BuildingPresetType = BuildingPresetType.CUSTOM) {
        val st = _selectionState.value
        val p1 = st.pos1
        val p2 = st.pos2
        if (p1 == null || p2 == null) {
            emitMessage("Set Position 1 and Position 2 before saving.")
            return
        }
        val cleanName = name.trim().ifEmpty { "${presetType.label} #${st.savedAreas.size + 1}" }
        val newArea = SavedBuildingArea(
            id = "area_${System.currentTimeMillis()}",
            name = cleanName,
            presetType = presetType,
            pos1 = p1,
            pos2 = p2,
            anchorMode = st.anchorMode,
            orientation = st.orientation,
            singleChunkMode = st.singleChunkMode,
            colorHex = st.selectionColorHex,
            transparency = st.selectionTransparency
        )
        val updated = listOf(newArea) + st.savedAreas.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        mutateSelection { it.copy(savedAreas = updated) }
        persistAndStageAddonSync(updated)
        emitMessage("Saved '$cleanName'. Updated local .mcaddon — re-import into Minecraft to sync.")
    }

    /**
     * Apply at Saved Position: preserves exact saved coordinates, Y, dimensions, orientation & anchor.
     */
    fun loadSavedArea(area: SavedBuildingArea) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to apply a saved area.")
            return
        }
        mutateSelection { it.applySavedArea(area) }
        val m = area.measure()
        val warning = _selectionState.value.singleChunkWarning
        if (warning != null) {
            emitMessage(warning)
        } else {
            emitMessage("Applied '${area.name}' at Saved Position ${area.pos1.formatted()} (${m.widthX}×${m.lengthZ}×${m.heightY} • ${m.chunksCovered} ch)")
        }
    }

    /**
     * Apply at My Position: recalculates placement at current player feet/ground Y + anchor + orientation.
     */
    fun applySavedAreaAtMyPosition(area: SavedBuildingArea) {
        if (_selectionState.value.isLocked) {
            emitMessage("Selection is locked. Unlock it first to apply a saved area.")
            return
        }
        mutateSelection { it.applySavedAreaAtMyPosition(area) }
        val st = _selectionState.value
        val m = st.measurement
        val warning = st.singleChunkWarning
        if (warning != null) {
            emitMessage(warning)
        } else if (m != null) {
            emitMessage("Applied '${area.name}' at My Position ${st.pos1?.formatted()} (${m.widthX}×${m.lengthZ}×${m.heightY} • ${m.chunksCovered} ch)")
        }
    }

    fun deleteSavedArea(areaId: String) {
        val updated = _selectionState.value.savedAreas.filterNot { it.id == areaId }
        mutateSelection { it.copy(savedAreas = updated) }
        persistAndStageAddonSync(updated)
        emitMessage("Deleted saved area.")
    }

    private fun persistAndStageAddonSync(updated: List<SavedBuildingArea>) {
        _addonNeedsResync.value = true
        viewModelScope.launch {
            settingsRepo.saveBuildingAreas(updated)
            val cfg = settings.value.overlayConfig
            val sel = _selectionState.value
            val built = addonManager.buildMcAddonFile(
                overlayConfig = cfg,
                selectionColorHex = sel.selectionColorHex,
                selectionTransparency = sel.selectionTransparency,
                savedAreas = updated
            )
            built.onSuccess { file ->
                pendingAddonFile = file
                _addonValidation.value = addonManager.validateAddonArchive(file)
            }
        }
    }

    // ---- Minecraft Bedrock 1.26.66 Add-on (.mcaddon) ----

    fun installOrImportBedrockAddon() {
        if (_isAddonExporting.value) return
        viewModelScope.launch {
            _isAddonExporting.value = true
            val cfg = settings.value.overlayConfig
            val sel = _selectionState.value
            val result = addonManager.exportAndRequestImport(
                overlayConfig = cfg,
                selectionColorHex = sel.selectionColorHex,
                selectionTransparency = sel.selectionTransparency,
                savedAreas = sel.savedAreas,
                mcManager = mcManager
            )
            _isAddonExporting.value = false
            result.onSuccess { res ->
                pendingAddonFile = res.file
                _addonValidation.value = res.validation
                _addonNeedsResync.value = false
                settingsRepo.saveAddonStatus(
                    AddonStatusInfo(
                        installState = AddonInstallState.EXPORTED_AWAITING_CONFIRMATION,
                        lastExportedFilePath = res.file.absolutePath,
                        lastExportedAtMs = System.currentTimeMillis(),
                        targetMinecraftVersion = BedrockAddonManager.TARGET_ENGINE_VERSION
                    )
                )
                refreshAll()
                emitMessage(res.statusMessage)
            }.onFailure { err ->
                emitMessage("Add-on export failed: ${err.localizedMessage}")
            }
        }
    }

    fun prepareManualMcAddonExport(onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isAddonExporting.value = true
            val cfg = settings.value.overlayConfig
            val sel = _selectionState.value
            val res = addonManager.buildMcAddonFile(
                overlayConfig = cfg,
                selectionColorHex = sel.selectionColorHex,
                selectionTransparency = sel.selectionTransparency,
                savedAreas = sel.savedAreas
            )
            _isAddonExporting.value = false
            res.onSuccess { file ->
                pendingAddonFile = file
                _addonValidation.value = addonManager.validateAddonArchive(file)
                _addonNeedsResync.value = false
                onReady(file.name)
            }.onFailure { err ->
                emitMessage("Could not build .mcaddon: ${err.localizedMessage}")
            }
        }
    }

    fun savePendingAddonToUri(uri: Uri) {
        val file = pendingAddonFile ?: addonManager.getLastExportedFile()
        viewModelScope.launch {
            val res = addonManager.copyAddonToUri(file, uri)
            res.onSuccess {
                _addonNeedsResync.value = false
                settingsRepo.saveAddonStatus(
                    AddonStatusInfo(
                        installState = AddonInstallState.EXPORTED_AWAITING_CONFIRMATION,
                        lastExportedFilePath = file.absolutePath,
                        lastExportedAtMs = System.currentTimeMillis(),
                        targetMinecraftVersion = BedrockAddonManager.TARGET_ENGINE_VERSION
                    )
                )
                emitMessage("Saved ${file.name}. Tap it in your Files app and choose Minecraft.")
            }.onFailure { err ->
                emitMessage("Manual save failed: ${err.localizedMessage}")
            }
        }
    }

    fun checkBedrockAddonStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val file = addonManager.getLastExportedFile()
            if (file.exists()) {
                val report = addonManager.validateAddonArchive(file)
                _addonValidation.value = report
                val st = settings.value.addonStatus.installState
                emitMessage("${st.label} • ${report.summary}")
            } else {
                _addonValidation.value = null
                emitMessage("Not exported yet. Tap 'Install / Import Add-on' to generate the 1.26.66 .mcaddon.")
            }
        }
    }

    fun confirmAddonInstalledInMinecraft(confirmed: Boolean) {
        viewModelScope.launch {
            val cur = settings.value.addonStatus
            val nextState = if (confirmed) {
                AddonInstallState.CONFIRMED_BY_USER
            } else if (addonManager.getLastExportedFile().exists()) {
                AddonInstallState.EXPORTED_AWAITING_CONFIRMATION
            } else {
                AddonInstallState.NOT_EXPORTED
            }
            settingsRepo.saveAddonStatus(cur.copy(installState = nextState))
            emitMessage("Add-on status updated: ${nextState.label}")
        }
    }

    fun startFloatingOverlay(): Boolean {
        refreshOverlayPermission()
        val app = getApplication<Application>()
        if (!_hasOverlayPermission.value) {
            emitMessage("Grant 'Display over other apps' permission to enable the floating HUD.")
            return false
        }
        OverlayStateBus.updateConfig(settings.value.overlayConfig)
        OverlayStateBus.updateSelection(_selectionState.value)
        val started = OverlayHudService.start(app)
        if (started) {
            emitMessage("Floating HUD overlay active! Tap the 'BC' pill over Minecraft.")
        } else {
            emitMessage("Unable to start floating overlay on this device.")
        }
        return started
    }

    fun stopFloatingOverlay() {
        OverlayHudService.stop(getApplication())
        emitMessage("Floating HUD overlay stopped.")
    }

    fun optimizeMemoryNow() {
        viewModelScope.launch(Dispatchers.Default) {
            val evicted = trimThumbnailCaches()
            emitMessage("Eco cache trim cleared $evicted cached skin thumbnails.")
        }
    }

    fun getActiveSkin(activeId: String?): Pair<SavedSkin?, IntArray> {
        val skins = _savedSkins.value
        val active = skins.firstOrNull { it.id == activeId } ?: skins.firstOrNull()
        val px = active?.let { _skinPixelCache.value[it.id] } ?: defaultFallbackPixels
        return active to px
    }

    fun setActiveSkin(skinId: String) {
        viewModelScope.launch {
            settingsRepo.setActiveSkinId(skinId)
            emitMessage("Active character updated")
        }
    }

    fun launchMinecraft() {
        viewModelScope.launch {
            refreshOverlayPermission()
            val currentSettings = settings.value
            val cfg = currentSettings.overlayConfig
            if (cfg.autoStartOnLaunch && _hasOverlayPermission.value && !OverlayStateBus.isRunning.value) {
                OverlayStateBus.updateConfig(cfg)
                OverlayHudService.start(getApplication())
            }

            // Re-sync custom gamertag to Bedrock & Java local configs before launch
            val activeTag = currentSettings.gamerTag.trim().ifBlank {
                currentSettings.gamerEmail.trim().substringBefore("@").take(16)
            }
            if (activeTag.isNotBlank()) {
                syncManager.syncGamertagToGameConfigs(
                    gamertag = activeTag,
                    email = currentSettings.gamerEmail,
                    xboxLinkedGamertag = currentSettings.xboxLinkedGamertag
                )
            }

            // Quietly clear stale skin & marketplace caches if optional setting is enabled
            if (currentSettings.autoClearGameCache) {
                _cacheStatusText.value = "Clearing stale skin cache…"
                val clearRes = syncManager.clearStaleGameCaches(
                    preservedSkinCountProvider = { skinRepo.loadAllSkins().size }
                )
                _cacheStatusText.value = if (clearRes.deletedEntries > 0) {
                    "Cleared ${clearRes.deletedEntries} cache items (${clearRes.preservedSkinCount} skins intact)"
                } else {
                    null
                }
            }

            val info = mcManager.getInstalledMinecraftInfo()
            _installedMinecraftInfo.value = info
            _isMinecraftInstalled.value = info.isAnyInstalled
            val selectedVersion = getSelectedVersion(currentSettings.selectedVersionId)

            when (val res = mcManager.launchOfficialMinecraft(selectedVersion.track)) {
                is LaunchResult.Launched -> {
                    val installedVer = if (res.packageLaunched == MinecraftIntegrationManager.MINECRAFT_BETA_PACKAGE) {
                        info.betaVersionName ?: "Preview"
                    } else {
                        info.officialVersionName ?: "Official"
                    }
                    val overlayTag = if (OverlayStateBus.isRunning.value) " + HUD Overlay" else ""
                    val activeSkinName = getActiveSkin(currentSettings.activeSkinId).first?.name
                    val skinSuffix = if (!activeSkinName.isNullOrBlank()) " • Skin: $activeSkinName" else ""
                    val msg = if (currentSettings.isProfileConnected) {
                        "Launching Minecraft ($installedVer$overlayTag) as ${activeTag.ifBlank { currentSettings.gamerEmail }}$skinSuffix"
                    } else {
                        "Launching Minecraft ($installedVer$overlayTag)$skinSuffix"
                    }
                    emitMessage(msg)
                }
                LaunchResult.OpenedPlayStore -> {
                    emitMessage("Official Minecraft not installed. Opening Google Play Store...")
                }
                is LaunchResult.Error -> emitMessage(res.message)
            }

            if (_cacheStatusText.value != null) {
                delay(3000L)
                _cacheStatusText.value = null
            }
        }
    }

    fun openMinecraftPlayStore() {
        when (val res = mcManager.openMinecraftPlayStore()) {
            LaunchResult.OpenedPlayStore -> Unit
            is LaunchResult.Error -> emitMessage(res.message)
            else -> Unit
        }
    }

    fun openMinecraftMarketplace() {
        when (val res = mcManager.openMinecraftMarketplace()) {
            is LaunchResult.Launched -> emitMessage("Opening Minecraft Marketplace...")
            LaunchResult.OpenedPlayStore -> emitMessage("Opening Minecraft Marketplace web catalog...")
            is LaunchResult.Error -> emitMessage(res.message)
        }
    }

    fun openExternalSkinRepo(url: String, label: String) {
        when (val res = mcManager.openExternalUrl(url)) {
            is LaunchResult.Error -> emitMessage(res.message)
            else -> emitMessage("Opening $label in browser...")
        }
    }

    fun isValidEmail(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotEmpty() && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(clean)
    }

    fun saveGamerProfile(
        email: String,
        gamertag: String,
        xboxLinkedGamertag: String = "",
        linkWithXbox: Boolean = false,
        launchAfterSave: Boolean = false
    ) {
        if (!isValidEmail(email)) {
            emitMessage("Please enter a valid Google / Microsoft email address.")
            return
        }
        viewModelScope.launch {
            settingsRepo.saveGamerProfile(
                email = email,
                gamertag = gamertag,
                xboxLinkedGamertag = xboxLinkedGamertag,
                linkWithXbox = linkWithXbox
            )
            val displayTag = gamertag.trim().take(16).ifEmpty { email.trim().substringBefore("@").take(16) }
            val syncRes = syncManager.syncGamertagToGameConfigs(
                gamertag = displayTag,
                email = email.trim(),
                xboxLinkedGamertag = xboxLinkedGamertag.trim().ifEmpty { if (linkWithXbox) displayTag else "" }
            )
            val linkedSuffix = if (linkWithXbox) " • Xbox linked" else ""
            emitMessage("${syncRes.summary}$linkedSuffix")
            if (launchAfterSave) {
                launchMinecraft()
            }
        }
    }

    fun signOutGamerProfile() {
        viewModelScope.launch {
            settingsRepo.signOutGamerProfile()
            emitMessage("Signed out of gamer profile")
        }
    }

    fun openXboxAccountManager() {
        // Direct external-link action opens exact Xbox Change Gamertag page without extra path/tracking params
        when (val res = mcManager.openXboxChangeGamertagPortal()) {
            is LaunchResult.Launched -> emitMessage("Opening Xbox Change Gamertag page...")
            LaunchResult.OpenedPlayStore -> emitMessage("Opening ${MinecraftSyncManager.XBOX_CHANGE_GAMERTAG_URL}...")
            is LaunchResult.Error -> emitMessage(res.message)
        }
    }

    fun openXboxChangeGamertagPortal(customTag: String) {
        when (val res = mcManager.openXboxChangeGamertagPortal()) {
            is LaunchResult.Launched -> emitMessage("Opening Xbox to update gamertag '$customTag'...")
            LaunchResult.OpenedPlayStore -> emitMessage("Copied '$customTag' — opening ${MinecraftSyncManager.XBOX_CHANGE_GAMERTAG_URL}")
            is LaunchResult.Error -> emitMessage(res.message)
        }
    }

    fun startNewDynamicCharacter() {
        val cfg = CharacterBuildConfig()
        _editorState.value = EditorUiState(
            editingSkinId = null,
            skinName = "Custom Character ${(_savedSkins.value.size + 1)}",
            isDynamicBuilderMode = true,
            buildConfig = cfg,
            modelType = cfg.bodyStructure.modelType,
            pixels = CharacterCustomizationEngine.buildPixels(cfg)
        )
    }

    fun setEditorDynamicMode(isDynamic: Boolean) {
        _editorState.update { it.copy(isDynamicBuilderMode = isDynamic) }
    }

    fun updateCharacterBuild(transform: (CharacterBuildConfig) -> CharacterBuildConfig) {
        _editorState.update { state ->
            val nextCfg = transform(state.buildConfig)
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            state.copy(
                buildConfig = nextCfg,
                modelType = nextCfg.bodyStructure.modelType,
                pixels = CharacterCustomizationEngine.buildPixels(nextCfg),
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
    }

    fun randomizeCharacterBuild() {
        _editorState.update { state ->
            val nextCfg = CharacterCustomizationEngine.randomize()
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            state.copy(
                buildConfig = nextCfg,
                modelType = nextCfg.bodyStructure.modelType,
                pixels = CharacterCustomizationEngine.buildPixels(nextCfg),
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
        emitMessage("Randomized character model, hair & outfit!")
    }

    fun openRandomSkinInEditor() {
        val nextCfg = CharacterCustomizationEngine.randomize()
        _editorState.value = EditorUiState(
            editingSkinId = null,
            skinName = "Remix ${(100..999).random()}",
            isDynamicBuilderMode = true,
            buildConfig = nextCfg,
            modelType = nextCfg.bodyStructure.modelType,
            pixels = CharacterCustomizationEngine.buildPixels(nextCfg),
            hasUnsavedChanges = true
        )
    }

    fun startFromEmptyCanvas(modelType: SkinModelType = SkinModelType.CLASSIC) {
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            state.copy(
                isDynamicBuilderMode = false,
                pixels = SkinPixelUtils.createBlankPixels(),
                modelType = modelType,
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
    }

    fun openSkinInEditor(skin: SavedSkin) {
        val pixels = _skinPixelCache.value[skin.id]?.copyOf()
            ?: CharacterCustomizationEngine.buildPixels(CharacterBuildConfig())
        _editorState.value = EditorUiState(
            editingSkinId = skin.id,
            skinName = skin.name,
            isDynamicBuilderMode = false,
            modelType = skin.modelType,
            pixels = pixels
        )
    }

    fun openLibrarySkinInEditor(item: LibrarySkinItem) {
        val pixels = (_libraryPixelPreviewCache.value[item.id]
            ?: SkinPresets.generateLibrarySkinPixels(item.id)).copyOf()
        _editorState.value = EditorUiState(
            editingSkinId = null,
            skinName = "${item.name} Remix",
            isDynamicBuilderMode = false,
            modelType = item.modelType,
            pixels = pixels,
            hasUnsavedChanges = true
        )
    }

    fun updateEditorName(name: String) {
        _editorState.update { it.copy(skinName = name, hasUnsavedChanges = true) }
    }

    fun updateEditorModel(modelType: SkinModelType) {
        _editorState.update { it.copy(modelType = modelType, hasUnsavedChanges = true) }
    }

    fun selectEditorPart(part: BodyPart) {
        _editorState.update { it.copy(selectedPart = part) }
    }

    fun selectEditorFace(face: CubeFace) {
        _editorState.update { it.copy(selectedFace = face) }
    }

    fun selectEditorLayer(layer: SkinLayer) {
        _editorState.update { it.copy(selectedLayer = layer) }
    }

    fun selectEditorTool(tool: EditorTool) {
        _editorState.update { it.copy(selectedTool = tool) }
    }

    fun selectEditorColor(color: Int) {
        _editorState.update { it.copy(selectedColor = color) }
    }

    fun toggleMirrorMode() {
        _editorState.update { it.copy(mirrorMode = !it.mirrorMode) }
    }

    fun toggleOverlayVisibility() {
        _editorState.update { it.copy(showOverlayIn3D = !it.showOverlayIn3D) }
    }

    fun pushUndoSnapshotIfNeeded() {
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            state.copy(undoStack = stack, redoStack = emptyList())
        }
    }

    fun applyPixelTap(localX: Int, localY: Int, pushHistory: Boolean = false) {
        _editorState.update { state ->
            val rect = SkinUvMap.getFaceRect(
                state.selectedPart,
                state.selectedFace,
                state.selectedLayer,
                state.modelType
            )
            if (localX !in 0 until rect.width || localY !in 0 until rect.height) return@update state

            if (state.selectedTool == EditorTool.EYEDROPPER) {
                val picked = state.pixels[(rect.y + localY) * 64 + (rect.x + localX)]
                return@update if (Color.alpha(picked) > 0) {
                    state.copy(selectedColor = picked, selectedTool = EditorTool.PAINT)
                } else state
            }

            val historyStack = if (pushHistory) {
                (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            } else state.undoStack

            val nextPixels = when (state.selectedTool) {
                EditorTool.PAINT -> {
                    val copy = state.pixels.copyOf()
                    copy[(rect.y + localY) * 64 + (rect.x + localX)] = state.selectedColor
                    if (state.mirrorMode) {
                        val mx = rect.width - 1 - localX
                        copy[(rect.y + localY) * 64 + (rect.x + mx)] = state.selectedColor
                    }
                    copy
                }
                EditorTool.ERASE -> {
                    val copy = state.pixels.copyOf()
                    copy[(rect.y + localY) * 64 + (rect.x + localX)] = Color.TRANSPARENT
                    if (state.mirrorMode) {
                        val mx = rect.width - 1 - localX
                        copy[(rect.y + localY) * 64 + (rect.x + mx)] = Color.TRANSPARENT
                    }
                    copy
                }
                EditorTool.FILL -> {
                    SkinPixelUtils.floodFillInRect(
                        state.pixels,
                        rect,
                        localX,
                        localY,
                        state.selectedColor
                    )
                }
                EditorTool.EYEDROPPER -> state.pixels
            }

            state.copy(
                pixels = nextPixels,
                undoStack = historyStack,
                redoStack = if (pushHistory) emptyList() else state.redoStack,
                hasUnsavedChanges = true
            )
        }
    }

    fun applyWardrobeItem(item: WardrobeItem) {
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            val updated = item.applyToSkin(state.pixels, state.modelType)
            state.copy(
                pixels = updated,
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
        emitMessage("Applied ${item.name}")
    }

    fun undo() {
        _editorState.update { state ->
            if (state.undoStack.isEmpty()) return@update state
            val prev = state.undoStack.last()
            state.copy(
                pixels = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = (state.redoStack + listOf(state.pixels.copyOf())).takeLast(40),
                hasUnsavedChanges = true
            )
        }
    }

    fun redo() {
        _editorState.update { state ->
            if (state.redoStack.isEmpty()) return@update state
            val next = state.redoStack.last()
            state.copy(
                pixels = next,
                undoStack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40),
                redoStack = state.redoStack.dropLast(1),
                hasUnsavedChanges = true
            )
        }
    }

    fun saveEditorSkin(andImportToMinecraft: Boolean = false) {
        val current = _editorState.value
        viewModelScope.launch {
            val saved = skinRepo.saveSkin(
                existingId = current.editingSkinId,
                name = current.skinName,
                pixels = current.pixels,
                modelType = current.modelType,
                source = SkinSource.CUSTOM,
                category = SkinCategory.CUSTOM
            )
            settingsRepo.setActiveSkinId(saved.id)
            _editorState.update { it.copy(editingSkinId = saved.id, hasUnsavedChanges = false) }
            refreshAll()
            emitMessage("Saved '${saved.name}' to My Skins")
            if (andImportToMinecraft) {
                importSkinToMinecraft(saved, current.pixels)
            }
        }
    }

    fun downloadLibrarySkin(item: LibrarySkinItem, favorite: Boolean = false) {
        viewModelScope.launch {
            val pixels = _libraryPixelPreviewCache.value[item.id]
                ?: SkinPresets.generateLibrarySkinPixels(item.id)
            val saved = skinRepo.saveSkin(
                existingId = null,
                name = item.name,
                pixels = pixels,
                modelType = item.modelType,
                source = SkinSource.DOWNLOADED,
                category = item.category,
                isFavorite = favorite
            )
            settingsRepo.setActiveSkinId(saved.id)
            refreshAll()
            emitMessage(
                if (favorite) "Saved '${saved.name}' to Favorites"
                else "Downloaded '${saved.name}' to My Skins"
            )
        }
    }

    fun importPngFromPhone(uri: Uri) {
        viewModelScope.launch {
            skinRepo.importPngFromUri(uri)
                .onSuccess { saved ->
                    settingsRepo.setActiveSkinId(saved.id)
                    refreshAll()
                    emitMessage("Imported '${saved.name}'!")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to import PNG skin.")
                }
        }
    }

    fun importSkinFromWebUrl(
        url: String,
        customName: String,
        modelType: SkinModelType,
        onImportedOpenEditor: ((SavedSkin) -> Unit)? = null
    ) {
        if (_isWebImporting.value) return
        viewModelScope.launch {
            _isWebImporting.value = true
            skinRepo.importSkinFromUrl(url, customName, modelType)
                .onSuccess { saved ->
                    settingsRepo.setActiveSkinId(saved.id)
                    val px = skinRepo.loadSkinPixels(saved.fileName)
                    _skinPixelCache.update { it + (saved.id to px) }
                    refreshAll()
                    emitMessage("Imported web skin '${saved.name}'!")
                    onImportedOpenEditor?.invoke(saved)
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Unable to download skin from URL.")
                }
            _isWebImporting.value = false
        }
    }

    fun importSkinByUsername(
        username: String,
        modelType: SkinModelType,
        onImportedOpenEditor: ((SavedSkin) -> Unit)? = null
    ) {
        val clean = username.trim()
        if (!Regex("^[A-Za-z0-9_]{2,16}$").matches(clean)) {
            emitMessage("Enter a valid Minecraft username (2–16 letters, numbers, or _).")
            return
        }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://minotar.net/skin/$encoded"
        importSkinFromWebUrl(url, clean, modelType, onImportedOpenEditor)
    }

    fun renameSavedSkin(skinId: String, newName: String) {
        viewModelScope.launch {
            skinRepo.renameSkin(skinId, newName)
            refreshAll()
            emitMessage("Skin renamed")
        }
    }

    fun toggleFavorite(skinId: String) {
        viewModelScope.launch {
            skinRepo.toggleFavorite(skinId)
            refreshAll()
        }
    }

    fun duplicateSavedSkin(skinId: String) {
        viewModelScope.launch {
            skinRepo.duplicateSkin(skinId)
            refreshAll()
            emitMessage("Created a custom copy")
        }
    }

    fun deleteSavedSkin(skinId: String) {
        viewModelScope.launch {
            skinRepo.deleteSkin(skinId)
            refreshAll()
            emitMessage("Skin deleted")
        }
    }

    fun importSkinToMinecraft(skin: SavedSkin, pixelsOverride: IntArray? = null) {
        viewModelScope.launch {
            val px = pixelsOverride ?: _skinPixelCache.value[skin.id] ?: skinRepo.loadSkinPixels(skin.fileName)
            pendingSafPixels = px
            val currentSettings = settings.value
            val selectedTrack = getSelectedVersion(currentSettings.selectedVersionId).track

            // 1. Optional quiet background skin & marketplace cache clearing
            val cacheRes = if (currentSettings.autoClearGameCache) {
                _cacheStatusText.value = "Clearing stale skin cache…"
                syncManager.clearStaleGameCaches(
                    preservedSkinCountProvider = { skinRepo.loadAllSkins().size }
                )
            } else null

            // 2. Export clean, unmodified PNG to Pictures/BlockCraftSkins (or Download/BlockCraftSkins) + MediaScanner sync
            val pngRes = syncManager.exportSkinPngToGallery(skin, px)
            if (pngRes.needsLegacyStoragePermission) {
                pendingLegacyPngExport = skin to px
                _requestLegacyStoragePermission.emit(Unit)
            }

            // 3. Generate/update single maintained "BlockCraft Skins" Bedrock pack (stable UUIDs, no duplicates, validated)
            val detectedVersion = mcManager.getDetectedVersionForTrack(selectedTrack)
            syncManager.buildOrUpdateBedrockSkinPack(
                skin = skin,
                pixels = px,
                exportsDir = skinRepo.exportsDir,
                detectedMinecraftVersion = detectedVersion
            ).onSuccess { packRes ->
                pendingSafFile = packRes.mcPackFile
                val info = mcManager.getInstalledMinecraftInfo()
                _installedMinecraftInfo.value = info
                _isMinecraftInstalled.value = info.isAnyInstalled

                val baseResult = if (packRes.directPackDir != null) {
                    McPackExportResult(
                        file = packRes.mcPackFile,
                        contentUri = mcManager.getShareUri(packRes.mcPackFile),
                        launchedMinecraft = false,
                        statusMessage = packRes.statusNote
                    )
                } else {
                    mcManager.openFileWithMinecraft(packRes.mcPackFile, selectedTrack)
                }

                val combinedMessage = buildString {
                    if (pngRes.success) {
                        appendLine("Gallery PNG: ${pngRes.displayLocation}${if (pngRes.scanConfirmed) " (synced)" else ""}")
                    } else {
                        appendLine("Gallery PNG: ${pngRes.message}")
                    }
                    appendLine(packRes.statusNote)
                    if (packRes.directPackDir == null && baseResult.statusMessage.isNotBlank()) {
                        append(baseResult.statusMessage)
                    }
                }.trim()

                _importDialogResult.value = baseResult.copy(
                    statusMessage = combinedMessage,
                    pngLocation = if (pngRes.success) pngRes.displayLocation else null,
                    pngScanConfirmed = pngRes.scanConfirmed,
                    validationSummary = packRes.validation.summary,
                    directPackWritten = packRes.directPackDir != null,
                    cacheNote = cacheRes?.message,
                    cacheDirectAccessBlocked = cacheRes?.directAccessBlocked == true,
                    updatedInPlace = packRes.updatedInPlace
                )

                emitMessage(
                    if (pngRes.success) pngRes.message
                    else "Pack updated (${packRes.mcPackFile.name}), PNG note: ${pngRes.message}"
                )
                refreshAll()
            }.onFailure { err ->
                emitMessage(
                    if (pngRes.success) "${pngRes.message}. Pack error: ${err.localizedMessage}"
                    else "Export failed: ${err.localizedMessage}"
                )
            }
            _cacheStatusText.value = null
        }
    }

    fun onLegacyStoragePermissionResult(granted: Boolean) {
        val pending = pendingLegacyPngExport ?: return
        pendingLegacyPngExport = null
        if (!granted) {
            emitMessage("Storage permission denied. Use 'Save .png' in the export dialog to pick a folder.")
            return
        }
        viewModelScope.launch {
            val (skin, px) = pending
            val pngRes = syncManager.exportSkinPngToGallery(skin, px)
            if (pngRes.success) {
                _importDialogResult.update { cur ->
                    cur?.copy(
                        pngLocation = pngRes.displayLocation,
                        pngScanConfirmed = pngRes.scanConfirmed
                    )
                }
            }
            emitMessage(pngRes.message)
        }
    }

    fun clearGameSkinCacheNow() {
        viewModelScope.launch {
            _cacheStatusText.value = "Clearing stale skin & marketplace cache…"
            trimThumbnailCaches()
            val res = syncManager.clearStaleGameCaches(
                preservedSkinCountProvider = { skinRepo.loadAllSkins().size }
            )
            refreshAll()
            _cacheStatusText.value = res.message
            emitMessage(res.message)
            delay(3500L)
            _cacheStatusText.value = null
        }
    }

    fun openGuidedMinecraftCacheSettings() {
        val track = getSelectedVersion(settings.value.selectedVersionId).track
        when (val res = mcManager.openMinecraftAppStorageSettings(track)) {
            is LaunchResult.Launched -> emitMessage("Tap Storage & cache → Clear cache (do NOT tap Clear storage).")
            is LaunchResult.Error -> emitMessage(res.message)
            LaunchResult.OpenedPlayStore -> Unit
        }
    }

    fun setAutoClearGameCache(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoClearGameCache(enabled)
            emitMessage(
                if (enabled) "Auto-clear stale skin cache enabled"
                else "Auto-clear stale skin cache disabled"
            )
        }
    }

    fun importLibrarySkinDirectly(item: LibrarySkinItem) {
        viewModelScope.launch {
            val px = _libraryPixelPreviewCache.value[item.id] ?: SkinPresets.generateLibrarySkinPixels(item.id)
            val saved = skinRepo.saveSkin(
                existingId = null,
                name = item.name,
                pixels = px,
                modelType = item.modelType,
                source = SkinSource.DOWNLOADED,
                category = item.category
            )
            refreshAll()
            importSkinToMinecraft(saved, px)
        }
    }

    fun openExportedPackWithMinecraft(file: ExportedPackFile) {
        val info = mcManager.getInstalledMinecraftInfo()
        _installedMinecraftInfo.value = info
        _isMinecraftInstalled.value = info.isAnyInstalled
        val f = File(file.path)
        pendingSafFile = f
        val selectedTrack = getSelectedVersion(settings.value.selectedVersionId).track
        _importDialogResult.value = mcManager.openFileWithMinecraft(f, selectedTrack)
    }

    fun savePendingPngToUri(uri: Uri) {
        val px = pendingSafPixels ?: return
        viewModelScope.launch {
            mcManager.writePngToSafUri(uri, px)
                .onSuccess { emitMessage("PNG skin saved to your chosen folder!") }
                .onFailure { emitMessage("Failed to save PNG: ${it.localizedMessage}") }
        }
    }

    fun savePendingMcPackToUri(uri: Uri) {
        val file = pendingSafFile ?: return
        viewModelScope.launch {
            mcManager.copyFileToSafUri(file, uri)
                .onSuccess { emitMessage("Skin pack (.mcpack) saved!") }
                .onFailure { emitMessage("Failed to save .mcpack: ${it.localizedMessage}") }
        }
    }

    fun dismissImportDialog() {
        _importDialogResult.value = null
    }

    fun deleteExportedFile(path: String) {
        viewModelScope.launch {
            skinRepo.deleteExportedFile(path)
            refreshAll()
            emitMessage("Export removed")
        }
    }

    fun clearExportCache() {
        viewModelScope.launch {
            skinRepo.clearExportsCache()
            refreshAll()
            emitMessage("Export cache cleared")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepo.setLanguage(language)
            _recreateRequested.emit(Unit)
        }
    }

    fun setShowEditorGrid(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowEditorGrid(show) }
    }

    private fun emitMessage(msg: String) {
        viewModelScope.launch { _snackbarMessages.emit(msg) }
    }
}
