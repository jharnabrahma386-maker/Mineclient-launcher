package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AddonInstallState
import com.example.domain.model.AddonStatusInfo
import com.example.domain.model.AnchorMode
import com.example.domain.model.AppLanguage
import com.example.domain.model.BlockPos
import com.example.domain.model.BuildingPresetType
import com.example.domain.model.ControlElementLayout
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.CrosshairStyle
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.PlacementOrientation
import com.example.domain.model.SavedBuildingArea
import com.example.domain.model.ThemeMode
import com.example.domain.skin.SkinPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore by preferencesDataStore(name = "blockcraft_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val showEditorGrid: Boolean = true,
    val activeSkinId: String? = null,
    val selectedVersionId: String = SkinPresets.supportedMinecraftVersions.first().id,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val gamerEmail: String = "",
    val gamerTag: String = "",
    val xboxLinkedGamertag: String = "",
    val isXboxGamertagLinked: Boolean = false,
    val isProfileConnected: Boolean = false,
    val overlayConfig: OverlayHudConfig = OverlayHudConfig(),
    val savedBuildingAreas: List<SavedBuildingArea> = emptyList(),
    val addonStatus: AddonStatusInfo = AddonStatusInfo(),
    val autoClearGameCache: Boolean = true
)

class SettingsRepository(private val context: Context) {

    companion object {
        private const val SYNC_PREFS = "blockcraft_locale_sync"
        private const val KEY_SYNC_LANG = "language_tag"

        fun getSavedLanguageTagSync(context: Context): String {
            return context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_SYNC_LANG, AppLanguage.ENGLISH.tag)
                ?: AppLanguage.ENGLISH.tag
        }
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val ACTIVE_SKIN_ID = stringPreferencesKey("active_skin_id")
        val SELECTED_VERSION_ID = stringPreferencesKey("selected_version_id")
        val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
        val GAMER_EMAIL = stringPreferencesKey("gamer_email")
        val GAMER_TAG = stringPreferencesKey("gamer_tag")
        val XBOX_LINKED_GAMERTAG = stringPreferencesKey("xbox_linked_gamertag")
        val IS_XBOX_GAMERTAG_LINKED = booleanPreferencesKey("is_xbox_gamertag_linked")
        val IS_PROFILE_CONNECTED = booleanPreferencesKey("is_profile_connected")
        val OVERLAY_CONFIG_JSON = stringPreferencesKey("overlay_config_json")
        val SAVED_AREAS_JSON = stringPreferencesKey("saved_building_areas_json")
        val ADDON_STATUS_JSON = stringPreferencesKey("addon_status_json")
        val AUTO_CLEAR_GAME_CACHE = booleanPreferencesKey("auto_clear_game_cache")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.DARK
        val lang = prefs[Keys.LANGUAGE]?.let { tag ->
            AppLanguage.entries.firstOrNull { it.tag == tag }
        } ?: AppLanguage.ENGLISH
        val perf = prefs[Keys.PERFORMANCE_PROFILE]?.let {
            runCatching { PerformanceProfile.valueOf(it) }.getOrNull()
        } ?: PerformanceProfile.BALANCED
        val overlay = prefs[Keys.OVERLAY_CONFIG_JSON]?.let { decodeOverlayConfig(it) }
            ?: OverlayHudConfig()
        val areas = prefs[Keys.SAVED_AREAS_JSON]?.let { decodeSavedAreas(it) }
            ?: emptyList()
        val addonStatus = prefs[Keys.ADDON_STATUS_JSON]?.let { decodeAddonStatus(it) }
            ?: AddonStatusInfo()

