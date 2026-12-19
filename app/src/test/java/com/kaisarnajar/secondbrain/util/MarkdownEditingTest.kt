package com.kaisarnajar.secondbrain.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownEditingTest {

    @Test
    fun boldWrapsSelection() {
        val result = MarkdownEditing.toggleWrap(EditState("a word b", 2, 6), "**")
        assertEquals(EditState("a **word** b", 4, 8), result)
    }

    @Test
    fun boldTwiceUnwraps() {
        val once = MarkdownEditing.toggleWrap(EditState("a word b", 2, 6), "**")
        assertEquals(EditState("a word b", 2, 6), MarkdownEditing.toggleWrap(once, "**"))
    }

    @Test
    fun boldWithNoSelectionInsertsMarkersAroundCursor() {
        assertEquals(EditState("x****", 3, 3), MarkdownEditing.toggleWrap(EditState("x", 1), "**"))
    }

    @Test
    fun bulletOnCurrentLine() {
        val result = MarkdownEditing.toggleLinePrefix(EditState("one\ntwo", 5), "- ")
        assertEquals("one\n- two", result.text)
        assertEquals(7, result.start)
    }

    @Test
    fun bulletOnSeveralLinesAndBack() {
        val on = MarkdownEditing.toggleLinePrefix(EditState("a\nb\nc", 0, 5), "- ")
        assertEquals("- a\n- b\n- c", on.text)
        val off = MarkdownEditing.toggleLinePrefix(EditState(on.text, 0, on.text.length), "- ")
        assertEquals("a\nb\nc", off.text)
    }

    @Test
    fun headingReplacesBullet() {
        assertEquals("# item", MarkdownEditing.toggleLinePrefix(EditState("- item", 3), "# ").text)
    }
}
