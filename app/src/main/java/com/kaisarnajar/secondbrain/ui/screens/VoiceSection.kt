package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Switch
import com.kaisarnajar.secondbrain.ui.components.SettingsDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.components.AiLabel
import com.kaisarnajar.secondbrain.ui.components.AppSheet
import com.kaisarnajar.secondbrain.ui.components.SectionHeader
import com.kaisarnajar.secondbrain.ui.components.SettingsGroup
import com.kaisarnajar.secondbrain.ui.components.SettingsRow
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.viewmodel.SettingsViewModel
import com.kaisarnajar.secondbrain.voice.VoiceInput
import com.kaisarnajar.secondbrain.voice.VoiceLanguages

/** "Voice" in Settings: the language voice questions are heard in. Hidden without on-device speech. */
@Composable
fun VoiceSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val voice = remember { VoiceInput(context) }
    if (!voice.available) return
    val language by viewModel.voiceLanguage.collectAsState()
    val autoSend by viewModel.voiceAutoSend.collectAsState()
    var choosing by remember { mutableStateOf(false) }

    SettingsGroup("Voice") {
        SettingsRow(
            icon = Icons.Outlined.Language,
            title = "Language",
            description = if (language.isEmpty()) "Same as the phone" else VoiceLanguages.displayName(language),
            onClick = { choosing = true }
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.AutoMirrored.Outlined.Send,
            title = "Send when I stop speaking",
            description = "Off: check the words, then tap send",
            onClick = { viewModel.setVoiceAutoSend(!autoSend) },
            trailing = { Switch(checked = autoSend, onCheckedChange = viewModel::setVoiceAutoSend) }
        )
    }

    if (choosing) {
        LanguageSheet(
            voice = voice,
            selected = language,
            onSelect = { tag, onPhone ->
                viewModel.setVoiceLanguage(tag)
                if (tag.isNotEmpty() && !onPhone) voice.download(tag)
                choosing = false
            },
            onDismiss = { choosing = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(
    voice: VoiceInput,
    selected: String,
    onSelect: (tag: String, onPhone: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var languages by remember { mutableStateOf<VoiceLanguages?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { voice.languages { languages = it; loaded = true } }

    AppSheet(onDismiss = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            "Voice language",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm)
        )
        Text(
            "Speech is turned into text on this phone. Languages not on the phone yet are fetched by the phone's speech service when you pick one.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screen)
        )
        LazyColumn(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xl)) {
            item { LanguageRow("Same as the phone", null, selected.isEmpty()) { onSelect("", true) } }
            val list = languages
            if (!loaded) {
                item {
                    Row(Modifier.fillMaxWidth().padding(Spacing.xl), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (list != null) {
                if (list.onPhone.isNotEmpty()) {
                    item { Header("On this phone", list.onPhone.size) }
                    items(sorted(list.onPhone), key = { "on-$it" }) { tag ->
                        LanguageRow(VoiceLanguages.displayName(tag), tag, selected == tag) { onSelect(tag, true) }
                    }
                }
                if (list.canGet.isNotEmpty()) {
                    item { Header("Can be fetched", list.canGet.size) }
                    items(sorted(list.canGet), key = { "get-$it" }) { tag ->
                        LanguageRow(VoiceLanguages.displayName(tag), tag, selected == tag) { onSelect(tag, false) }
                    }
                }
            }
        }
    }
}

private fun sorted(tags: List<String>) = tags.sortedBy { VoiceLanguages.displayName(it).lowercase() }

@Composable
private fun Header(title: String, count: Int) {
    SectionHeader(title, count = count, modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm))
}

@Composable
private fun LanguageRow(name: String, tag: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = 2.dp)
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(Spacing.sm))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
        }
        tag?.let { AiLabel(it, Modifier.padding(end = Spacing.md)) }
    }
}
