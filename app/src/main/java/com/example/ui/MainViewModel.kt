package com.example.ui

import android.app.Application
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InstalledMinecraftInfo
import com.example.data.LaunchResult
import com.example.data.McPackExportResult
import com.example.data.MinecraftIntegrationManager
import com.example.data.SettingsRepository
import com.example.data.SkinRepository
import com.example.data.StorageStats
import com.example.data.UserSettings
import com.example.domain.model.AppLanguage
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.EditorTool
import com.example.domain.model.ExportedPackFile
import com.example.domain.model.LibrarySkinItem
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinCategory
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.model.SkinSource
import com.example.domain.model.ThemeMode
import com.example.domain.skin.DefaultCharacterModel
import com.example.domain.skin.DefaultCharacterModels
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.SkinUvMap
import com.example.domain.skin.UnlimitedSkinGenerator
import com.example.domain.skin.WardrobeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class EditorUiState(
    val editingSkinId: String? = null,
    val skinName: String = "Ari Custom Skin",
    val selectedCharacterModelId: String? = "char_ari",
    val modelType: SkinModelType = SkinModelType.CLASSIC,
    val pixels: IntArray = DefaultCharacterModels.all.first().buildPixels(),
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

    var pendingSafPixels: IntArray? = null
    var pendingSafFile: File? = null

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _recreateRequested = MutableSharedFlow<Unit>()
    val recreateRequested = _recreateRequested.asSharedFlow()

    val supportedVersions: List<MinecraftVersionInfo> = SkinPresets.supportedMinecraftVersions
    val defaultCharacterModels: List<DefaultCharacterModel> = DefaultCharacterModels.all
    val characterModelPreviews: Map<String, IntArray> = defaultCharacterModels.associate {
        it.id to it.buildPixels()
    }

    private val _librarySkins = MutableStateFlow<List<LibrarySkinItem>>(SkinPresets.libraryCatalog)
    val librarySkins: StateFlow<List<LibrarySkinItem>> = _librarySkins.asStateFlow()

    private val _libraryPixelPreviewCache = MutableStateFlow<Map<String, IntArray>>(emptyMap())
    val libraryPixelPreviewCache: StateFlow<Map<String, IntArray>> = _libraryPixelPreviewCache.asStateFlow()

    private var generatedCounter = 1

    init {
        loadInitialLibraryPreviews()
        refreshAll()
    }

    private fun loadInitialLibraryPreviews() {
        viewModelScope.launch(Dispatchers.IO) {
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
            emitMessage("Studio Mode: ${profile.label}")
        }
    }

    private val defaultFallbackPixels: IntArray = DefaultCharacterModels.all.first().buildPixels()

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
        val info = mcManager.getInstalledMinecraftInfo()
        _installedMinecraftInfo.value = info
        _isMinecraftInstalled.value = info.isAnyInstalled
        val selectedVersion = getSelectedVersion(settings.value.selectedVersionId)

        when (val res = mcManager.launchOfficialMinecraft(selectedVersion.track)) {
            is LaunchResult.Launched -> {
                val installedVer = if (res.packageLaunched == MinecraftIntegrationManager.MINECRAFT_BETA_PACKAGE) {
                    info.betaVersionName ?: "Preview"
                } else {
                    info.officialVersionName ?: "Official"
                }
                val currentSettings = settings.value
                val msg = if (currentSettings.isProfileConnected) {
                    "Launching Minecraft ($installedVer) as ${currentSettings.gamerTag.ifBlank { currentSettings.gamerEmail }}..."
                } else {
                    "Launching Minecraft ($installedVer)..."
                }
                emitMessage(msg)
            }
            LaunchResult.OpenedPlayStore -> {
                emitMessage("Official Minecraft not installed. Opening Google Play Store...")
            }
            is LaunchResult.Error -> emitMessage(res.message)
        }
    }

    fun openMinecraftPlayStore() {
        when (val res = mcManager.openMinecraftPlayStore()) {
            LaunchResult.OpenedPlayStore -> Unit
            is LaunchResult.Error -> emitMessage(res.message)
            else -> Unit
        }
    }

    fun isValidEmail(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotEmpty() && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(clean)
    }

    fun saveGamerProfile(email: String, gamertag: String, launchAfterSave: Boolean = false) {
        if (!isValidEmail(email)) {
            emitMessage("Please enter a valid Microsoft/Minecraft email address.")
            return
        }
        viewModelScope.launch {
            settingsRepo.saveGamerProfile(email, gamertag)
            emitMessage("Profile linked: ${email.trim()}")
            if (launchAfterSave) {
                launchMinecraft()
            }
        }
    }

    fun signOutGamerProfile() {
        viewModelScope.launch {
            settingsRepo.signOutGamerProfile()
            emitMessage("Signed out of local gamer profile")
        }
    }

    fun openXboxAccountManager() {
        when (val res = mcManager.openXboxAccountManager()) {
            is LaunchResult.Launched -> emitMessage("Opening Xbox App...")
            LaunchResult.OpenedPlayStore -> emitMessage("Opening Xbox / Microsoft Account in browser...")
            is LaunchResult.Error -> emitMessage(res.message)
        }
    }

    fun startNewBlankSkin(modelType: SkinModelType = SkinModelType.CLASSIC) {
        _editorState.value = EditorUiState(
            editingSkinId = null,
            skinName = "Custom Skin ${(_savedSkins.value.size + 1)}",
            modelType = modelType,
            pixels = SkinPresets.generateDefaultAdventurerPixels(modelType)
        )
    }

    fun randomizeSkinInEditor() {
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            val randomModel = if ((0..1).random() == 0) SkinModelType.CLASSIC else SkinModelType.SLIM
            state.copy(
                modelType = randomModel,
                pixels = SkinPresets.generateRandomStylishSkin(randomModel),
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
        emitMessage("Generated a random stylish skin!")
    }

    fun openRandomSkinInEditor() {
        val randomModel = if ((0..1).random() == 0) SkinModelType.CLASSIC else SkinModelType.SLIM
        _editorState.value = EditorUiState(
            editingSkinId = null,
            skinName = "Mystery Remix ${(100..999).random()}",
            modelType = randomModel,
            pixels = SkinPresets.generateRandomStylishSkin(randomModel),
            hasUnsavedChanges = true
        )
    }

    fun startFromEmptyCanvas(modelType: SkinModelType = SkinModelType.CLASSIC) {
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            state.copy(
                pixels = SkinPixelUtils.createBlankPixels(),
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
    }

    fun openSkinInEditor(skin: SavedSkin) {
        val pixels = _skinPixelCache.value[skin.id]?.copyOf()
            ?: SkinPresets.generateDefaultAdventurerPixels(skin.modelType)
        _editorState.value = EditorUiState(
            editingSkinId = skin.id,
            skinName = skin.name,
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

    fun applyCharacterModel(character: DefaultCharacterModel) {
        val pixels = (characterModelPreviews[character.id] ?: character.buildPixels()).copyOf()
        _editorState.update { state ->
            val stack = (state.undoStack + listOf(state.pixels.copyOf())).takeLast(40)
            val updatedName = if (state.editingSkinId == null && !state.hasUnsavedChanges) {
                "${character.name} Custom"
            } else {
                state.skinName
            }
            state.copy(
                skinName = updatedName,
                selectedCharacterModelId = character.id,
                modelType = character.modelType,
                pixels = pixels,
                undoStack = stack,
                redoStack = emptyList(),
                hasUnsavedChanges = true
            )
        }
        emitMessage("Loaded ${character.name} model (${character.roleTag})")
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
            val selectedTrack = getSelectedVersion(settings.value.selectedVersionId).track
            mcManager.createMcPack(skin, px, skinRepo.exportsDir)
                .onSuccess { file ->
                    pendingSafFile = file
                    val info = mcManager.getInstalledMinecraftInfo()
                    _installedMinecraftInfo.value = info
                    _isMinecraftInstalled.value = info.isAnyInstalled
                    val result = mcManager.openFileWithMinecraft(file, selectedTrack)
                    _importDialogResult.value = result
                    refreshAll()
                }
                .onFailure { err ->
                    emitMessage("Export failed: ${err.localizedMessage}")
                }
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
