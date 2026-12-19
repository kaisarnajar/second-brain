package com.kaisarnajar.secondbrain.ui.screens

import com.kaisarnajar.secondbrain.ui.components.AppDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.Sizes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kaisarnajar.secondbrain.ui.components.SettingsDivider
import com.kaisarnajar.secondbrain.ui.components.SettingsGroup
import com.kaisarnajar.secondbrain.ui.components.SettingsRow
import com.kaisarnajar.secondbrain.viewmodel.DataViewModel

/** "Your data" in Settings: back up, restore and erase notes. */
@Composable
fun DataSection(viewModel: DataViewModel) {
    val busy by viewModel.busy.collectAsState()
    val originalsBytes by viewModel.originalsBytes.collectAsState()
    var withOriginals by remember { mutableStateOf(true) }
    var chooseBackup by remember { mutableStateOf(false) }
    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { viewModel.backUp(it, withOriginals && originalsBytes > 0) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::restore)
    }
    var confirmErase by remember { mutableStateOf(false) }

    SettingsGroup("Your data") {
        SettingsRow(
            icon = Icons.Outlined.Archive,
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Back up notes",
            description = "Save all notes as Markdown files in one ZIP, wherever you choose, with their originals if you like",
            onClick = {
                if (busy) return@SettingsRow
                if (originalsBytes > 0) chooseBackup = true else backUp.launch(viewModel.suggestedBackupName())
            }
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.Unarchive,
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Restore from backup",
            description = "Add notes and their originals from a Second Brain backup. Notes you already have are skipped.",
            onClick = { if (!busy) restore.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Erase everything",
            description = "Delete all notes and chats from this phone",
            onClick = { if (!busy) confirmErase = true }
        )
    }

    if (chooseBackup) {
        AppDialog(
            onDismissRequest = { chooseBackup = false },
            title = { Text("Back up notes") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.toggleable(value = withOriginals, role = Role.Checkbox) { withOriginals = it }
                ) {
                    Checkbox(checked = withOriginals, onCheckedChange = null)
                    Text(
                        "Include originals (${Sizes.format(originalsBytes)})",
                        modifier = Modifier.padding(start = Spacing.sm)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    chooseBackup = false
                    backUp.launch(viewModel.suggestedBackupName())
                }) { Text("Back up") }
            },
            dismissButton = { TextButton(onClick = { chooseBackup = false }) { Text("Cancel") } }
        )
    }

    if (confirmErase) {
        EraseDialog(
            modelBytes = remember { viewModel.modelBytes },
            onErase = { models ->
                confirmErase = false
                viewModel.eraseAll(models)
            },
            onDismiss = { confirmErase = false }
        )
    }
}

@Composable
private fun EraseDialog(modelBytes: Long, onErase: (models: Boolean) -> Unit, onDismiss: () -> Unit) {
    var alsoModels by remember { mutableStateOf(false) }
    AppDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Erase everything?") },
        text = {
            Column {
                Text("All notes, chats and the search index will be deleted from this phone. This can't be undone. Back up your notes first if you may want them again.")
                if (modelBytes > 0) {
                    Spacer(Modifier.height(Spacing.md))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = alsoModels, role = Role.Checkbox, onValueChange = { alsoModels = it })
                    ) {
                        Checkbox(checked = alsoModels, onCheckedChange = null)
                        Spacer(Modifier.width(Spacing.sm))
                        Text("Also delete the AI models (${Sizes.format(modelBytes)})")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onErase(alsoModels) }) {
                Text("Erase", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
