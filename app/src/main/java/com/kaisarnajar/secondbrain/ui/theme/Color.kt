package com.kaisarnajar.secondbrain.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Second Brain palette: a calm violet "ink" on warm paper, with teal and coral accents.

private val Violet10 = Color(0xFF1B0F5E)
private val Violet20 = Color(0xFF2E1F8F)
private val Violet30 = Color(0xFF4433B8)
private val Violet40 = Color(0xFF5B4BDB)
private val Violet80 = Color(0xFFC4BBFF)
private val Violet90 = Color(0xFFE6E1FF)

private val Teal30 = Color(0xFF0F5A4E)
private val Teal40 = Color(0xFF2B7A6B)
private val Teal80 = Color(0xFF8FD5C3)
private val Teal90 = Color(0xFFC8F0E4)

private val Coral30 = Color(0xFF8A3419)
private val Coral40 = Color(0xFFC0532D)
private val Coral80 = Color(0xFFFFB59A)
private val Coral90 = Color(0xFFFFDBCE)

private val Red40 = Color(0xFFBA1A1A)
private val Red80 = Color(0xFFFFB4AB)

val LightColors = lightColorScheme(
    primary = Violet40,
    onPrimary = Color.White,
    primaryContainer = Violet90,
    onPrimaryContainer = Violet10,
    secondary = Teal40,
    onSecondary = Color.White,
    secondaryContainer = Teal90,
    onSecondaryContainer = Color(0xFF00201A),
    tertiary = Coral40,
    onTertiary = Color.White,
    tertiaryContainer = Coral90,
    onTertiaryContainer = Color(0xFF3A0B00),
    error = Red40,
    background = Color(0xFFFBF8F4),
    onBackground = Color(0xFF1C1A22),
    surface = Color(0xFFFBF8F4),
    onSurface = Color(0xFF1C1A22),
    surfaceVariant = Color(0xFFECE6EE),
    onSurfaceVariant = Color(0xFF5E5A66),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF4F0EB),
    surfaceContainerHigh = Color(0xFFEEE9E3),
    surfaceContainerHighest = Color(0xFFE8E2DC),
    outline = Color(0xFF8F8A96),
    outlineVariant = Color(0xFFE3DDD6),
    inverseSurface = Color(0xFF312F37),
    inverseOnSurface = Color(0xFFF4EFF4),
    inversePrimary = Violet80
)

val DarkColors = darkColorScheme(
    primary = Violet80,
    onPrimary = Violet20,
    primaryContainer = Violet30,
    onPrimaryContainer = Violet90,
    secondary = Teal80,
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Teal30,
    onSecondaryContainer = Teal90,
    tertiary = Coral80,
    onTertiary = Color(0xFF5A1A04),
    tertiaryContainer = Coral30,
    onTertiaryContainer = Coral90,
    error = Red80,
    background = Color(0xFF121117),
    onBackground = Color(0xFFE7E3EC),
    surface = Color(0xFF121117),
    onSurface = Color(0xFFE7E3EC),
    surfaceVariant = Color(0xFF2A2732),
    onSurfaceVariant = Color(0xFFC9C3D1),
    surfaceContainerLowest = Color(0xFF0D0C11),
    surfaceContainerLow = Color(0xFF1A1820),
    surfaceContainer = Color(0xFF1F1D25),
    surfaceContainerHigh = Color(0xFF29272F),
    surfaceContainerHighest = Color(0xFF34323A),
    outline = Color(0xFF938E9C),
    outlineVariant = Color(0xFF3A3742),
    inverseSurface = Color(0xFFE7E3EC),
    inverseOnSurface = Color(0xFF312F37),
    inversePrimary = Violet40
)
