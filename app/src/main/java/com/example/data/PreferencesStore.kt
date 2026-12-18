package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore("hamro_loksewa_preferences")

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

class PreferencesStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val fontKey = intPreferencesKey("font_size")
    private val lastSyncKey = longPreferencesKey("last_sync_ts")

    val theme: Flow<ThemeMode> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            runCatching { ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM)
        }

    val fontSize: Flow<Int> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> (prefs[fontKey] ?: 16).coerceIn(12, 32) }

    val lastSyncTimestamp: Flow<Long> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> prefs[lastSyncKey] ?: 0L }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setFontSize(size: Int) {
        context.dataStore.edit { it[fontKey] = size.coerceIn(12, 32) }
    }

    suspend fun recordSync(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[lastSyncKey] = timestamp }
    }
}
