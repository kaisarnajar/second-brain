package com.kaisarnajar.secondbrain.util.docs

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxReaderTest {

    private fun docx(body: String): ByteArrayInputStream {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$body</w:body></w:document>"""
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml")); zip.write(xml.toByteArray()); zip.closeEntry()
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test
    fun headingsParagraphsAndLists() {
        val md = DocxReader.read(
            docx(
                """<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Trip plan</w:t></w:r></w:p>
                <w:p><w:r><w:t xml:space="preserve">Leave at </w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>6 am</w:t></w:r><w:r><w:t>.</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Tickets</w:t></w:r></w:p>
                <w:p><w:r><w:rPr><w:i/></w:rPr><w:t>maybe</w:t></w:r></w:p>"""
            )
        )
        assertEquals("# Trip plan\n\nLeave at **6 am**.\n\n- Tickets\n\n*maybe*", md)
    }

    @Test
    fun tablesBecomeLines() {
        val md = DocxReader.read(
            docx(
                """<w:tbl><w:tr><w:tc><w:p><w:r><w:t>Item</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>Cost</w:t></w:r></w:p></w:tc></w:tr>
                <w:tr><w:tc><w:p><w:r><w:t>Brakes</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>4,200</w:t></w:r></w:p></w:tc></w:tr></w:tbl>"""
            )
        )
        assertEquals("Item | Cost\nBrakes | 4,200", md)
    }

    @Test
    fun boldSwitchedOffIsPlain() {
        val md = DocxReader.read(docx("""<w:p><w:r><w:rPr><w:b w:val="0"/></w:rPr><w:t>plain</w:t></w:r></w:p>"""))
        assertEquals("plain", md)
    }
}
