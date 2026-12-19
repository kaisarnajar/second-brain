package com.kaisarnajar.secondbrain.util.docs

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlAndRtfReaderTest {

    @Test
    fun htmlBecomesMarkdown() {
        val md = HtmlReader.toMarkdown(
            """<!DOCTYPE html><html><head><title>x</title><style>p{color:red}</style></head><body>
            <nav><a href="/">Home</a></nav>
            <h1>Bread   recipe</h1>
            <p>Mix <b>flour</b> &amp; <em>water</em>.<br>Rest 1&nbsp;hour.</p>
            <ol><li>Knead</li><li>Bake</li></ol>
            <ul><li>Salt</li></ul>
            <script>alert(1)</script>
            <table><tr><th>Step</th><th>Time</th></tr><tr><td>Bake</td><td>40 min</td></tr></table>
            </body></html>"""
        )
        assertEquals(
            "# Bread recipe\n\nMix **flour** & *water*.\nRest 1 hour.\n\n1. Knead\n2. Bake\n\n- Salt\n\nStep | Time\nBake | 40 min",
            md
        )
    }

    @Test
    fun rtfBecomesText() {
        val text = RtfReader.toText(
            listOf(
                """{\rtf1\ansi\deff0{\fonttbl{\f0 Times;}}{\colortbl;\red0\green0\blue0;}""",
                """{\*\generator Word;}\f0\fs24 Caf\'e9 \b menu\b0\par""",
                """Tea\tab 20\par""",
                """Price \u8377? 50\par}"""
            ).joinToString("\n")
        )
        assertEquals("Café menu\nTea\t20\nPrice ₹ 50", text)
    }
}
