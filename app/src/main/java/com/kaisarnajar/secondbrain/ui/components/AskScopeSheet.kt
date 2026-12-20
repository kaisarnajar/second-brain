package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ask.AskScope
import com.kaisarnajar.secondbrain.data.local.FolderWithCount
import com.kaisarnajar.secondbrain.ui.theme.Spacing

private fun AskScope.icon(): ImageVector = when (this) {
    AskScope.All -> Icons.Outlined.Inventory2
    is AskScope.Note -> Icons.Outlined.Description
    is AskScope.Tag -> Icons.Outlined.Tag
    is AskScope.Folder -> Icons.Outlined.Folder
}

/** "ASKING  [All notes ▾]" above the question box; a narrower choice can be cleared with ×. */
@Composable
fun AskScopeBar(scope: AskScope, onChoose: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AiLabel("Asking")
        Spacer(Modifier.width(Spacing.sm))
        FilterChip(
            selected = scope != AskScope.All,
            onClick = onChoose,
            label = {
                Text(scope.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            },
            leadingIcon = { Icon(scope.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.weight(1f, fill = false)
        )
        if (scope != AskScope.All) {
            IconButton(onClick = onClear) {
                Icon(Icons.Outlined.Close, contentDescription = "Ask all notes")
            }
        }
    }
}

/** Choose which notes Ask answers from: all, a folder, or a tag. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AskScopeSheet(
    current: AskScope,
    folders: List<FolderWithCount>,
    tags: List<String>,
    onChoose: (AskScope) -> Unit,
    onDismiss: () -> Unit
) {
    val choose = { scope: AskScope -> onChoose(scope); onDismiss() }
    AppSheet(onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Spacing.lg)) {
            SheetTitle("Answer from")
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                item { FolderRow(Icons.Outlined.Inventory2, "All notes", null, current == AskScope.All) { choose(AskScope.All) } }
                if (current is AskScope.Note) {
                    item { FolderRow(Icons.Outlined.Description, current.label, null, true) { onDismiss() } }
                }
                if (folders.isNotEmpty()) {
                    item { SectionHeader("Folders", Modifier.padding(horizontal = Spacing.xl)) }
                    items(folders, key = { "f${it.id}" }) { folder ->
                        val scope = AskScope.Folder(folder.id, folder.name)
                        FolderRow(Icons.Outlined.Folder, folder.name, folder.count, current == scope) { choose(scope) }
                    }
                }
                if (tags.isNotEmpty()) {
                    item { SectionHeader("Tags", Modifier.padding(horizontal = Spacing.xl)) }
                    items(tags, key = { "t$it" }) { tag ->
                        val scope = AskScope.Tag(tag)
                        FolderRow(Icons.Outlined.Tag, "#$tag", null, current == scope) { choose(scope) }
                    }
                }
            }
        }
    }
}
