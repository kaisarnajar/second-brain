package com.kaisarnajar.secondbrain.util.docs

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubReaderTest {

    private fun epub(files: Map<String, String>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test
    fun chaptersInSpineOrder() {
        val md = EpubReader.read(
            epub(
                mapOf(
                    "mimetype" to "application/epub+zip",
                    "META-INF/container.xml" to """<?xml version="1.0"?><container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
                    "OEBPS/content.opf" to """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" xmlns:dc="http://purl.org/dc/elements/1.1/" version="3.0">
                        <metadata><dc:title>Small Book</dc:title></metadata>
                        <manifest><item id="c2" href="Text/two%20b.xhtml" media-type="application/xhtml+xml"/><item id="c1" href="Text/one.xhtml" media-type="application/xhtml+xml"/><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml"/></manifest>
                        <spine><itemref idref="nav" linear="no"/><itemref idref="c1"/><itemref idref="c2"/></spine></package>""",
                    "OEBPS/nav.xhtml" to "<html><body><p>Contents</p></body></html>",
                    "OEBPS/Text/one.xhtml" to "<html><body><h2>One</h2><p>First.</p></body></html>",
                    "OEBPS/Text/two b.xhtml" to "<html><body><h2>Two</h2><p>Second.</p></body></html>"
                )
            )
        )
        assertEquals("# Small Book\n\n## One\n\nFirst.\n\n## Two\n\nSecond.", md)
    }
}
