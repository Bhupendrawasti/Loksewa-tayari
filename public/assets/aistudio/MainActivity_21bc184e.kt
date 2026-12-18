package com.bhupendra.hamroloksewa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.bhupendra.hamroloksewa.ui.AppRoot
import com.bhupendra.hamroloksewa.ui.AppTheme
import com.bhupendra.hamroloksewa.data.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as StudyApp
        setContent {
            val mode by app.preferences.theme.collectAsState(initial = ThemeMode.SYSTEM)
            AppTheme(mode) { AppRoot(app.repository, app.preferences) }
        }
    }
}
