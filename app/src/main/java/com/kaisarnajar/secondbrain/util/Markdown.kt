package com.kaisarnajar.secondbrain.util

/**
 * A small Markdown parser for showing notes: headings, bullet and numbered lists,
 * quotes, code blocks, horizontal rules and paragraphs, plus inline bold, italic,
 * code and links. Anything it does not recognise is kept as plain text.
 */
object Markdown {

    sealed interface Block {
        data class Heading(val level: Int, val text: List<Inline>) : Block
        data class Paragraph(val text: List<Inline>) : Block
        data class ListItem(val marker: String, val text: List<Inline>) : Block
        data class Quote(val text: List<Inline>) : Block
        data class Code(val code: String) : Block
        data object Rule : Block
        /** A pipe table: a header row, then the rows; every row has as many cells as the header. */
        data class Table(val header: List<List<Inline>>, val rows: List<List<List<Inline>>>) : Block
    }

    data class Inline(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val url: String? = null,
        /** For a link to another note, `[[Title]]`: the title. */
        val noteLink: String? = null
    )

    private val heading = Regex("^(#{1,6})\\s+(.*)$")
    private val bullet = Regex("^\\s*[-*+]\\s+(.*)$")
    private val numbered = Regex("^\\s*(\\d+)[.)]\\s+(.*)$")
    private val quote = Regex("^>\\s?(.*)$")
    private val rule = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
    /** The line under a table's header: `|---|:---:|`. */
    private val tableDivider = Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)*\\|?\\s*$")

    private fun isTableRow(line: String) = line.trimStart().startsWith("|")

    /** The cells of `| a | b |`, without the outer pipes. `\|` is a pipe inside a cell. */
    fun cells(line: String): List<String> {
        val t = line.trim().removePrefix("|").let { if (it.endsWith("|") && !it.endsWith("\\|")) it.dropLast(1) else it }
        return t.split(Regex("(?<!\\\\)\\|")).map { it.trim().replace("\\|", "|") }
    }

    fun parse(markdown: String): List<Block> {
        val blocks = mutableListOf<Block>()
        val paragraph = mutableListOf<String>()
        fun flush() {
            if (paragraph.isNotEmpty()) {
                blocks += Block.Paragraph(parseInline(paragraph.joinToString("\n")))
                paragraph.clear()
            }
        }

        val lines = markdown.replace("\r\n", "\n").lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.trimStart().startsWith("```") -> {
                    flush()
                    val code = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        code += lines[i]
                        i++
                    }
                    blocks += Block.Code(code.joinToString("\n"))
                }
                line.isBlank() -> flush()
                isTableRow(line) && i + 1 < lines.size && tableDivider.matches(lines[i + 1]) -> {
                    flush()
                    val header = cells(line)
                    val rows = mutableListOf<List<List<Inline>>>()
                    i += 2
                    while (i < lines.size && isTableRow(lines[i])) {
                        val row = cells(lines[i])
                        rows += header.indices.map { parseInline(row.getOrElse(it) { "" }) }
                        i++
                    }
                    blocks += Block.Table(header.map { parseInline(it) }, rows)
                    continue
                }
                rule.matches(line) -> { flush(); blocks += Block.Rule }
                heading.matches(line) -> {
                    flush()
                    val (hashes, text) = heading.find(line)!!.destructured
                    blocks += Block.Heading(hashes.length, parseInline(text))
                }
                bullet.matches(line) -> {
                    flush()
                    blocks += Block.ListItem("•", parseInline(bullet.find(line)!!.groupValues[1]))
                }
                numbered.matches(line) -> {
                    flush()
                    val (number, text) = numbered.find(line)!!.destructured
                    blocks += Block.ListItem("$number.", parseInline(text))
                }
                quote.matches(line) -> {
                    flush()
                    blocks += Block.Quote(parseInline(quote.find(line)!!.groupValues[1]))
                }
                else -> paragraph += line
            }
            i++
        }
        flush()
        return blocks
    }

    // Order matters: code first (no formatting inside), then links, bold, italic.
    private val inlineToken = Regex(
        "`([^`]+)`" +                       // 1 code
            "|\\[([^\\]]+)]\\(([^)\\s]+)\\)" + // 2,3 link
            "|\\*\\*(.+?)\\*\\*" +             // 4 bold
            "|__(.+?)__" +                     // 5 bold
            "|\\*([^*\\s][^*]*?)\\*" +         // 6 italic
            "|(?<![\\w])_([^_\\s][^_]*?)_(?![\\w])" + // 7 italic
            "|\\[\\[([^\\[\\]\\n]{1,120})]]"            // 8 link to a note
    )

    fun parseInline(text: String): List<Inline> {
        val out = mutableListOf<Inline>()
        var last = 0
        for (m in inlineToken.findAll(text)) {
            if (m.range.first > last) out += Inline(text.substring(last, m.range.first))
            val g = m.groupValues
            out += when {
                g[1].isNotEmpty() -> Inline(g[1], code = true)
                g[2].isNotEmpty() -> Inline(g[2], url = g[3])
                g[4].isNotEmpty() -> Inline(g[4], bold = true)
                g[5].isNotEmpty() -> Inline(g[5], bold = true)
                g[6].isNotEmpty() -> Inline(g[6], italic = true)
                g[7].isNotEmpty() -> Inline(g[7], italic = true)
                else -> Inline(g[8].trim(), noteLink = g[8].trim())
            }
            last = m.range.last + 1
        }
        if (last < text.length) out += Inline(text.substring(last))
        return out
    }

    /** Note text with Markdown symbols removed, for one-line or card previews. */
    fun toPlainText(markdown: String): String =
        parse(markdown).joinToString("\n") { block ->
            when (block) {
                is Block.Heading -> block.text.joinToString("") { it.text }
                is Block.Paragraph -> block.text.joinToString("") { it.text }
                is Block.ListItem -> block.marker + " " + block.text.joinToString("") { it.text }
                is Block.Quote -> block.text.joinToString("") { it.text }
                is Block.Code -> block.code
                Block.Rule -> ""
                is Block.Table -> (listOf(block.header) + block.rows).joinToString("\n") { row ->
                    row.joinToString(" | ") { cell -> cell.joinToString("") { it.text } }
                }
            }
        }.replace(Regex("\n{2,}"), "\n").trim()
}
