package com.kaisarnajar.secondbrain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HybridSearchTest {

    @Test
    fun noteHighInBothListsComesFirst() {
        val fused = HybridSearch.fuse(
            byMeaning = listOf(1L to 0.80f, 2L to 0.75f, 3L to 0.70f),
            byWords = listOf(3L, 4L)
        )
        assertEquals(listOf(3L, 1L, 2L, 4L), fused.map { it.noteId })
        assertEquals(0.70f, fused[0].meaning)
        assertNull("found only by its words", fused.last().meaning)
    }

    @Test
    fun wordsAloneWithoutTheSearchModel() {
        assertEquals(listOf(7L, 8L), HybridSearch.fuse(emptyList(), listOf(7L, 8L)).map { it.noteId })
    }
}
