package com.kaisarnajar.secondbrain.util.docs

import java.io.InputStream

/**
 * Turns a web page or e-book chapter into Markdown: headings, paragraphs, lists, bold,
 * italics, links (text only), quotes and tables as "cell | cell" lines. Scripts, styles,
 * menus and pictures are left out. Works on messy HTML; it doesn't need valid XML.
 */
object HtmlReader {

    fun read(input: InputStream): String = toMarkdown(input.readBytes().toString(Charsets.UTF_8))

    private val TAG = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9]*)[^>]*?(/?)>|<!--.*?-->|<![^>]*>|<\?[^>]*\?>""", RegexOption.DOT_MATCHES_ALL)
    private val SKIP = setOf("script", "style", "head", "nav", "noscript", "template", "svg", "button", "form", "select", "iframe")
    private val BLOCK = setOf("p", "div", "section", "article", "main", "header", "footer", "aside", "figure", "figcaption", "body", "html", "table", "ul", "ol", "dl", "dd", "dt", "pre", "blockquote", "hr", "address")

    fun toMarkdown(html: String): String {
        val out = StringBuilder()
        var skipDepth = 0
        var skipTag = ""
        val lists = ArrayDeque<Pair<Boolean, Int>>() // (numbered, next number)
        var quote = 0
        var pre = false
        var cellInRow = 0
        var last = 0

        fun text(raw: String) {
            if (skipDepth > 0 || raw.isEmpty()) return
            val decoded = decodeEntities(if (pre) raw else raw.replace(Regex("\\s+"), " "))
            if (!pre && (out.isEmpty() || out.last() == '\n') && decoded.isBlank()) return
            if (!pre && (out.isEmpty() || out.last() == '\n')) {
                if (quote > 0) out.append("> ".repeat(quote))
                out.append(decoded.trimStart())
            } else out.append(decoded)
        }

        fun newline(blank: Boolean) {
            while (out.isNotEmpty() && out.last() == ' ') out.setLength(out.length - 1)
            if (out.isEmpty()) return
            if (!out.endsWith("\n")) out.append('\n')
            if (blank && !out.endsWith("\n\n")) out.append('\n')
        }

        for (m in TAG.findAll(html)) {
            text(html.substring(last, m.range.first))
            last = m.range.last + 1
            val name = m.groupValues[2].lowercase()
            if (name.isEmpty()) continue // Comments, doctype.
            val closing = m.groupValues[1] == "/"
            val selfClosing = m.groupValues[3] == "/"
            if (skipDepth > 0) {
                if (name == skipTag) skipDepth += if (closing) -1 else if (selfClosing) 0 else 1
                continue
            }
            if (name in SKIP && !closing && !selfClosing) {
                skipDepth = 1; skipTag = name; continue
            }
            when (name) {
                "h1", "h2", "h3", "h4", "h5", "h6" ->
                    if (closing) newline(true) else { newline(true); out.append("#".repeat(name[1] - '0')).append(' ') }
                "br" -> newline(false)
                "li" -> if (!closing) {
                    newline(false)
                    val indent = "  ".repeat((lists.size - 1).coerceAtLeast(0))
                    val top = lists.removeLastOrNull()
                    if (top != null && top.first) {
                        out.append(indent).append(top.second).append(". ")
                        lists.addLast(true to top.second + 1)
                    } else {
                        top?.let { lists.addLast(it) }
                        out.append(indent).append("- ")
                    }
                }
                "ul", "ol" -> if (closing) { lists.removeLastOrNull(); if (lists.isEmpty()) newline(true) }
                    else { newline(lists.isEmpty()); lists.addLast((name == "ol") to 1) }
                "b", "strong" -> out.append("**")
                "i", "em" -> out.append("*")
                "code" -> if (!pre) out.append('`')
                "pre" -> { newline(true); out.append("```\n"); if (closing) { newline(false); out.append("```"); newline(true) }; pre = !closing }
                "blockquote" -> { newline(true); quote = (quote + if (closing) -1 else 1).coerceAtLeast(0) }
                "tr" -> { newline(false); cellInRow = 0 }
                "td", "th" -> if (!closing) { if (cellInRow++ > 0) out.append(" | ") }
                "hr" -> { newline(true); out.append("---"); newline(true) }
                else -> if (name in BLOCK) newline(true)
            }
        }
        text(html.substring(last))
        return out.toString()
            .replace("****", "").replace(Regex("""\*\*\s*\*\*"""), " ")
            .lines().joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private val NAMED = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "mdash" to "—", "ndash" to "–", "hellip" to "…", "rsquo" to "’", "lsquo" to "‘",
        "rdquo" to "”", "ldquo" to "“", "copy" to "©", "reg" to "®", "trade" to "™", "bull" to "•",
        "middot" to "·", "deg" to "°", "euro" to "€", "pound" to "£", "rupee" to "₹", "times" to "×"
    )

    fun decodeEntities(s: String): String = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);").replace(s) { m ->
        val code = m.groupValues[1]
        when {
            code.startsWith("#x") -> code.drop(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
            code.startsWith("#") -> code.drop(1).toIntOrNull()?.let { String(Character.toChars(it)) }
            else -> NAMED[code]
        } ?: m.value
    }
}
