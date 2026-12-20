package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.tagList
import com.kaisarnajar.secondbrain.ui.theme.AppType
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.DateLabels
import com.kaisarnajar.secondbrain.util.Markdown

/**
 * A note in the list, like a line in a notebook: date, serif title, two lines of preview, tags.
 * [score] shows how close the note is to a search by meaning, from 0 to 1; [folder] names the
 * folder it's in, when the list mixes folders.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NoteRow(
    note: NoteEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    score: Float? = null,
    folder: String? = null
) {
    val preview = remember(note.content) { Markdown.toPlainText(note.content) }
    val tags = note.tagList
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
                onClickLabel = "Open note",
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) "More actions" else null
            )
    ) {
        Column(Modifier.padding(horizontal = Spacing.xs, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val date = remember(note.timestamp) { DateLabels.relative(note.timestamp) }
                AiLabel(if (folder != null) "$date · $folder" else date, maxLines = 1)
                if (note.pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                when {
                    score != null -> AiLabel(
                        "match %.2f".format(score),
                        color = MaterialTheme.colorScheme.primary
                    )
                    note.source.isNotBlank() -> Text(
                        note.source,
                        style = AppType.mono,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = Spacing.md)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = note.title.ifBlank { "Untitled" },
                style = AppType.listTitle.copy(hyphens = Hyphens.Auto),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (preview.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.Auto),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.md))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxLines = 1
                ) {
                    tags.take(4).forEach { TagChip(it) }
                }
            }
        }
        RowDivider()
    }
}

/** White cards on light paper; slightly raised cards in dark mode. */
@Composable
fun cardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() < 0.5f) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
}
