package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.ui.theme.Spacing

/** Actions for one note, shown when its card is long-pressed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteActionsSheet(
    note: NoteEntity,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onMove: (() -> Unit)? = null
) {
    AppSheet(onDismiss) {
        // Scrolls when very large text makes it taller than the screen.
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Spacing.lg)) {
            Text(
                note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm)
            )
            RowDivider(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm))
            SheetAction(Icons.Outlined.PushPin, if (note.pinned) "Unpin" else "Pin to top") { onDismiss(); onTogglePin() }
            SheetAction(Icons.Outlined.Edit, "Edit") { onDismiss(); onEdit() }
            onMove?.let { move -> SheetAction(Icons.AutoMirrored.Outlined.DriveFileMove, "Move to folder") { onDismiss(); move() } }
            SheetAction(Icons.Outlined.Share, "Share") { onDismiss(); onShare() }
            SheetAction(Icons.Outlined.Delete, "Delete", MaterialTheme.colorScheme.error) { onDismiss(); onDelete() }
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    val tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color
    ListItem(
        headlineContent = { Text(label, color = tint) },
        leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.sm)
    )
}
