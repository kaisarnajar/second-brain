package com.kaisarnajar.secondbrain.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * One set of timings for the whole app, so every movement feels related.
 * Compose scales them with the system animation speed, so "Remove animations" turns them off.
 */
object Motion {
    const val SHORT = 150
    const val MEDIUM = 260
    const val LONG = 380

    /** Things arriving: quick start, gentle landing. */
    val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Things leaving: gentle start, quick exit. */
    val Accelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Moving from one place to another on screen. */
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Switching tabs: the old screen fades out, the new one fades in and settles. */
    val tabEnter: EnterTransition =
        fadeIn(tween(MEDIUM, delayMillis = 60, easing = Decelerate)) +
            scaleIn(tween(MEDIUM, delayMillis = 60, easing = Decelerate), initialScale = 0.98f)
    val tabExit: ExitTransition = fadeOut(tween(SHORT, easing = Accelerate))

    /** Opening something on top: it slides in a little from the right. */
    val pushEnter: EnterTransition =
        slideInHorizontally(tween(LONG, easing = Decelerate)) { it / 5 } + fadeIn(tween(MEDIUM, easing = Decelerate))
    val pushExit: ExitTransition = fadeOut(tween(SHORT, easing = Accelerate))

    /** The dock rises in from the bottom and sinks away. */
    val dockEnter: EnterTransition =
        androidx.compose.animation.slideInVertically(tween(MEDIUM, easing = Decelerate)) { it } + fadeIn(tween(MEDIUM))
    val dockExit: ExitTransition =
        androidx.compose.animation.slideOutVertically(tween(SHORT, easing = Accelerate)) { it } + fadeOut(tween(SHORT))

    /** Going back: the top screen slides away to the right. */
    val popEnter: EnterTransition = fadeIn(tween(MEDIUM, easing = Decelerate))
    val popExit: ExitTransition =
        slideOutHorizontally(tween(MEDIUM, easing = Accelerate)) { it / 5 } + fadeOut(tween(MEDIUM, easing = Accelerate))
}

/** Shrinks a little while pressed, so taps feel physical. Pass the same source the clickable uses. */
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.97f): Modifier =
    composed {
        val isPressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) pressed else 1f,
            animationSpec = tween(Motion.SHORT, easing = Motion.Standard),
            label = "press"
        )
        graphicsLayer { scaleX = scale; scaleY = scale }
    }
