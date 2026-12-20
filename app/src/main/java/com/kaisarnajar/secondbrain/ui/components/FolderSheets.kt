package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.data.local.FolderNames
import com.kaisarnajar.secondbrain.data.local.FolderWithCount
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Choose which notes the home screen shows: all of them, those in no folder, or one folder.
 * Folders are made, renamed and deleted here too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersSheet(
    folders: List<FolderWithCount>,
    totalCount: Int,
    looseCount: Int,
    selected: Long,
    onSelect: (Long) -> Unit,
    onCreate: suspend (String) -> Result<Long>,
    onRename: suspend (Long, String) -> Result<Unit>,
    onDelete: (FolderWithCount) -> Unit,
    onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<FolderWithCount?>(null) }
    var deleting by remember { mutableStateOf<FolderWithCount?>(null) }

    AppSheet(onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Spacing.lg)) {
            SheetTitle("Folders")
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    FolderRow(Icons.Outlined.Inventory2, "All notes", totalCount, selected == NoteDao.FOLDER_ANY) {
                        onSelect(NoteDao.FOLDER_ANY); onDismiss()
                    }
                }
                items(folders, key = { it.id }) { folder ->
                    FolderRow(
                        Icons.Outlined.Folder, folder.name, folder.count, selected == folder.id,
                        menu = {
                            FolderMenu(
                                name = folder.name,
                                onRename = { renaming = folder },
                                onDelete = { deleting = folder }
                            )
                        }
                    ) { onSelect(folder.id); onDismiss() }
                }
                if (folders.isNotEmpty()) {
                    item {
                        FolderRow(Icons.Outlined.FolderOff, "Not in a folder", looseCount, selected == NoteDao.FOLDER_NONE) {
                            onSelect(NoteDao.FOLDER_NONE); onDismiss()
                        }
                    }
                }
            }
            RowDivider(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm))
            SheetButtonRow(Icons.Outlined.CreateNewFolder, "New folder") { creating = true }
        }
    }

    if (creating) {
        FolderNameDialog(
            title = "New folder",
            confirmLabel = "Create",
            onConfirm = { name -> onCreate(name).map { id -> onSelect(id); onDismiss() } },
            onDismiss = { creating = false }
        )
    }
    renaming?.let { folder ->
        FolderNameDialog(
            title = "Rename folder",
            confirmLabel = "Rename",
            initial = folder.name,
            onConfirm = { name -> onRename(folder.id, name) },
            onDismiss = { renaming = null }
        )
    }
    deleting?.let { folder ->
        AppDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete “${folder.name}”?") },
            text = {
                Text(
                    when (folder.count) {
                        0 -> "The folder is empty."
                        1 -> "Its note stays, in no folder."
                        else -> "Its ${folder.count} notes stay, in no folder."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { onDelete(folder); deleting = null }) {
                    Text("Delete folder", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

/** Pick the folder a note goes in, or none; a new folder can be made on the way. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToFolderSheet(
    noteTitle: String,
    folders: List<FolderWithCount>,
    current: Long?,
    onMove: (Long?) -> Unit,
    onCreate: suspend (String) -> Result<Long>,
    onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    AppSheet(onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Spacing.lg)) {
            SheetTitle("Move “${noteTitle.ifBlank { "Untitled" }}”")
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                items(folders, key = { it.id }) { folder ->
                    FolderRow(Icons.Outlined.Folder, folder.name, null, current == folder.id) {
                        onMove(folder.id); onDismiss()
                    }
                }
                item {
                    FolderRow(Icons.Outlined.FolderOff, "No folder", null, current == null) {
                        onMove(null); onDismiss()
                    }
                }
            }
            RowDivider(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm))
            SheetButtonRow(Icons.Outlined.CreateNewFolder, "New folder") { creating = true }
        }
    }
    if (creating) {
        FolderNameDialog(
            title = "New folder",
            confirmLabel = "Create and move",
            onConfirm = { name -> onCreate(name).map { id -> onMove(id); onDismiss() } },
            onDismiss = { creating = false }
        )
    }
}

/** Asks for a folder name; shows why it can't be used, if it can't. */
@Composable
fun FolderNameDialog(
    title: String,
    confirmLabel: String,
    initial: String = "",
    onConfirm: suspend (String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val submit: () -> Unit = {
        scope.launch {
            onConfirm(name)
                .onSuccess { onDismiss() }
                .onFailure { error = it.message }
        }
    }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(FolderNames.MAX); error = null },
                label = { Text("Name") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.focusRequester(focus)
            )
        },
        confirmButton = { TextButton(onClick = submit, enabled = name.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm)
    )
}

@Composable
internal fun FolderRow(
    icon: ImageVector,
    name: String,
    count: Int?,
    selected: Boolean,
    menu: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    ListItem(
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
        supportingContent = count?.let { { AiLabel(if (it == 1) "1 note" else "$it notes") } },
        trailingContent = {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                menu?.invoke()
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.sm)
    )
}

@Composable
private fun FolderMenu(name: String, onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Options for $name")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                onClick = { open = false; onRename() }
            )
            DropdownMenuItem(
                text = { Text("Delete folder", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; onDelete() }
            )
        }
    }
}

@Composable
private fun SheetButtonRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, color = MaterialTheme.colorScheme.primary) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.sm)
    )
}
