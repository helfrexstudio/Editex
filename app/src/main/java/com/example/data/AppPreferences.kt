package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.model.AspectRatioOption
import com.example.model.ExportResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "helfrex_cut_prefs")

data class StudioPreferences(
    val language: AppLanguage = AppLanguage.TURKISH,
    val darkTheme: Boolean = true,
    val defaultRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val defaultResolution: ExportResolution = ExportResolution.RES_1080P,
    val defaultFps: Int = 30,
    val autoSave: Boolean = true,
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_RATIO = stringPreferencesKey("default_ratio")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
    }

    val preferences: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        StudioPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: AppLanguage.TURKISH.code),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultRatio = runCatching {
                AspectRatioOption.valueOf(prefs[Keys.DEFAULT_RATIO] ?: AspectRatioOption.RATIO_9_16.name)
            }.getOrDefault(AspectRatioOption.RATIO_9_16),
            defaultResolution = runCatching {
                ExportResolution.valueOf(prefs[Keys.DEFAULT_RESOLUTION] ?: ExportResolution.RES_1080P.name)
            }.getOrDefault(ExportResolution.RES_1080P),
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultRatio(ratio: AspectRatioOption) {
        context.studioDataStore.edit { it[Keys.DEFAULT_RATIO] = ratio.name }
    }

    suspend fun setDefaultResolution(resolution: ExportResolution) {
        context.studioDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = resolution.name }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }
}
