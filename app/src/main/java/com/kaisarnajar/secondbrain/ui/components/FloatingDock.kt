package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.theme.Motion
import com.kaisarnajar.secondbrain.ui.theme.pressScale

/** One destination in the dock. */
data class DockItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/** Height the dock covers at the bottom of the screen, above the system navigation bar. */
val DockHeight = 88.dp

/** How much room screens leave at the bottom so the dock never covers their content. Zero when there is no dock. */
val LocalDockInset = compositionLocalOf<Dp> { 0.dp }

/**
 * Floating dock: the tabs in an ink pill, and a round + for a new note beside it.
 * The selected tab shows its name; the others show only their icon.
 */
@Composable
fun FloatingDock(
    items: List<DockItem>,
    selectedRoute: String?,
    onSelect: (DockItem) -> Unit,
    onNewNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkTheme()
    val dockColor = if (dark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.inverseSurface
    val onDock = if (dark) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.inverseOnSurface

    Row(
        modifier = modifier.padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = dockColor,
            contentColor = onDock,
            shape = CircleShape,
            shadowElevation = 10.dp,
            modifier = Modifier.height(60.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    DockTab(item, item.route == selectedRoute, onDock) { onSelect(item) }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick = onNewNote,
            interactionSource = interaction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(60.dp)
                .pressScale(interaction, 0.92f)
                .shadow(10.dp, CircleShape, clip = false)
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "New note",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun DockTab(item: DockItem, selected: Boolean, onDock: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        tween(Motion.MEDIUM, easing = Motion.Standard),
        label = "tab"
    )
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else onDock.copy(alpha = 0.72f)
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(background)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple()
            )
            .pressScale(interaction, 0.94f)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (selected) item.selectedIcon else item.icon,
            contentDescription = if (selected) null else item.label,
            tint = content,
            modifier = Modifier.size(22.dp)
        )
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(tween(Motion.MEDIUM, easing = Motion.Decelerate)) + fadeIn(tween(Motion.MEDIUM)),
            exit = shrinkHorizontally(tween(Motion.SHORT, easing = Motion.Accelerate)) + fadeOut(tween(Motion.SHORT))
        ) {
            Text(
                item.label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
