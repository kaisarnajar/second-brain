package com.kaisarnajar.secondbrain.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Second Brain "Paper & Ink": warm paper, near-black ink, one forest-green accent.
// Ink (secondary) is for the strongest actions; green (primary) marks what's active or from the AI.

private val Forest = Color(0xFF2E5E4E)
private val ForestSoft = Color(0xFFDCE8E1)
private val ForestDeep = Color(0xFF0F2A21)
private val Mint = Color(0xFF8CC2AC)
private val MintDeep = Color(0xFF24463A)
private val MintPale = Color(0xFFCDE8DB)

private val Ink = Color(0xFF1D1B16)
private val InkSoft = Color(0xFF2A2721)
private val Paper = Color(0xFFF7F3EB)
private val PaperBright = Color(0xFFFFFDF8)
private val Night = Color(0xFF16150F)
private val NightInk = Color(0xFFEEE8DC)

private val Sienna = Color(0xFF9A5B2E)
private val SiennaSoft = Color(0xFFF5E3D3)
private val Apricot = Color(0xFFE0A574)
private val ApricotDeep = Color(0xFF4A3020)

val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = ForestSoft,
    onPrimaryContainer = ForestDeep,
    secondary = Ink,
    onSecondary = Paper,
    secondaryContainer = Color(0xFFE9E3D6),
    onSecondaryContainer = Ink,
    tertiary = Sienna,
    onTertiary = Color.White,
    tertiaryContainer = SiennaSoft,
    onTertiaryContainer = Color(0xFF3A1C06),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAE4D8),
    onSurfaceVariant = Color(0xFF5E584D),
    surfaceContainerLowest = PaperBright,
    surfaceContainerLow = Color(0xFFFBF8F2),
    surfaceContainer = Color(0xFFF1ECE2),
    surfaceContainerHigh = Color(0xFFEAE4D8),
    surfaceContainerHighest = Color(0xFFE2DBCD),
    outline = Color(0xFF8A8375),
    outlineVariant = Color(0xFFDDD5C5),
    inverseSurface = InkSoft,
    inverseOnSurface = Paper,
    inversePrimary = Mint,
    scrim = Color.Black
)

val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = ForestDeep,
    primaryContainer = MintDeep,
    onPrimaryContainer = MintPale,
    secondary = NightInk,
    onSecondary = Night,
    secondaryContainer = Color(0xFF34312A),
    onSecondaryContainer = NightInk,
    tertiary = Apricot,
    onTertiary = Color(0xFF2E1605),
    tertiaryContainer = ApricotDeep,
    onTertiaryContainer = Color(0xFFFBDCC4),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Night,
    onBackground = NightInk,
    surface = Night,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF2A2821),
    onSurfaceVariant = Color(0xFFB5AE9F),
    surfaceContainerLowest = Color(0xFF100F0B),
    surfaceContainerLow = Color(0xFF1C1B16),
    surfaceContainer = Color(0xFF211F19),
    surfaceContainerHigh = Color(0xFF2A2821),
    surfaceContainerHighest = Color(0xFF34312A),
    outline = Color(0xFF8F887B),
    outlineVariant = Color(0xFF2E2B24),
    inverseSurface = NightInk,
    inverseOnSurface = Night,
    inversePrimary = Forest,
    scrim = Color.Black
)

/** Soft tints that tell tags apart at a glance. The same tag always gets the same tint. */
object TagTints {
    private val light = listOf(
        Color(0xFFF3E3B5), Color(0xFFD9E5F7), Color(0xFFD6EBDF),
        Color(0xFFE7DEF6), Color(0xFFF6DCD2), Color(0xFFDDE9E9)
    )
    private val dark = listOf(
        Color(0xFF3A321E), Color(0xFF1F2B45), Color(0xFF1C3329),
        Color(0xFF2A2440), Color(0xFF3D2620), Color(0xFF1E3333)
    )

    fun of(tag: String, darkTheme: Boolean): Color {
        val palette = if (darkTheme) dark else light
        return palette[Math.floorMod(tag.lowercase().hashCode(), palette.size)]
    }
}
