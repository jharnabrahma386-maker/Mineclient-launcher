package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.ThemeMode
import com.example.domain.skin.SkinPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
    val isProfileConnected: Boolean = false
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
            isProfileConnected = prefs[Keys.IS_PROFILE_CONNECTED] ?: false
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
}
