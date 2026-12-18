package com.bhupendra.hamroloksewa.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import com.bhupendra.hamroloksewa.data.ThemeMode

private val Light = lightColorScheme(primary=Color(0xFF1565C0), secondary=Color(0xFF42A5F5), tertiary=Color(0xFFFFB300), background=Color(0xFFEDF2FB), surface=Color.White, outlineVariant=Color(0xFFD6E2E9))
private val Dark = darkColorScheme(primary=Color(0xFF42A5F5), secondary=Color(0xFF90CAF9), tertiary=Color(0xFFFFB300), background=Color(0xFF121212), surface=Color(0xFF1E1E1E))
@Composable fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when(mode) { ThemeMode.LIGHT -> false; ThemeMode.DARK -> true; ThemeMode.SYSTEM -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme=if(dark) Dark else Light, typography=Typography(), content=content)
}
