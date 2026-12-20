package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.kaisarnajar.secondbrain.ui.components.AppSheet
import com.kaisarnajar.secondbrain.ui.components.AppDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.ModelRole
import com.kaisarnajar.secondbrain.ai.download.DownloadState
import com.kaisarnajar.secondbrain.ui.components.SettingsDivider
import com.kaisarnajar.secondbrain.ui.components.SettingsGroup
import com.kaisarnajar.secondbrain.search.IndexStatus
import com.kaisarnajar.secondbrain.ui.components.SettingsRow
import com.kaisarnajar.secondbrain.ui.theme.AppType
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.Sizes
import com.kaisarnajar.secondbrain.viewmodel.ModelImportProgress
import com.kaisarnajar.secondbrain.viewmodel.ModelRow
import com.kaisarnajar.secondbrain.viewmodel.ModelsViewModel

internal fun indexLabel(status: IndexStatus): String = when {
    status.running && status.total > 0 -> "Preparing note ${status.done + 1} of ${status.total}"
    status.running -> "Getting ready…"
    status.allNotes == 0 -> "No notes yet"
    status.indexedNotes >= status.allNotes -> "All ${status.allNotes} notes ready"
    else -> "${status.indexedNotes} of ${status.allNotes} notes ready · the rest are next"
}

