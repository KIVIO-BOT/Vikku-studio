package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AccentPreset
import com.example.core.model.PetType
import com.example.core.model.StudioSettings
import com.example.core.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "vikku_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val ACCENT = stringPreferencesKey("accent_preset")
        val PET_TYPE = stringPreferencesKey("pet_type")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val PARTICLES = booleanPreferencesKey("particles_enabled")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val FONT_SIZE = intPreferencesKey("editor_font_size")
        val KEYSTORE_ALIAS = stringPreferencesKey("keystore_alias")
        val KEYSTORE_CN = stringPreferencesKey("keystore_cn")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            themePreference = prefs[Keys.THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.DARK,
            accentPreset = prefs[Keys.ACCENT]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
                ?: AccentPreset.VIOLET_BLUE,
            petType = prefs[Keys.PET_TYPE]?.let { runCatching { PetType.valueOf(it) }.getOrNull() }
                ?: PetType.CAT,
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            particlesEnabled = prefs[Keys.PARTICLES] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 13,
            keystoreAlias = prefs[Keys.KEYSTORE_ALIAS] ?: "vikku_dev",
            keystoreCn = prefs[Keys.KEYSTORE_CN] ?: "VIKKU Studio Local"
        )
    }

    suspend fun setThemePreference(value: ThemePreference) {
        context.studioDataStore.edit { it[Keys.THEME] = value.name }
    }

    suspend fun setAccentPreset(value: AccentPreset) {
        context.studioDataStore.edit { it[Keys.ACCENT] = value.name }
    }

    suspend fun setPetType(value: PetType) {
        context.studioDataStore.edit { it[Keys.PET_TYPE] = value.name }
    }

    suspend fun setAnimationsEnabled(value: Boolean) {
        context.studioDataStore.edit { it[Keys.ANIMATIONS] = value }
    }

    suspend fun setParticlesEnabled(value: Boolean) {
        context.studioDataStore.edit { it[Keys.PARTICLES] = value }
    }

    suspend fun setAutosaveEnabled(value: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE] = value }
    }

    suspend fun setShowLineNumbers(value: Boolean) {
        context.studioDataStore.edit { it[Keys.LINE_NUMBERS] = value }
    }

    suspend fun setEditorFontSize(sizeSp: Int) {
        context.studioDataStore.edit { it[Keys.FONT_SIZE] = sizeSp.coerceIn(10, 20) }
    }

    suspend fun setKeystoreIdentity(alias: String, cn: String) {
        context.studioDataStore.edit {
            it[Keys.KEYSTORE_ALIAS] = alias.ifBlank { "vikku_dev" }
            it[Keys.KEYSTORE_CN] = cn.ifBlank { "VIKKU Studio Local" }
        }
    }
}
