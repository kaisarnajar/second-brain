package com.kaisarnajar.secondbrain.util.docs

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OdtReaderTest {

    private fun odt(body: String): ByteArrayInputStream {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
              xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
              xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0">
            <office:body><office:text>$body</office:text></office:body></office:document-content>"""
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("content.xml")); zip.write(xml.toByteArray()); zip.closeEntry()
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test
    fun headingsParagraphsListsAndTables() {
        val md = OdtReader.read(
            odt(
                """<text:h text:outline-level="2">Garden</text:h>
                <text:p>Water<text:s text:c="2"/>daily<text:note><text:note-body><text:p>fn</text:p></text:note-body></text:note>.</text:p>
                <text:list><text:list-item><text:p>Roses</text:p></text:list-item>
                  <text:list-item><text:p>Mint</text:p><text:list><text:list-item><text:p>Spearmint</text:p></text:list-item></text:list></text:list-item></text:list>
                <table:table><table:table-row><table:table-cell><text:p>Plant</text:p></table:table-cell><table:table-cell><text:p>Sun</text:p></table:table-cell></table:table-row>
                  <table:table-row><table:table-cell><text:p>Mint</text:p></table:table-cell><table:table-cell><text:p>Half</text:p></table:table-cell></table:table-row></table:table>"""
            )
        )
        assertEquals("## Garden\n\nWater  daily.\n\n- Roses\n\n- Mint\n\n  - Spearmint\n\nPlant | Sun\nMint | Half", md)
    }
}
