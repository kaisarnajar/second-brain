package com.kaisarnajar.secondbrain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkerTest {

    private val chunker = Chunker(maxChars = 300, overlapChars = 60)

    @Test
    fun emptyNoteHasNoChunks() {
        assertTrue(chunker.split("").isEmpty())
        assertTrue(chunker.split("   \n\n  ").isEmpty())
    }

    @Test
    fun shortNoteIsOneChunk() {
        val chunks = chunker.split("Buy milk.\n\nCall the garage about the brakes.")
        assertEquals(1, chunks.size)
        assertEquals("Buy milk.\n\nCall the garage about the brakes.", chunks[0].text)
        assertEquals(null, chunks[0].heading)
    }

    @Test
    fun headingsStartNewChunksAndAreKeptWithTheirText() {
        val chunks = chunker.split("# Car\nBrakes squeak.\n\n## Budget\nSpent 300 on repairs.")
        assertEquals(2, chunks.size)
        assertEquals("Car", chunks[0].heading)
        assertEquals("Car\n\nBrakes squeak.", chunks[0].text)
        assertEquals("Budget", chunks[1].heading)
        assertTrue(chunks[1].text.startsWith("Budget"))
    }

    @Test
    fun longNoteIsSplitWithOverlap() {
        val sentences = (1..30).joinToString(" ") { "Sentence number $it is here." }
        val chunks = chunker.split(sentences)
        assertTrue(chunks.size > 1)
        chunks.forEach { assertTrue("too long: ${it.text.length}", it.text.length <= 300) }
        // The second chunk starts with words from the end of the first one.
        val firstWords = chunks[1].text.split(" ").take(3).joinToString(" ")
        assertTrue(chunks[0].text.contains(firstWords))
    }

    @Test
    fun indexesAreInOrder() {
        val text = (1..12).joinToString("\n\n") { "Paragraph $it " + "word ".repeat(20) }
        val chunks = chunker.split(text)
        assertEquals(chunks.indices.toList(), chunks.map { it.index })
    }

    @Test
    fun hugeWordlessTextIsCutToFit() {
        val chunks = chunker.split("x".repeat(1000))
        assertTrue(chunks.size >= 4)
        chunks.forEach { assertTrue(it.text.length <= 300) }
    }

    @Test
    fun headingWithNoTextStillCounts() {
        val chunks = chunker.split("# Ideas")
        assertEquals(listOf("Ideas"), chunks.map { it.text })
    }
}
