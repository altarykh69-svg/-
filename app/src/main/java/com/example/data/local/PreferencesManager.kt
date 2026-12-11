package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "app_preferences")

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class AppPreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val uiRtlArabic: Boolean = true,
    val offlineModeOnly: Boolean = false,
    val soundEffectsEnabled: Boolean = true,
)

class PreferencesManager(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val rtlKey = booleanPreferencesKey("ui_rtl_arabic")
    private val offlineKey = booleanPreferencesKey("offline_mode_only")
    private val soundEffectsKey = booleanPreferencesKey("sound_effects_enabled")

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val themeRaw = prefs[themeKey] ?: ThemePreference.SYSTEM.name
        val theme = ThemePreference.entries.firstOrNull { it.name == themeRaw } ?: ThemePreference.SYSTEM
        AppPreferences(
            themePreference = theme,
            uiRtlArabic = prefs[rtlKey] ?: true,
            offlineModeOnly = prefs[offlineKey] ?: false,
            soundEffectsEnabled = prefs[soundEffectsKey] ?: true,
        )
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { it[themeKey] = preference.name }
    }

    suspend fun setUiRtlArabic(enabled: Boolean) {
        context.dataStore.edit { it[rtlKey] = enabled }
    }

    suspend fun setOfflineModeOnly(enabled: Boolean) {
        context.dataStore.edit { it[offlineKey] = enabled }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[soundEffectsKey] = enabled }
    }
}
