package com.kaisarnajar.secondbrain.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kaisarnajar.secondbrain.ui.components.SettingsDivider
import com.kaisarnajar.secondbrain.ui.components.SettingsGroup
import com.kaisarnajar.secondbrain.ui.components.SettingsRow
import com.kaisarnajar.secondbrain.viewmodel.DataViewModel

/** "Your data" in Settings: back up and restore notes. */
@Composable
fun DataSection(viewModel: DataViewModel) {
    val busy by viewModel.busy.collectAsState()
    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(viewModel::backUp)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::restore)
    }

    SettingsGroup("Your data") {
        SettingsRow(
            icon = Icons.Outlined.Archive,
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Back up notes",
            description = "Save all notes as Markdown files in one ZIP, wherever you choose",
            onClick = { if (!busy) backUp.launch(viewModel.suggestedBackupName()) }
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.Unarchive,
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Restore from backup",
            description = "Add notes from a Second Brain backup. Notes you already have are skipped.",
            onClick = { if (!busy) restore.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
        )
    }
}
