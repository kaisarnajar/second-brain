package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.foundation.shape.CircleShape
import com.kaisarnajar.secondbrain.ui.theme.TagTints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.data.local.NoteTags

/**
 * Shows a note's tags. When [editable], each tag can be removed and new ones typed in
 * (a comma or the keyboard's Done key adds the tag).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditor(
    tags: List<String>,
    editable: Boolean,
    onTagsChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember { mutableStateOf("") }

    fun commit(text: String) {
        val tag = NoteTags.normalize(text)
        if (tag.isNotEmpty() && tag !in tags) onTagsChange(tags + tag)
        input = ""
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        tags.forEach { tag ->
            if (editable) {
                InputChip(
                    selected = false,
                    onClick = { onTagsChange(tags - tag) },
                    label = { Text("#$tag") },
                    trailingIcon = {
                        Icon(Icons.Default.Close, contentDescription = "Remove tag $tag", modifier = Modifier.size(16.dp))
                    },
                    shape = CircleShape,
                    border = null,
                    colors = InputChipDefaults.inputChipColors(
                        containerColor = TagTints.of(tag, isDarkTheme()),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            } else {
                AssistChip(
                    onClick = {},
                    label = { Text("#$tag") },
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        }
        if (editable) {
            TextField(
                value = input,
                onValueChange = { value ->
                    if (value.endsWith(",")) commit(value.dropLast(1)) else input = value
                },
                placeholder = { Text("Add tag", color = MaterialTheme.colorScheme.outline) },
                leadingIcon = { Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit(input) }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.widthIn(min = 140.dp, max = 220.dp)
            )
        }
    }
}
