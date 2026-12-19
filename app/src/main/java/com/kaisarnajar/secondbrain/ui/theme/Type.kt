package com.kaisarnajar.secondbrain.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kaisarnajar.secondbrain.R

// Three variable fonts: Newsreader (serif) for titles and reading, Inter for the interface,
// JetBrains Mono for small facts about the AI. Each weight picks a point on the font's axes.

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, weight: FontWeight, opticalSize: Float? = null) = Font(
    resId = res,
    weight = weight,
    variationSettings = FontVariation.Settings(
        *listOfNotNull(
            FontVariation.weight(weight.weight),
            opticalSize?.let { FontVariation.Setting("opsz", it) }
        ).toTypedArray()
    )
)

private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** Newsreader drawn for large sizes: titles and headings. */
val SerifDisplay = FontFamily(weights.map { variable(R.font.newsreader, it, opticalSize = 36f) })

/** Newsreader drawn for reading sizes: note text. */
val SerifText = FontFamily(weights.map { variable(R.font.newsreader, it, opticalSize = 16f) })

val InterSans = FontFamily(weights.map { variable(R.font.inter, it) })

val Mono = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium).map { variable(R.font.jetbrains_mono, it) })

private fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp
)

val Typography = Typography(
    displayMedium = style(SerifDisplay, FontWeight.Medium, 44, 50, -0.5),
    displaySmall = style(SerifDisplay, FontWeight.Medium, 38, 44, -0.4),
    headlineLarge = style(SerifDisplay, FontWeight.Medium, 34, 40, -0.3),
    headlineMedium = style(SerifDisplay, FontWeight.Medium, 30, 36, -0.2),
    headlineSmall = style(SerifDisplay, FontWeight.Medium, 24, 30),
    titleLarge = style(SerifDisplay, FontWeight.Medium, 21, 27),
    titleMedium = style(InterSans, FontWeight.SemiBold, 16, 22),
    titleSmall = style(InterSans, FontWeight.SemiBold, 14, 20),
    bodyLarge = style(InterSans, FontWeight.Normal, 16, 24),
    bodyMedium = style(InterSans, FontWeight.Normal, 14, 21),
    bodySmall = style(InterSans, FontWeight.Normal, 12, 17),
    labelLarge = style(InterSans, FontWeight.SemiBold, 14, 20),
    labelMedium = style(InterSans, FontWeight.Medium, 12, 16, 0.1),
    labelSmall = style(InterSans, FontWeight.Medium, 11, 15, 0.2)
)

/** Styles outside Material's scale. */
object AppType {
    /** Note text when reading: serif, generous lines. */
    val reading = style(SerifText, FontWeight.Normal, 18, 29)

    /** Note titles in lists. */
    val listTitle = style(SerifDisplay, FontWeight.Medium, 20, 25)

    /** Small capitals above sections: "PINNED", "FROM YOUR NOTES". */
    val eyebrow = style(InterSans, FontWeight.SemiBold, 11, 14, 1.4)

    /** Facts about the AI: "GEMMA · ON DEVICE · 4.2 S", match scores. */
    val mono = style(Mono, FontWeight.Normal, 11, 15, 0.3)
}
