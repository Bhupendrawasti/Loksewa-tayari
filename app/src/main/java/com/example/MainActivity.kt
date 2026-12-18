package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ThemeMode
import com.example.ui.AppRoot
import com.example.ui.components.SplashOverlay
import com.example.ui.theme.HamroLoksewaTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as StudyApp

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    repository = app.repository,
                    objectiveRepo = app.objectiveNotesRepository,
                    iqRepo = app.iqNotesRepository,
                    currentAffairsRepo = app.currentAffairsRepository,
                    gorkhapatraRepo = app.gorkhapatraRepository,
                    oldQuestionsRepo = app.oldQuestionPapersRepository,
                    subjectiveRepo = app.subjectiveNotesRepository,
                    gaukhaneRepo = app.gaukhaneKathaRepository,
                    syncManager = app.syncManager,
                    preferences = app.preferences
                )
            )
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            var showSplash by rememberSaveable { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                if (showSplash) {
                    delay(1000L)
                    showSplash = false
                }
            }

            HamroLoksewaTheme(themeMode = themeMode) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 450),
                    label = "splash_transition"
                ) { splashVisible ->
                    if (splashVisible) {
                        SplashOverlay()
                    } else {
                        AppRoot(
                            app = app,
                            mainViewModel = mainViewModel
                        )
                    }
                }
            }
        }
    }
}
