package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.util.Markdown

/** Renders a note's Markdown as Compose text. */
@Composable
fun MarkdownText(markdown: String, modifier: Modifier = Modifier) {
    val blocks = remember(markdown) { Markdown.parse(markdown) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val codeBackground = colors.surfaceVariant

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Markdown.Block.Heading -> Text(
                    text = inline(block.text, colors.primary, codeBackground),
                    style = when (block.level) {
                        1 -> typography.headlineSmall
                        2 -> typography.titleLarge
                        else -> typography.titleMedium
                    }.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 4.dp)
                )
                is Markdown.Block.Paragraph -> Text(
                    text = inline(block.text, colors.primary, codeBackground),
                    style = typography.bodyLarge
                )
                is Markdown.Block.ListItem -> Row {
                    Text(
                        block.marker,
                        style = typography.bodyLarge,
                        color = colors.primary,
                        modifier = Modifier.widthIn(min = 24.dp)
                    )
                    Text(text = inline(block.text, colors.primary, codeBackground), style = typography.bodyLarge)
                }
                is Markdown.Block.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(colors.primary.copy(alpha = 0.6f))
                    )
                    Text(
                        text = inline(block.text, colors.primary, codeBackground),
                        style = typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                is Markdown.Block.Code -> Text(
                    text = block.code,
                    style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = typography.bodyMedium.fontSize),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(codeBackground, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
                Markdown.Block.Rule -> HorizontalDivider(Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

private fun inline(parts: List<Markdown.Inline>, linkColor: Color, codeBackground: Color): AnnotatedString =
    buildAnnotatedString {
        parts.forEach { part ->
            val style = SpanStyle(
                fontWeight = if (part.bold) FontWeight.Bold else null,
                fontStyle = if (part.italic) FontStyle.Italic else null,
                fontFamily = if (part.code) FontFamily.Monospace else null,
                background = if (part.code) codeBackground else Color.Unspecified
            )
            if (part.url != null) {
                withLink(
                    LinkAnnotation.Url(
                        part.url,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    )
                ) { append(part.text) }
            } else {
                withStyle(style) { append(part.text) }
            }
        }
    }
