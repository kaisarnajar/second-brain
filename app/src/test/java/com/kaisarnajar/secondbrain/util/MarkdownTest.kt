package com.kaisarnajar.secondbrain.util

import com.kaisarnajar.secondbrain.util.Markdown.Block
import com.kaisarnajar.secondbrain.util.Markdown.Inline
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {

    @Test
    fun headingsListsAndParagraphs() {
        val blocks = Markdown.parse("# Title\n\nSome text\nmore text\n\n- one\n2. two")
        assertEquals(
            listOf(
                Block.Heading(1, listOf(Inline("Title"))),
                Block.Paragraph(listOf(Inline("Some text\nmore text"))),
                Block.ListItem("•", listOf(Inline("one"))),
                Block.ListItem("2.", listOf(Inline("two")))
            ),
            blocks
        )
    }

    @Test
    fun codeBlockKeepsContentVerbatim() {
        val blocks = Markdown.parse("```\n# not a heading\n**x**\n```")
        assertEquals(listOf(Block.Code("# not a heading\n**x**")), blocks)
    }

    @Test
    fun quoteAndRule() {
        assertEquals(
            listOf(Block.Quote(listOf(Inline("wise words"))), Block.Rule),
            Markdown.parse("> wise words\n---")
        )
    }

    @Test
    fun inlineFormatting() {
        assertEquals(
            listOf(
                Inline("a "), Inline("bold", bold = true), Inline(", "), Inline("it", italic = true),
                Inline(", "), Inline("x()", code = true), Inline(" and "), Inline("link", url = "https://x.y")
            ),
            Markdown.parseInline("a **bold**, *it*, `x()` and [link](https://x.y)")
        )
    }

    @Test
    fun underscoresInsideWordsAreNotItalic() {
        assertEquals(listOf(Inline("snake_case_name")), Markdown.parseInline("snake_case_name"))
    }

    @Test
    fun plainTextIsUnchanged() {
        assertEquals(listOf(Block.Paragraph(listOf(Inline("2 * 3 = 6")))), Markdown.parse("2 * 3 = 6"))
    }

    @Test
    fun plainTextDropsSymbols() {
        assertEquals(
            "Title\nSome bold text\n• item",
            Markdown.toPlainText("# Title\n\nSome **bold** text\n\n- item\n---")
        )
    }
}
