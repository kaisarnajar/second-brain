package com.kaisarnajar.secondbrain.util.docs

import com.kaisarnajar.secondbrain.util.docs.Xml.attr
import com.kaisarnajar.secondbrain.util.docs.Xml.child
import com.kaisarnajar.secondbrain.util.docs.Xml.elements
import com.kaisarnajar.secondbrain.util.docs.Xml.local
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream

/**
 * Turns an OpenDocument text file (.odt, from LibreOffice and others) into Markdown:
 * headings, paragraphs, lists and tables as "cell | cell" lines.
 */
object OdtReader {

    fun read(input: InputStream): String {
        val xml = Xml.unzip(input) { it == "content.xml" }["content.xml"]
            ?: throw IllegalArgumentException("Not an OpenDocument text file")
        val body = Xml.parse(xml).documentElement.child("body")?.child("text") ?: return ""
        val out = mutableListOf<String>()
        blocks(body, out, listDepth = 0)
        return out.joinToString("\n\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun blocks(parent: Element, out: MutableList<String>, listDepth: Int) {
        parent.elements().forEach { el ->
            when (el.local) {
                "h" -> {
                    val level = el.attr("outline-level")?.toIntOrNull() ?: 1
                    inline(el).trim().takeIf { it.isNotEmpty() }?.let { out += "#".repeat(level.coerceIn(1, 6)) + " " + it }
                }
                "p" -> inline(el).trim().takeIf { it.isNotEmpty() }?.let {
                    out += if (listDepth > 0) "  ".repeat(listDepth - 1) + "- " + it else it
                }
                "list" -> el.elements().filter { it.local == "list-item" || it.local == "list-header" }
                    .forEach { blocks(it, out, listDepth + 1) }
                "table" -> table(el).takeIf { it.isNotBlank() }?.let { out += it }
                "section" -> blocks(el, out, listDepth)
            }
        }
    }

    /** Text of a paragraph, with spaces, tabs and line breaks as OpenDocument writes them. */
    private fun inline(el: Element): String = buildString {
        for (i in 0 until el.childNodes.length) {
            val node = el.childNodes.item(i)
            when {
                node.nodeType == Node.TEXT_NODE -> append(node.nodeValue)
                node is Element -> when (node.local) {
                    "s" -> append(" ".repeat(node.attr("c")?.toIntOrNull() ?: 1))
                    "tab" -> append('\t')
                    "line-break" -> append('\n')
                    "note", "annotation" -> Unit // Footnotes and comments would break the sentence.
                    else -> append(inline(node))
                }
            }
        }
    }

    private fun table(tbl: Element): String {
        val rows = tbl.elements().flatMap { if (it.local == "table-header-rows" || it.local == "table-rows") it.elements() else listOf(it) }
            .filter { it.local == "table-row" }
        return rows.joinToString("\n") { row ->
            row.elements().filter { it.local == "table-cell" }.joinToString(" | ") { cell ->
                cell.elements().filter { it.local == "p" || it.local == "h" }.joinToString(" ") { inline(it).trim() }
            }
        }.lines().filter { it.replace("|", "").isNotBlank() }.joinToString("\n")
    }
}
