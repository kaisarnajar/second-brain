package com.kaisarnajar.secondbrain

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import com.kaisarnajar.secondbrain.security.AppLock
import com.kaisarnajar.secondbrain.security.Biometrics
import com.kaisarnajar.secondbrain.security.LockState
import com.kaisarnajar.secondbrain.ui.screens.LockScreen
import com.kaisarnajar.secondbrain.data.settings.ThemeMode
import com.kaisarnajar.secondbrain.ui.navigation.SecondBrainNavGraph
import com.kaisarnajar.secondbrain.ui.navigation.QuickAction
import com.kaisarnajar.secondbrain.ui.theme.SecondBrainTheme
import com.kaisarnajar.secondbrain.viewmodel.NotesViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var appLock: AppLock

    private val lock get() = appLock.lock
    private var lockMessage by mutableStateOf<String?>(null)

    /** Where the widget or a shortcut asked to go; handled once the notes are showing. */
    private var quickAction by mutableStateOf<QuickAction?>(null)

    private val notesViewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            quickAction = QuickAction.from(intent)
            handleShare(intent)
        }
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
            val lockState by lock.state.collectAsState()
            // With the lock on, recent apps shows a blank card instead of your notes.
            val lockOn by appLock.enabled.collectAsState()
            DisposableEffect(lockOn) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!lockOn)
                onDispose {}
            }
            SecondBrainTheme(darkTheme = darkTheme, dynamicColor = wallpaperColors) {
                when (lockState) {
                    LockState.LOADING -> Unit // A moment of the plain background.
                    LockState.LOCKED -> LockScreen(lockMessage, ::unlock)
                    LockState.UNLOCKED -> welcomeDone?.let { done ->
                        SecondBrainNavGraph(
                            notesViewModel = notesViewModel,
                            showWelcome = !done,
                            quickAction = quickAction,
                            onQuickActionDone = { quickAction = null }
                        )
                    }
                }
            }
        }
    }

    private fun unlock() {
        if (lock.authenticating) return
        lock.authenticating = true
        lockMessage = null
        Biometrics.authenticate(this, "Unlock Second Brain") { ok, message ->
            if (ok) lock.unlocked() else {
                lock.authenticating = false
                lockMessage = message
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lock.onReturn()
    }

    override fun onStop() {
        super.onStop()
        lock.onLeave()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        QuickAction.from(intent)?.let { quickAction = it }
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
