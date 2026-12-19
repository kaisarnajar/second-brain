package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.theme.Spacing

/** Small uppercase label that starts a group of items, with an optional icon and count. */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null
) {
    Row(
        // Read as one heading, "Pinned, 2", not as "PINNED" and a loose number; TalkBack can jump between headings.
        modifier = modifier
            .padding(top = Spacing.md, bottom = Spacing.sm)
            .clearAndSetSemantics {
                heading()
                contentDescription = if (count != null) "$text, $count" else text
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp).padding(end = 2.dp)
            )
            Text(" ", style = MaterialTheme.typography.labelMedium)
        }
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (count != null) {
            Text(
                "  $count",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}
