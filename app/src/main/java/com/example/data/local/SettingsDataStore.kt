package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "routineflow_settings"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
        val LANGUAGE = stringPreferencesKey("language")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_defaults")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            autoAdvance = prefs[Keys.AUTO_ADVANCE] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE])
        )
    }

    suspend fun getSettingsSnapshot(): AppSettings = settingsFlow.first()

    suspend fun hasSeededDefaults(): Boolean =
        context.settingsDataStore.data.first()[Keys.HAS_SEEDED] ?: false

    suspend fun markSeededDefaults() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEDED] = true
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setAutoAdvance(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_ADVANCE] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun applySettings(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = settings.isDarkMode
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.AUTO_ADVANCE] = settings.autoAdvance
            prefs[Keys.LANGUAGE] = settings.language.code
        }
    }
}
