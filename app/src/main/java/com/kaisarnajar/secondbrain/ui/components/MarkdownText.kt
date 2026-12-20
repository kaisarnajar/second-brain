package com.kaisarnajar.secondbrain.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.em
import com.kaisarnajar.secondbrain.ui.theme.Mono
import com.kaisarnajar.secondbrain.util.Citations
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.util.Markdown
import com.kaisarnajar.secondbrain.ui.theme.Hairline

/**
 * Renders a note's Markdown as Compose text. With [onCitation], citations like [1] in an
 * answer are highlighted and tappable (only numbers in [citable]). With [onNoteLink], links
 * to other notes, `[[Title]]`, are tappable.
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    citable: Set<Int> = emptySet(),
    onCitation: ((Int) -> Unit)? = null,
    /** Style of paragraphs and list items; headings and code follow from it. */
    bodyStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    onNoteLink: ((String) -> Unit)? = null
) {
    val blocks = remember(markdown) { Markdown.parse(markdown) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val codeBackground = colors.surfaceVariant
    val cites = onCitation?.let { CitationStyle(citable, colors.primary, it) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Markdown.Block.Heading -> Text(
                    text = inline(block.text, colors.primary, codeBackground, cites, onNoteLink),
                    style = when (block.level) {
                        1 -> typography.headlineSmall
                        2 -> typography.titleLarge
                        else -> typography.titleLarge.copy(fontSize = bodyStyle.fontSize * 1.05f)
                    }.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(top = 6.dp)
                )
                is Markdown.Block.Paragraph -> Text(
                    text = inline(block.text, colors.primary, codeBackground, cites, onNoteLink),
                    style = bodyStyle
                )
                is Markdown.Block.ListItem -> Row {
                    Text(
                        block.marker,
                        style = bodyStyle,
                        color = colors.primary,
                        modifier = Modifier.widthIn(min = 24.dp)
                    )
                    Text(text = inline(block.text, colors.primary, codeBackground, cites, onNoteLink), style = bodyStyle)
                }
                is Markdown.Block.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(colors.primary.copy(alpha = 0.6f))
                    )
                    Text(
                        text = inline(block.text, colors.primary, codeBackground, cites, onNoteLink),
                        style = bodyStyle.copy(fontStyle = FontStyle.Italic),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                is Markdown.Block.Code -> Text(
                    text = block.code,
                    style = TextStyle(fontFamily = Mono, fontSize = typography.bodyMedium.fontSize, lineHeight = typography.bodyMedium.lineHeight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(codeBackground, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
                Markdown.Block.Rule -> HorizontalDivider(Modifier.padding(vertical = 4.dp))
                is Markdown.Block.Table -> MarkdownTable(
                    header = block.header.map { inline(it, colors.primary, codeBackground, cites, onNoteLink) },
                    rows = block.rows.map { row -> row.map { inline(it, colors.primary, codeBackground, cites, onNoteLink) } },
                    style = bodyStyle.copy(fontSize = typography.bodyMedium.fontSize, lineHeight = typography.bodyMedium.lineHeight)
                )
            }
        }
    }
}

/**
 * A table: columns as wide as their widest cell (up to a limit, then the text wraps), a bold
 * header over a hairline, and hairlines between rows. Wide tables scroll sideways.
 */
@Composable
private fun MarkdownTable(header: List<AnnotatedString>, rows: List<List<AnnotatedString>>, style: TextStyle) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val columns = header.size
    val all = listOf(header) + rows
    Box(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = "Table, ${rows.size} rows, $columns columns" }
    ) {
        androidx.compose.ui.layout.Layout(
            content = {
                all.forEachIndexed { r, row ->
                    row.forEach { cell ->
                        Text(
                            cell,
                            style = if (r == 0) style.copy(fontWeight = FontWeight.SemiBold) else style,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    // A rule under every row; heavier under the header.
                    HorizontalDivider(thickness = if (r == 0) 1.5.dp else Hairline, color = line)
                }
            }
        ) { measurables, constraints ->
            val maxCell = 240.dp.roundToPx()
            val stride = columns + 1
            // Widths: each column as wide as its widest cell, capped.
            val widths = IntArray(columns)
            all.indices.forEach { r ->
                (0 until columns).forEach { c ->
                    val w = measurables[r * stride + c].maxIntrinsicWidth(Int.MAX_VALUE).coerceAtMost(maxCell)
                    if (w > widths[c]) widths[c] = w
                }
            }
            val total = widths.sum()
            val placeables = all.indices.map { r ->
                (0 until columns).map { c ->
                    measurables[r * stride + c].measure(androidx.compose.ui.unit.Constraints.fixedWidth(widths[c]))
                }
            }
            val rules = all.indices.map { r -> measurables[r * stride + columns].measure(androidx.compose.ui.unit.Constraints.fixedWidth(total)) }
            val heights = placeables.map { row -> row.maxOf { it.height } }
            val height = heights.sum() + rules.sumOf { it.height }
            layout(total, height) {
                var y = 0
                placeables.forEachIndexed { r, row ->
                    var x = 0
                    row.forEachIndexed { c, p -> p.placeRelative(x, y); x += widths[c] }
                    y += heights[r]
                    rules[r].placeRelative(0, y)
                    y += rules[r].height
                }
            }
        }
    }
}

private class CitationStyle(val citable: Set<Int>, val color: Color, val onClick: (Int) -> Unit)

private fun inline(
    parts: List<Markdown.Inline>,
    linkColor: Color,
    codeBackground: Color,
    cites: CitationStyle? = null,
    onNoteLink: ((String) -> Unit)? = null
): AnnotatedString =
    buildAnnotatedString {
        parts.forEach { part ->
            val style = SpanStyle(
                fontWeight = if (part.bold) FontWeight.Bold else null,
                fontStyle = if (part.italic) FontStyle.Italic else null,
                fontFamily = if (part.code) Mono else null,
                background = if (part.code) codeBackground else Color.Unspecified
            )
            if (part.noteLink != null) {
                // A link to another note: the accent colour with a dotted feel of a thin underline.
                val linkStyle = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)
                if (onNoteLink != null) {
                    withLink(LinkAnnotation.Clickable("note:${part.noteLink}", TextLinkStyles(linkStyle)) { onNoteLink(part.noteLink) }) {
                        append(part.text)
                    }
                } else {
                    withStyle(linkStyle) { append(part.text) }
                }
            } else if (part.url != null) {
                withLink(
                    LinkAnnotation.Url(
                        part.url,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    )
                ) { append(part.text) }
            } else if (cites != null && !part.code) {
                Citations.split(part.text).forEach { segment ->
                    when (segment) {
                        is Citations.Segment.Text -> withStyle(style) { append(segment.text) }
                        is Citations.Segment.Cite -> appendCitation(segment, cites)
                    }
                }
            } else {
                withStyle(style) { append(part.text) }
            }
        }
    }

/** Each number becomes a small raised, bold, tappable mark: "[1, 2]" shows as "1,2". */
private fun AnnotatedString.Builder.appendCitation(cite: Citations.Segment.Cite, style: CitationStyle) {
    val known = cite.numbers.filter { it in style.citable }
    if (known.isEmpty()) return // The model cited a note it wasn't given: leave it out.
    // A narrow no-break space: keeps "1,850" and citation "1" from reading as "1,8501",
    // and keeps the citation on the same line as the word before it.
    append("\u202F")
    val mark = SpanStyle(
        color = style.color,
        fontWeight = FontWeight.Bold,
        fontSize = 0.8.em,
        baselineShift = BaselineShift(0.3f)
    )
    known.forEachIndexed { i, n ->
        if (i > 0) withStyle(mark) { append(",") }
        withLink(LinkAnnotation.Clickable("cite-$n", TextLinkStyles(mark)) { style.onClick(n) }) {
            append(n.toString())
        }
    }
}