        UserSettings(
            themeMode = theme,
            language = lang,
            showEditorGrid = prefs[Keys.SHOW_GRID] ?: true,
            activeSkinId = prefs[Keys.ACTIVE_SKIN_ID],
            selectedVersionId = prefs[Keys.SELECTED_VERSION_ID]
                ?: SkinPresets.supportedMinecraftVersions.first().id,
            performanceProfile = perf,
            gamerEmail = prefs[Keys.GAMER_EMAIL] ?: "",
            gamerTag = prefs[Keys.GAMER_TAG] ?: "",
            xboxLinkedGamertag = prefs[Keys.XBOX_LINKED_GAMERTAG] ?: "",
            isXboxGamertagLinked = prefs[Keys.IS_XBOX_GAMERTAG_LINKED] ?: false,
            isProfileConnected = prefs[Keys.IS_PROFILE_CONNECTED] ?: false,
            overlayConfig = overlay,
            savedBuildingAreas = areas,
            addonStatus = addonStatus,
            autoClearGameCache = prefs[Keys.AUTO_CLEAR_GAME_CACHE] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SYNC_LANG, language.tag)
            .apply()
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setShowEditorGrid(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun setAutoClearGameCache(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_CLEAR_GAME_CACHE] = enabled }
    }

    suspend fun setActiveSkinId(skinId: String) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_SKIN_ID] = skinId }
    }

    suspend fun setSelectedVersionId(versionId: String) {
        context.settingsDataStore.edit { it[Keys.SELECTED_VERSION_ID] = versionId }
    }

    suspend fun setPerformanceProfile(profile: PerformanceProfile) {
        context.settingsDataStore.edit { it[Keys.PERFORMANCE_PROFILE] = profile.name }
    }

    suspend fun saveOverlayConfig(config: OverlayHudConfig) {
        context.settingsDataStore.edit {
            it[Keys.OVERLAY_CONFIG_JSON] = encodeOverlayConfig(config)
        }
    }

    suspend fun saveBuildingAreas(areas: List<SavedBuildingArea>) {
        context.settingsDataStore.edit {
            it[Keys.SAVED_AREAS_JSON] = encodeSavedAreas(areas)
        }
    }

    suspend fun saveAddonStatus(status: AddonStatusInfo) {
        context.settingsDataStore.edit {
            it[Keys.ADDON_STATUS_JSON] = encodeAddonStatus(status)
        }
    }

    suspend fun saveGamerProfile(
        email: String,
        gamertag: String,
        xboxLinkedGamertag: String = "",
        linkWithXbox: Boolean = false
    ) {
        val cleanEmail = email.trim()
        val derivedTag = gamertag.trim().take(20).ifEmpty {
            xboxLinkedGamertag.trim().take(20).ifEmpty {
                cleanEmail.substringBefore("@").take(16).ifEmpty { "Player" }
            }
        }
        val cleanXbox = xboxLinkedGamertag.trim().take(20).ifEmpty {
            if (linkWithXbox) derivedTag else ""
        }
        context.settingsDataStore.edit {
            it[Keys.GAMER_EMAIL] = cleanEmail
            it[Keys.GAMER_TAG] = derivedTag
            it[Keys.XBOX_LINKED_GAMERTAG] = cleanXbox
            it[Keys.IS_XBOX_GAMERTAG_LINKED] = linkWithXbox && cleanXbox.isNotEmpty()
            it[Keys.IS_PROFILE_CONNECTED] = true
        }
    }

    suspend fun signOutGamerProfile() {
        context.settingsDataStore.edit {
            it[Keys.IS_PROFILE_CONNECTED] = false
            it[Keys.IS_XBOX_GAMERTAG_LINKED] = false
        }
    }

    private fun encodeOverlayConfig(cfg: OverlayHudConfig): String {
        val root = JSONObject().apply {
            put("schemaVersion", 2)
            put("autoStartOnLaunch", cfg.autoStartOnLaunch)
            put("ecoFriendlyMode", cfg.ecoFriendlyMode)
            put("targetFps", cfg.targetFps.coerceIn(60, 300))
            put("showFpsBadge", cfg.showFpsBadge)
            put("showChunkBorders", cfg.showChunkBorders)
            put("showChunkEdgeX", cfg.showChunkEdgeX)
            put("showChunkEdgeZ", cfg.showChunkEdgeZ)
            put("showChunkHeightY", cfg.showChunkHeightY)
            put("show3DChunkGrid", cfg.show3DChunkGrid)
            put("realTimeChunkUpdates", cfg.realTimeChunkUpdates)
            put("chunkYMin", cfg.chunkYMin.coerceIn(-64, 319))
            put("chunkYMax", cfg.chunkYMax.coerceIn(-64, 319))
            put("showRegionGrid64", cfg.showRegionGrid64)
            put("showBlockGrid1x1", cfg.showBlockGrid1x1)
            put("chunkBorderColorHex", cfg.chunkBorderColorHex)
            put("chunkEdgeZColorHex", cfg.chunkEdgeZColorHex)
            put("chunkEdgeYColorHex", cfg.chunkEdgeYColorHex)
            put("regionBorderColorHex", cfg.regionBorderColorHex)
            put("blockGridColorHex", cfg.blockGridColorHex)
            put("borderThicknessDp", cfg.borderThicknessDp.toDouble())
            put("showCoordinatesHud", cfg.showCoordinatesHud)
            put("showBlockCountHud", cfg.showBlockCountHud)
            put("customControlsEnabled", cfg.customControlsEnabled)
            put("replaceDefaultButtons", cfg.replaceDefaultButtons)
            put("editLayoutMode", cfg.editLayoutMode)
            put("interactiveGestureHud", cfg.interactiveGestureHud)
            put("showCrosshair", cfg.showCrosshair)
            put("crosshairStyle", cfg.crosshairStyle.name)
            put("crosshairSizeDp", cfg.crosshairSizeDp.toDouble())
            put("crosshairColorHex", cfg.crosshairColorHex)
            put("hudOpacity", cfg.hudOpacity.toDouble())
            put("hudScale", cfg.hudScale.toDouble())
            put("controlPreset", cfg.controlPreset.name)
            val arr = JSONArray()
            cfg.controlElements.forEach { el ->
                arr.put(
                    JSONObject().apply {
                        put("id", el.id)
                        put("label", el.label)
                        put("subLabel", el.subLabel)
                        put("x", el.xFraction.toDouble())
                        put("y", el.yFraction.toDouble())
                        put("size", el.sizeDp.toDouble())
                        put("visible", el.visible)
                        put("opacity", el.opacity.toDouble())
                        put("isToggleable", el.isToggleable)
                        put("supportsDoubleTap", el.supportsDoubleTap)
                    }
                )
            }
            put("controls", arr)
        }
        return root.toString()
    }

    private fun decodeOverlayConfig(raw: String): OverlayHudConfig {
        return runCatching {
            val obj = JSONObject(raw)
            val schemaVersion = obj.optInt("schemaVersion", 1)
            val preset = runCatching {
                ControlLayoutPreset.valueOf(obj.optString("controlPreset"))
            }.getOrDefault(ControlLayoutPreset.DEFAULT_BEDROCK)
            val crosshairStyle = runCatching {
                CrosshairStyle.valueOf(obj.optString("crosshairStyle"))
            }.getOrDefault(CrosshairStyle.PLUS)

            val arr = obj.optJSONArray("controls")
            // Migrate away from obsolete v1 square control layouts automatically
            val controls = if (schemaVersion >= 2 && arr != null && arr.length() > 0) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        add(
                            ControlElementLayout(
                                id = c.optString("id", "btn_$i"),
                                label = c.optString("label", "BTN"),
                                subLabel = c.optString("subLabel", ""),
                                xFraction = c.optDouble("x", 0.5).toFloat().coerceIn(0.04f, 0.96f),
                                yFraction = c.optDouble("y", 0.5).toFloat().coerceIn(0.06f, 0.94f),
                                sizeDp = c.optDouble("size", 50.0).toFloat().coerceIn(30f, 96f),
                                visible = c.optBoolean("visible", true),
                                opacity = c.optDouble("opacity", 0.88).toFloat().coerceIn(0.25f, 1.0f),
                                isToggleable = c.optBoolean("isToggleable", false),
                                supportsDoubleTap = c.optBoolean("supportsDoubleTap", false)
                            )
                        )
                    }
                }
            } else {
                OverlayHudConfig.defaultControlsForPreset(preset)
            }

            OverlayHudConfig(
                autoStartOnLaunch = obj.optBoolean("autoStartOnLaunch", true),
                ecoFriendlyMode = obj.optBoolean("ecoFriendlyMode", false),
                targetFps = obj.optInt("targetFps", 80).coerceIn(60, 300),
                showFpsBadge = obj.optBoolean("showFpsBadge", true),
                showChunkBorders = obj.optBoolean("showChunkBorders", false),
                showChunkEdgeX = obj.optBoolean("showChunkEdgeX", true),
                showChunkEdgeZ = obj.optBoolean("showChunkEdgeZ", true),
                showChunkHeightY = obj.optBoolean("showChunkHeightY", true),
                show3DChunkGrid = obj.optBoolean("show3DChunkGrid", true),
                realTimeChunkUpdates = obj.optBoolean("realTimeChunkUpdates", true),
                chunkYMin = obj.optInt("chunkYMin", -64).coerceIn(-64, 319),
                chunkYMax = obj.optInt("chunkYMax", 319).coerceIn(-64, 319),
                showRegionGrid64 = obj.optBoolean("showRegionGrid64", false),
                showBlockGrid1x1 = obj.optBoolean("showBlockGrid1x1", false),
                chunkBorderColorHex = obj.optInt("chunkBorderColorHex", 0xFF00E676.toInt()),
                chunkEdgeZColorHex = obj.optInt("chunkEdgeZColorHex", 0xFFFF1744.toInt()),
                chunkEdgeYColorHex = obj.optInt("chunkEdgeYColorHex", 0xFFFFEA00.toInt()),
                regionBorderColorHex = obj.optInt("regionBorderColorHex", 0xFFFFC107.toInt()),
                blockGridColorHex = obj.optInt("blockGridColorHex", 0xFF00E5FF.toInt()),
                borderThicknessDp = obj.optDouble("borderThicknessDp", 2.0).toFloat().coerceIn(1f, 6f),
                showCoordinatesHud = obj.optBoolean("showCoordinatesHud", true),
                showBlockCountHud = obj.optBoolean("showBlockCountHud", true),
                customControlsEnabled = obj.optBoolean("customControlsEnabled", false),
                replaceDefaultButtons = obj.optBoolean("replaceDefaultButtons", false),
                editLayoutMode = obj.optBoolean("editLayoutMode", false),
                interactiveGestureHud = obj.optBoolean("interactiveGestureHud", false),
                showCrosshair = obj.optBoolean("showCrosshair", false),
                crosshairStyle = crosshairStyle,
                crosshairSizeDp = obj.optDouble("crosshairSizeDp", 18.0).toFloat().coerceIn(10f, 40f),
                crosshairColorHex = obj.optInt("crosshairColorHex", 0xFFFFFFFF.toInt()),
                hudOpacity = obj.optDouble("hudOpacity", 0.85).toFloat().coerceIn(0.35f, 1.0f),
                hudScale = obj.optDouble("hudScale", 1.0).toFloat().coerceIn(0.75f, 1.4f),
                controlPreset = preset,
                controlElements = controls
            )
        }.getOrDefault(OverlayHudConfig())
    }

    private fun encodeSavedAreas(areas: List<SavedBuildingArea>): String {
        val arr = JSONArray()
        areas.forEach { area ->
            arr.put(
                JSONObject().apply {
                    put("id", area.id)
                    put("name", area.name)
                    put("presetType", area.presetType.name)
                    put("x1", area.pos1.x); put("y1", area.pos1.y); put("z1", area.pos1.z)
                    put("x2", area.pos2.x); put("y2", area.pos2.y); put("z2", area.pos2.z)
                    put("anchorMode", area.anchorMode.name)
                    put("orientation", area.orientation.name)
                    put("singleChunkMode", area.singleChunkMode)
                    put("colorHex", area.colorHex)
                    put("transparency", area.transparency.toDouble())
                    put("createdAtMs", area.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeSavedAreas(raw: String): List<SavedBuildingArea> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rawPreset = o.optString("presetType")
                    val preset = when (rawPreset) {
                        "HOUSE" -> BuildingPresetType.COMPACT_MODERN_HOUSE
                        else -> runCatching { BuildingPresetType.valueOf(rawPreset) }.getOrDefault(BuildingPresetType.CUSTOM)
                    }
                    val anchor = runCatching {
                        AnchorMode.valueOf(o.optString("anchorMode"))
                    }.getOrDefault(AnchorMode.PLAYER_FEET)
                    val orient = runCatching {
                        PlacementOrientation.valueOf(o.optString("orientation"))
                    }.getOrDefault(PlacementOrientation.NORTH_EAST)
                    add(
                        SavedBuildingArea(
                            id = o.optString("id", "area_$i"),
                            name = o.optString("name", "Saved Area"),
                            presetType = preset,
                            pos1 = BlockPos(o.optInt("x1"), o.optInt("y1", 64), o.optInt("z1")),
                            pos2 = BlockPos(o.optInt("x2"), o.optInt("y2", 75), o.optInt("z2")),
                            anchorMode = anchor,
                            orientation = orient,
                            singleChunkMode = o.optBoolean("singleChunkMode", false),
                            colorHex = o.optInt("colorHex", preset.defaultColorHex),
                            transparency = o.optDouble("transparency", 0.35).toFloat().coerceIn(0.1f, 0.9f),
                            createdAtMs = o.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeAddonStatus(status: AddonStatusInfo): String = JSONObject().apply {
        put("installState", status.installState.name)
        put("lastExportedFilePath", status.lastExportedFilePath)
        put("lastExportedAtMs", status.lastExportedAtMs)
        put("targetMinecraftVersion", status.targetMinecraftVersion)
        put("packVersion", status.packVersion)
    }.toString()

    private fun decodeAddonStatus(raw: String): AddonStatusInfo = runCatching {
        val o = JSONObject(raw)
        val state = runCatching {
            AddonInstallState.valueOf(o.optString("installState"))
        }.getOrDefault(AddonInstallState.NOT_EXPORTED)
        AddonStatusInfo(
            installState = state,
            lastExportedFilePath = o.optString("lastExportedFilePath", ""),
            lastExportedAtMs = o.optLong("lastExportedAtMs", 0L),
            targetMinecraftVersion = o.optString("targetMinecraftVersion", "1.26.66"),
            packVersion = o.optString("packVersion", "1.0.0")
        )
    }.getOrDefault(AddonStatusInfo())
}
