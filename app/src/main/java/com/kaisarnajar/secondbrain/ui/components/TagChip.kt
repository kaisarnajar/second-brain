package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.theme.TagTints

/** Small read-only "#tag" pill, tinted so each tag is easy to spot. */
@Composable
fun TagChip(tag: String, modifier: Modifier = Modifier) {
    Text(
        text = "#$tag",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .background(TagTints.of(tag, isDarkTheme()), CircleShape)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}