/** The "AI models" group in Settings: pick, download, import and delete models. */
@Composable
fun ModelsSection(viewModel: ModelsViewModel, onOpenModelSetup: (String) -> Unit) {
    val state by viewModel.state.collectAsState()
    val importing by viewModel.importProgress.collectAsState()
    val index by viewModel.indexStatus.collectAsState()
    var sheetFor by remember { mutableStateOf<ModelRow?>(null) }
    var confirmDelete by remember { mutableStateOf<ModelInfo?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        viewModel.importFiles(it)
    }
    val pickFiles = { picker.launch(arrayOf("*/*")) }

    SettingsGroup("AI models") {
        state.chat.forEachIndexed { i, row ->
            if (i > 0) SettingsDivider()
            ModelRowItem(row, Icons.Outlined.Psychology) { sheetFor = row }
        }
        state.embedding.forEach { row ->
            SettingsDivider()
            ModelRowItem(row, Icons.Outlined.ManageSearch) { sheetFor = row }
        }
        index?.takeIf { it.modelReady }?.let { status ->
            SettingsDivider()
            SettingsRow(
                icon = Icons.Outlined.TravelExplore,
                title = "Search index",
                description = indexLabel(status),
                trailing = {
                    TextButton(onClick = viewModel::rebuildIndex, enabled = !status.running) { Text("Rebuild") }
                },
                below = if (status.running) {
                    {
                        LinearProgressIndicator(
                            progress = { if (status.total == 0) 0f else status.done.toFloat() / status.total },
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)
                        )
                    }
                } else null
            )
        }
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.FileOpen,
            title = "Import model files",
            description = "For models you downloaded from Hugging Face yourself",
            onClick = pickFiles
        )
        SettingsDivider()
        SettingsRow(
            icon = Icons.Outlined.SdStorage,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Storage",
            description = "Models use ${Sizes.format(state.bytesUsed)} · originals kept with notes " +
                "${Sizes.format(state.originalsBytes)} · ${Sizes.format(state.freeBytes)} free on this phone"
        )
    }

    sheetFor?.let { shown ->
        // Read the latest row so the sheet updates while it's open.
        val row = (state.chat + state.embedding).first { it.model.id == shown.model.id }
        ModelSheet(
            row = row,
            onDismiss = { sheetFor = null },
            onUse = { viewModel.use(row.model); sheetFor = null },
            onDownload = { onOpenModelSetup(row.model.id); sheetFor = null },
            onImport = { pickFiles(); sheetFor = null },
            onDelete = { confirmDelete = row.model; sheetFor = null }
        )
    }

    confirmDelete?.let { model ->
        AppDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${model.name}?") },
            text = {
                Text(
                    if (model.gated) "Frees ${Sizes.format(model.sizeBytes)}. To use it again you'll need to import the files again."
                    else "Frees ${Sizes.format(model.sizeBytes)}. You can download it again any time."
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(model); confirmDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }

    importing?.let { ImportDialog(it) }
}

@Composable
private fun ModelRowItem(row: ModelRow, icon: ImageVector, onClick: () -> Unit) {
    SettingsRow(
        icon = icon,
        title = row.model.name,
        description = describe(row),
        onClick = onClick,
        trailing = { StatusChip(row) }
    )
}

private fun describe(row: ModelRow): String {
    val size = Sizes.format(row.model.sizeBytes)
    val download = row.download
    return when {
        download is DownloadState.Running ->
            "Downloading · ${Sizes.format(download.bytes)} of ${Sizes.format(download.total)}"
        download is DownloadState.Waiting || download is DownloadState.Starting -> "Download starting…"
        row.installed && row.model.role == ModelRole.EMBEDDING -> "Ready · $size · powers search"
        row.installed -> "Ready · $size"
        row.status.state == InstallState.PARTIAL ->
            "Paused · ${Sizes.format(row.status.bytesOnDisk)} of $size"
        row.model.gated -> "$size · needs a Hugging Face license, then import"
        !row.fitsInRam -> "$size · may be too big for this phone"
        row.recommended -> "$size · recommended for this phone"
        else -> size
    }
}

@Composable
private fun StatusChip(row: ModelRow) {
    val (text, container, content) = when {
        row.inUse -> Triple("In use", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
        row.installed -> Triple("Ready", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        row.download is DownloadState.Running -> Triple(
            "${((row.download as DownloadState.Running).fraction * 100).toInt()}%",
            MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.primary
        )
        row.model.gated -> Triple("Import", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
        else -> Triple("Get", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
        text.uppercase(),
        style = AppType.mono,
        color = content,
        modifier = Modifier
            .background(container, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelSheet(
    row: ModelRow,
    onDismiss: () -> Unit,
    onUse: () -> Unit,
    onDownload: () -> Unit,
    onImport: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val model = row.model
    AppSheet(onDismiss) {
        // Scrolls when very large text makes it taller than the screen.
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Spacing.lg)) {
            Column(Modifier.padding(horizontal = Spacing.screen)) {
                Text(model.name, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Spacing.xs))
                Text(model.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.md))
            }
            if (row.installed && model.role == ModelRole.CHAT && !row.inUse) {
                SheetAction(Icons.Outlined.CheckCircle, "Use for answers", onClick = onUse)
            }
            if (!row.installed && !model.gated) {
                SheetAction(
                    Icons.Outlined.Download,
                    if (row.status.state == InstallState.PARTIAL) "Resume download" else "Download · ${Sizes.format(model.sizeBytes)}",
                    onClick = onDownload
                )
            }
            if (!row.installed && model.gated) {
                SheetAction(Icons.Outlined.FileOpen, "Import downloaded files", onClick = onImport)
            }
            SheetAction(Icons.AutoMirrored.Outlined.OpenInNew, "View on Hugging Face") {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(model.pageUrl)))
                onDismiss()
            }
            if (row.status.state != InstallState.MISSING) {
                SheetAction(Icons.Outlined.Delete, "Delete from this phone", MaterialTheme.colorScheme.error, onDelete)
            }
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint) },
        leadingContent = { Icon(icon, contentDescription = null, tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.sm)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun ImportDialog(progress: ModelImportProgress) {
    AppDialog(
        onDismissRequest = {},
        confirmButton = {},
        title = { Text(if (progress.checking) "Checking ${progress.name}" else "Importing ${progress.name}") },
        text = {
            Column {
                if (progress.checking) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
                } else {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {}
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (progress.checking) "Making sure the file is complete…" else "${(progress.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(Spacing.sm))
                }
            }
        }
    )
}
