package com.example.medianest.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.medianest.ui.theme.MediaNestThemeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

class ThemePreferences(private val context: Context) {
    companion object {
        private val KEY_THEME_ID = stringPreferencesKey("theme_id")
        val DEFAULT_THEME = MediaNestThemeOption.Default
    }

    val themeOption: Flow<MediaNestThemeOption> = context.themeStore.data.map { prefs ->
        MediaNestThemeOption.fromId(prefs[KEY_THEME_ID])
    }

    suspend fun setTheme(option: MediaNestThemeOption) {
        context.themeStore.edit { prefs ->
            prefs[KEY_THEME_ID] = option.id
        }
    }
}
