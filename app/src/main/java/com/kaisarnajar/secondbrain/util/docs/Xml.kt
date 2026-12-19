package com.kaisarnajar.secondbrain.util.docs

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Small helpers for reading the XML inside Word, OpenDocument and e-book files. */
internal object Xml {

    /** Stops a hostile file from making the phone unzip gigabytes. */
    private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    /** Reads the named entries of a ZIP into memory; others are skipped. */
    fun unzip(input: InputStream, wanted: (String) -> Boolean): Map<String, ByteArray> {
        val out = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && wanted(entry.name)) {
                    val buffer = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    while (true) {
                        val n = zip.read(chunk)
                        if (n < 0) break
                        buffer.write(chunk, 0, n)
                        if (buffer.size() > MAX_ENTRY_BYTES) throw IllegalArgumentException("File too large")
                    }
                    out[entry.name] = buffer.toByteArray()
                }
                zip.closeEntry()
            }
        }
        return out
    }

    /** Parses XML with namespaces, refusing outside entities so a file can't reach the network or disk. */
    fun parse(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    fun Node.elements(): List<Element> =
        (0 until childNodes.length).map { childNodes.item(it) }.filterIsInstance<Element>()

    /** The local name, without a namespace prefix. */
    val Element.local: String get() = localName ?: tagName.substringAfter(':')

    fun Element.attr(local: String): String? {
        for (i in 0 until attributes.length) {
            val a = attributes.item(i)
            if ((a.localName ?: a.nodeName.substringAfter(':')) == local) return a.nodeValue
        }
        return null
    }

    fun Element.child(local: String): Element? = elements().firstOrNull { it.local == local }
}
