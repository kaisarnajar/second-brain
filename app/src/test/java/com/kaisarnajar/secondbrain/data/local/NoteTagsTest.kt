package com.kaisarnajar.secondbrain.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteTagsTest {

    @Test
    fun encodeWrapsTagsInCommas() {
        assertEquals(",work,ideas,", NoteTags.encode(listOf("work", "ideas")))
    }

    @Test
    fun encodeEmptyIsEmptyString() {
        assertEquals("", NoteTags.encode(emptyList()))
        assertEquals("", NoteTags.encode(listOf(" ", "#")))
    }

    @Test
    fun normalizeTrimsLowercasesAndRemovesHashAndCommas() {
        assertEquals("deep-work", NoteTags.normalize("  #Deep Work "))
        assertEquals("a-b", NoteTags.normalize("a,b"))
    }

    @Test
    fun encodeRemovesDuplicates() {
        assertEquals(",books,", NoteTags.encode(listOf("Books", "books ", "#books")))
    }

    @Test
    fun decodeRoundTrips() {
        val tags = listOf("travel", "kashmir")
        assertEquals(tags, NoteTags.decode(NoteTags.encode(tags)))
        assertEquals(emptyList<String>(), NoteTags.decode(""))
    }
}
