package com.kaisarnajar.secondbrain

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import com.kaisarnajar.secondbrain.data.settings.ThemeMode
import com.kaisarnajar.secondbrain.ui.navigation.SecondBrainNavGraph
import com.kaisarnajar.secondbrain.ui.theme.SecondBrainTheme
import com.kaisarnajar.secondbrain.viewmodel.NotesViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository

    private val notesViewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleShare(intent)
        enableEdgeToEdge()
        setContent {
            val themeMode by settings.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val wallpaperColors by settings.wallpaperColors.collectAsState(initial = false)
            // null while the setting loads, so the first frame doesn't flash the wrong screen.
            val welcomeDone by settings.welcomeDone.collectAsState(initial = null)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme }
                )
                onDispose {}
            }
            SecondBrainTheme(darkTheme = darkTheme, dynamicColor = wallpaperColors) {
                welcomeDone?.let { done ->
                    SecondBrainNavGraph(notesViewModel = notesViewModel, showWelcome = !done)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        handleShareIntent(intent, notesViewModel)
        // Consume it so a configuration change does not import the same thing again.
        intent?.action = null
    }
}

// Files or text shared into the app become notes; the Notes tab shows the result.
private fun MainActivity.handleShareIntent(intent: Intent?, viewModel: NotesViewModel) {
    when (intent?.action) {
        Intent.ACTION_SEND -> {
            val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            when {
                stream != null -> viewModel.importFiles(listOf(stream))
                !text.isNullOrBlank() -> viewModel.importSharedText(intent.getStringExtra(Intent.EXTRA_SUBJECT), text)
            }
        }
        Intent.ACTION_SEND_MULTIPLE -> {
            val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            if (!uris.isNullOrEmpty()) viewModel.importFiles(uris)
        }
    }
}

// Same scrim colors as the androidx default for 3-button navigation.
private val LightScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
