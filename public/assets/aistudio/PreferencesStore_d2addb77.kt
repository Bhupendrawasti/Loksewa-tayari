package com.bhupendra.hamroloksewa.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import java.io.IOException

private val Context.dataStore by preferencesDataStore("user_preferences")
enum class ThemeMode { LIGHT, DARK, SYSTEM }
class PreferencesStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val fontKey = intPreferencesKey("font_size")
    val theme: Flow<ThemeMode> = context.dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map {
        runCatching { ThemeMode.valueOf(it[themeKey] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
    }
    val fontSize: Flow<Int> = context.dataStore.data.map { it[fontKey] ?: 16 }
    suspend fun setTheme(mode: ThemeMode) { context.dataStore.edit { it[themeKey] = mode.name } }
    suspend fun setFont(size: Int) { context.dataStore.edit { it[fontKey] = size.coerceIn(12,32) } }
}
