package com.kaisarnajar.secondbrain.util.docs

import com.kaisarnajar.secondbrain.util.docs.Xml.attr
import com.kaisarnajar.secondbrain.util.docs.Xml.child
import com.kaisarnajar.secondbrain.util.docs.Xml.elements
import com.kaisarnajar.secondbrain.util.docs.Xml.local
import org.w3c.dom.Element
import java.io.InputStream

/**
 * Turns a Word document (.docx) into Markdown: headings, paragraphs, lists, bold and
 * italic text, and tables as "cell | cell" lines. Pictures and layout are left out.
 */
object DocxReader {

    fun read(input: InputStream): String {
        val parts = Xml.unzip(input) { it == "word/document.xml" }
        val xml = parts["word/document.xml"] ?: throw IllegalArgumentException("Not a Word document")
        val body = Xml.parse(xml).documentElement.child("body") ?: return ""
        val out = mutableListOf<String>()
        blocks(body, out)
        return out.joinToString("\n\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun blocks(parent: Element, out: MutableList<String>) {
        parent.elements().forEach { el ->
            when (el.local) {
                "p" -> paragraph(el)?.let { out += it }
                "tbl" -> table(el).takeIf { it.isNotBlank() }?.let { out += it }
                // Content controls and similar wrappers hold ordinary paragraphs.
                "sdt" -> el.child("sdtContent")?.let { blocks(it, out) }
            }
        }
    }

    private fun paragraph(p: Element): String? {
        val text = runs(p).trim()
        if (text.isEmpty()) return null
        val props = p.child("pPr")
        val style = props?.child("pStyle")?.attr("val").orEmpty()
        val level = Regex("""(?i)^heading\s*(\d)""").find(style)?.groupValues?.get(1)?.toIntOrNull()
        return when {
            style.equals("Title", ignoreCase = true) -> "# $text"
            level != null -> "#".repeat(level.coerceIn(1, 6)) + " " + text
            props?.child("numPr") != null -> "- $text"
            else -> text
        }
    }

    /** The text of a paragraph's runs, with **bold** and *italic* kept. */
    private fun runs(parent: Element): String = buildString {
        parent.elements().forEach { el ->
            when (el.local) {
                "r" -> append(run(el))
                // Links, tracked insertions and fields wrap runs of their own.
                "hyperlink", "ins", "smartTag", "fldSimple" -> append(runs(el))
            }
        }
    }.replace("****", "").replace(Regex("""(?<!\*)\*\*(?!\*)"""), "**")

    private fun run(r: Element): String {
        val text = buildString {
            r.elements().forEach { el ->
                when (el.local) {
                    "t" -> append(el.textContent)
                    "tab" -> append('\t')
                    "br", "cr" -> append('\n')
                }
            }
        }
        if (text.isBlank()) return text
        val props = r.child("rPr")
        val bold = props?.child("b")?.let(::isOn) == true
        val italic = props?.child("i")?.let(::isOn) == true
        // Keep spaces outside the marks so "**word** next" stays valid Markdown.
        val lead = text.takeWhile { it == ' ' }
        val trail = text.takeLastWhile { it == ' ' }
        var core = text.trim(' ')
        if (italic) core = "*$core*"
        if (bold) core = "**$core**"
        return lead + core + trail
    }

    private fun isOn(el: Element): Boolean = el.attr("val")?.lowercase() !in setOf("0", "false", "off")

    private fun table(tbl: Element): String =
        tbl.elements().filter { it.local == "tr" }.joinToString("\n") { tr ->
            tr.elements().filter { it.local == "tc" }.joinToString(" | ") { tc ->
                tc.elements().filter { it.local == "p" }.joinToString(" ") { runs(it).trim() }
            }
        }
}
