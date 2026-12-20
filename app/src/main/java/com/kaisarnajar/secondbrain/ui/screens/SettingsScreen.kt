package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Timer
import com.kaisarnajar.secondbrain.data.settings.LockAfter
import com.kaisarnajar.secondbrain.security.Biometrics
import com.kaisarnajar.secondbrain.viewmodel.SettingsViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kaisarnajar.secondbrain.ui.components.AppDialog
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kaisarnajar.secondbrain.data.settings.ThemeMode
import com.kaisarnajar.secondbrain.ui.components.LocalDockInset
import com.kaisarnajar.secondbrain.ui.components.ScreenHeader
import com.kaisarnajar.secondbrain.ui.components.SettingsDivider
import com.kaisarnajar.secondbrain.ui.components.SettingsGroup
import com.kaisarnajar.secondbrain.ui.components.SettingsRow
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.viewmodel.ModelsViewModel
import com.kaisarnajar.secondbrain.viewmodel.DataViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenModelSetup: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    modelsViewModel: ModelsViewModel = hiltViewModel(),
    dataViewModel: DataViewModel = hiltViewModel()
) {
    val themeMode by viewModel.themeMode.collectAsState()
    val wallpaperColors by viewModel.wallpaperColors.collectAsState()
    val context = LocalContext.current
    var showLicenses by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        modelsViewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        dataViewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val dockInset = LocalDockInset.current
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState, Modifier.padding(bottom = dockInset)) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ScreenHeader(title = "Settings", eyebrow = "Second Brain")
            Column(Modifier.padding(horizontal = Spacing.screen)) {
                ModelsSection(modelsViewModel, onOpenModelSetup)

                SettingsGroup("Appearance") {
                    SettingsRow(
                        icon = Icons.Outlined.Palette,
                        title = "Theme",
                        description = "Light, dark, or follow your phone"
                    ) {
                        val options = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            options.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) { Text(label) }
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsDivider()
                        SettingsRow(
                            icon = Icons.Outlined.Wallpaper,
                            title = "Wallpaper colors",
                            description = "Take the accent color from your wallpaper",
                            onClick = { viewModel.setWallpaperColors(!wallpaperColors) },
                            trailing = { Switch(checked = wallpaperColors, onCheckedChange = viewModel::setWallpaperColors) }
                        )
                    }
                }

                VoiceSection(viewModel)

                PrivacySection(viewModel)

                DataSection(dataViewModel)

                SettingsGroup("About") {
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = "Version",
                        description = remember { appVersion(context) }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Description,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = "Open-source licenses",
                        description = "Fonts and libraries used by Second Brain",
                        onClick = { showLicenses = true }
                    )
                }
            }
            Spacer(Modifier.height(dockInset + Spacing.lg))
        }
    }

    if (showLicenses) {
        val text = remember {
            FONT_LICENSES.joinToString("\n\n") { (name, file) ->
                val body = runCatching {
                    context.assets.open("licenses/$file").bufferedReader().use { it.readText() }
                }.getOrDefault("")
                "$name\n\n$body"
            }
        }
        AppDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Fonts") },
            text = {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("Close") } }
        )
    }
}

/** The bundled fonts and their license files in assets/licenses. */
private val FONT_LICENSES = listOf(
    "Newsreader" to "Newsreader-OFL.txt",
    "Inter" to "Inter-OFL.txt",
    "JetBrains Mono" to "JetBrainsMono-OFL.txt"
)

private fun appVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull() ?: "Unknown"

/** What stays on the phone, and the few times the internet is used. */
@Composable
private fun PrivacySection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val appLock by viewModel.appLock.collectAsState()
    var lockProblem by remember { mutableStateOf<String?>(null) }
    // Turning the lock on asks to unlock once, so you know it works before it guards anything.
    val setLock: (Boolean) -> Unit = { on ->
        lockProblem = null
        val activity = context as? androidx.fragment.app.FragmentActivity
        when {
            !on -> viewModel.setAppLock(false)
            !Biometrics.canLock(context) -> lockProblem = "Set a screen lock on your phone first (Settings → Security)."
            activity != null -> Biometrics.authenticate(activity, "Turn on app lock") { ok, message ->
                if (ok) viewModel.setAppLock(true) else lockProblem = message
            }
        }
    }
    SettingsGroup("Privacy") {
        SettingsRow(
            icon = Icons.Outlined.Fingerprint,
            title = "App lock",
            description = lockProblem ?: "Ask for your fingerprint, face or screen lock to open Second Brain",
            onClick = { setLock(!appLock) },
            trailing = { Switch(checked = appLock, onCheckedChange = setLock) }
        )
        if (appLock) {
            val lockAfter by viewModel.lockAfter.collectAsState()
            SettingsDivider()
            SettingsRow(
                icon = Icons.Outlined.Timer,
                title = "Lock again",
                description = "After you leave the app. Recent apps hides your notes while the lock is on."
            ) {
                val options = LockAfter.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = lockAfter == option,
                            onClick = { viewModel.setLockAfter(option) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) { Text(option.label) }
                    }
                }
            }
        }
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.Lock,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Everything stays on this phone",
            description = "Your notes, search index, chats and AI answers are made and kept here. No account, no cloud."
        )
        if (viewModel.encrypted) {
            SettingsDivider()
            SettingsRow(
                icon = Icons.Outlined.EnhancedEncryption,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Encrypted on this phone",
                description = "Notes, chats, the search index, kept originals and voice notes are stored encrypted. " +
                    "The key is held by Android's Keystore and never leaves the phone."
            )
        }
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.Language,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "When the internet is used",
            description = "Only to download AI models from Hugging Face, when you ask. Reading text in images uses " +
                "Google ML Kit on the phone, which may send Google anonymous usage statistics, never your images or text."
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.CloudOff,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Not in cloud backups",
            description = "Android doesn't copy your notes to Google Drive or any other cloud. Make your own copy with Back up notes."
        )
    }
}
