package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.theme.Spacing

/** A titled group of settings rows, ruled like a notebook page. */
@Composable
fun SettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.padding(bottom = Spacing.xl)) {
        SectionHeader(title)
        Column(content = content)
        RowDivider()
    }
}

/** One settings row: tinted icon, title, optional description, optional trailing control. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    /** On or off, for a row with a switch. The whole row is the switch, so TalkBack reads its title with it. */
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    below: @Composable (ColumnScope.() -> Unit)? = null
) {
    val rowAction = when {
        checked != null && onCheckedChange != null ->
            Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Column(
        modifier
            .fillMaxWidth()
            .then(rowAction)
            .padding(horizontal = Spacing.xs, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (description != null) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (checked != null) {
                Spacer(Modifier.width(Spacing.sm))
                // Not a control of its own: the row above handles taps and TalkBack.
                Switch(checked = checked, onCheckedChange = null)
            } else if (trailing != null) {
                Spacer(Modifier.width(Spacing.sm))
                trailing()
            }
        }
        if (below != null) {
            Column(Modifier.padding(start = 38.dp, top = Spacing.md), content = below)
        }
    }
}

@Composable
fun SettingsDivider() {
    RowDivider(Modifier.padding(start = 42.dp))
}
