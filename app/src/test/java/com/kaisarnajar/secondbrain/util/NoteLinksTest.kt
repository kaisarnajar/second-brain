package com.kaisarnajar.secondbrain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteLinksTest {

    @Test
    fun findsLinkedTitlesOnce() {
        val text = "See [[Garden plan]] and [[ Seeds ]], again [[garden plan]]. Not [[]] or [[a\nb]]."
        assertEquals(listOf("Garden plan", "Seeds"), NoteLinks.titlesIn(text))
    }

    @Test
    fun renameFollowsTheNoteIgnoringCase() {
        val text = "[[Garden plan]] then [[garden PLAN]] but not [[Garden plans]]"
        assertEquals("[[Allotment]] then [[Allotment]] but not [[Garden plans]]", NoteLinks.rename(text, "Garden Plan", "Allotment"))
    }

    @Test
    fun knowsWhenALinkIsBeingTyped() {
        assertEquals("Gar", NoteLinks.typing(EditState("See [[Gar", 9)))
        assertEquals("", NoteLinks.typing(EditState("See [[", 6)))
        assertNull(NoteLinks.typing(EditState("See [[Garden]] now", 18)))
        assertNull(NoteLinks.typing(EditState("See [[Gar\nden", 13)))
        assertNull(NoteLinks.typing(EditState("No link", 7)))
    }

    @Test
    fun completingReplacesWhatWasTyped() {
        assertEquals(EditState("See [[Garden plan]] today", 19), NoteLinks.complete(EditState("See [[Gar today", 9), "Garden plan"))
        // A half-finished link after the cursor is replaced, not doubled.
        assertEquals(EditState("[[Garden plan]]!", 15), NoteLinks.complete(EditState("[[Gar]]!", 5), "Garden plan"))
    }

    @Test
    fun startingALinkWrapsTheSelection() {
        assertEquals(EditState("a [[b", 5), NoteLinks.start(EditState("a b", 2, 3)))
        assertEquals(EditState("a [[", 4), NoteLinks.start(EditState("a ", 2)))
    }

    @Test
    fun markdownShowsLinksByTitle() {
        val parts = Markdown.parseInline("Read [[Garden plan]] first")
        assertEquals(listOf("Read ", "Garden plan", " first"), parts.map { it.text })
        assertEquals("Garden plan", parts[1].noteLink)
        assertEquals("Read Garden plan first", Markdown.toPlainText("Read [[Garden plan]] first"))
    }
}
