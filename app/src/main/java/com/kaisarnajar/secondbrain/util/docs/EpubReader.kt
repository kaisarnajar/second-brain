package com.kaisarnajar.secondbrain.util.docs

import com.kaisarnajar.secondbrain.util.docs.Xml.attr
import com.kaisarnajar.secondbrain.util.docs.Xml.child
import com.kaisarnajar.secondbrain.util.docs.Xml.elements
import com.kaisarnajar.secondbrain.util.docs.Xml.local
import java.io.InputStream
import java.net.URLDecoder

/**
 * Turns an e-book (.epub) into one Markdown note: the chapters in reading order, each
 * read with [HtmlReader]. Pictures, styles and DRM-protected books are left out.
 */
object EpubReader {

    /** Stops a very long book from making a note too big to index on a phone. */
    private const val MAX_CHARS = 2_000_000

    fun read(input: InputStream): String {
        // Pictures and fonts aren't needed; everything else is small text.
        val files = Xml.unzip(input) { !it.matches(Regex("""(?i).*\.(jpe?g|png|gif|svg|webp|ttf|otf|woff2?|mp3|mp4)$""")) }
        if ("META-INF/encryption.xml" in files && files.keys.none { it.endsWith(".xhtml") || it.endsWith(".html") }) {
            throw IllegalArgumentException("This book is copy-protected")
        }
        val container = files["META-INF/container.xml"] ?: throw IllegalArgumentException("Not an e-book")
        val opfPath = Xml.parse(container).getElementsByTagNameNS("*", "rootfile").let {
            if (it.length == 0) null else (it.item(0) as org.w3c.dom.Element).attr("full-path")
        } ?: throw IllegalArgumentException("Not an e-book")
        val opf = Xml.parse(files[opfPath] ?: throw IllegalArgumentException("Not an e-book")).documentElement
        val base = opfPath.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }

        val manifest = opf.child("manifest")?.elements().orEmpty()
            .associate { it.attr("id").orEmpty() to it.attr("href").orEmpty() }
        val chapters = opf.child("spine")?.elements().orEmpty()
            .filter { it.local == "itemref" && it.attr("linear") != "no" }
            .mapNotNull { manifest[it.attr("idref")] }

        val title = opf.child("metadata")?.elements()?.firstOrNull { it.local == "title" }?.textContent?.trim()
        val out = StringBuilder()
        if (!title.isNullOrEmpty()) out.append("# ").append(title).append("\n\n")
        for (href in chapters) {
            val path = resolve(base, href)
            val bytes = files[path] ?: continue
            val md = HtmlReader.toMarkdown(bytes.toString(Charsets.UTF_8))
            if (md.isBlank()) continue
            out.append(md).append("\n\n")
            if (out.length > MAX_CHARS) {
                out.setLength(MAX_CHARS)
                out.append("\n\n_The rest of the book was left out: it is too long for one note._")
                break
            }
        }
        return out.toString().trim()
    }

    /** "OEBPS/" + "../Text/ch1.xhtml#top" → "Text/ch1.xhtml". */
    private fun resolve(base: String, href: String): String {
        val parts = mutableListOf<String>()
        (base + URLDecoder.decode(href.substringBefore('#'), "UTF-8")).split('/').forEach {
            when (it) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts += it
            }
        }
        return parts.joinToString("/")
    }
}
