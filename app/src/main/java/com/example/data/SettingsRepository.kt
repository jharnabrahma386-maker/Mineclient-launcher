package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.ControlElementLayout
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PerformanceProfile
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
    val isProfileConnected: Boolean = false,
    val overlayConfig: OverlayHudConfig = OverlayHudConfig()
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
        val IS_PROFILE_CONNECTED = booleanPreferencesKey("is_profile_connected")
        val OVERLAY_CONFIG_JSON = stringPreferencesKey("overlay_config_json")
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
            isProfileConnected = prefs[Keys.IS_PROFILE_CONNECTED] ?: false,
            overlayConfig = overlay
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

    suspend fun saveGamerProfile(email: String, gamertag: String) {
        val cleanEmail = email.trim()
        val derivedTag = gamertag.trim().ifEmpty {
            cleanEmail.substringBefore("@").take(16).ifEmpty { "Player" }
        }
        context.settingsDataStore.edit {
            it[Keys.GAMER_EMAIL] = cleanEmail
            it[Keys.GAMER_TAG] = derivedTag
            it[Keys.IS_PROFILE_CONNECTED] = true
        }
    }

    suspend fun signOutGamerProfile() {
        context.settingsDataStore.edit {
            it[Keys.IS_PROFILE_CONNECTED] = false
        }
    }

    private fun encodeOverlayConfig(cfg: OverlayHudConfig): String {
        val root = JSONObject().apply {
            put("autoStartOnLaunch", cfg.autoStartOnLaunch)
            put("targetFps", cfg.targetFps.coerceIn(60, 300))
            put("showFpsMonitor", cfg.showFpsMonitor)
            put("showMemoryMonitor", cfg.showMemoryMonitor)
            put("showThermalMonitor", cfg.showThermalMonitor)
            put("showChunkBorders", cfg.showChunkBorders)
            put("dynamicZoomEnabled", cfg.dynamicZoomEnabled)
            put("zoomMultiplier", cfg.zoomMultiplier.toDouble())
            put("showCrosshair", cfg.showCrosshair)
            put("showControlLayout", cfg.showControlLayout)
            put("hudOpacity", cfg.hudOpacity.toDouble())
            put("hudScale", cfg.hudScale.toDouble())
            put("thermalGuardEnabled", cfg.thermalGuardEnabled)
            put("memoryAutoTrimEnabled", cfg.memoryAutoTrimEnabled)
            put("controlPreset", cfg.controlPreset.name)
            val arr = JSONArray()
            cfg.controlElements.forEach { el ->
                arr.put(
                    JSONObject().apply {
                        put("id", el.id)
                        put("label", el.label)
                        put("x", el.xFraction.toDouble())
                        put("y", el.yFraction.toDouble())
                        put("size", el.sizeDp.toDouble())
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
            val preset = runCatching {
                ControlLayoutPreset.valueOf(obj.optString("controlPreset"))
            }.getOrDefault(ControlLayoutPreset.CLASSIC_THUMB)
            val arr = obj.optJSONArray("controls")
            val controls = if (arr != null && arr.length() > 0) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        add(
                            ControlElementLayout(
                                id = c.optString("id", "btn_$i"),
                                label = c.optString("label", "BTN"),
                                xFraction = c.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                                yFraction = c.optDouble("y", 0.5).toFloat().coerceIn(0.08f, 0.92f),
                                sizeDp = c.optDouble("size", 52.0).toFloat().coerceIn(32f, 120f)
                            )
                        )
                    }
                }
            } else {
                OverlayHudConfig.defaultControlsForPreset(preset)
            }
            OverlayHudConfig(
                autoStartOnLaunch = obj.optBoolean("autoStartOnLaunch", true),
                targetFps = obj.optInt("targetFps", 120).coerceIn(60, 300),
                showFpsMonitor = obj.optBoolean("showFpsMonitor", true),
                showMemoryMonitor = obj.optBoolean("showMemoryMonitor", true),
                showThermalMonitor = obj.optBoolean("showThermalMonitor", true),
                showChunkBorders = obj.optBoolean("showChunkBorders", false),
                dynamicZoomEnabled = obj.optBoolean("dynamicZoomEnabled", false),
                zoomMultiplier = obj.optDouble("zoomMultiplier", 2.0).toFloat().coerceIn(1.5f, 4.0f),
                showCrosshair = obj.optBoolean("showCrosshair", false),
                showControlLayout = obj.optBoolean("showControlLayout", false),
                hudOpacity = obj.optDouble("hudOpacity", 0.85).toFloat().coerceIn(0.35f, 1.0f),
                hudScale = obj.optDouble("hudScale", 1.0).toFloat().coerceIn(0.75f, 1.4f),
                thermalGuardEnabled = obj.optBoolean("thermalGuardEnabled", true),
                memoryAutoTrimEnabled = obj.optBoolean("memoryAutoTrimEnabled", true),
                controlPreset = preset,
                controlElements = controls
            )
        }.getOrDefault(OverlayHudConfig())
    }
}

