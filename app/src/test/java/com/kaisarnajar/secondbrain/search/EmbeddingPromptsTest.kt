package com.kaisarnajar.secondbrain.search

import org.junit.Assert.assertEquals
import org.junit.Test

class EmbeddingPromptsTest {
    @Test
    fun formats() {
        assertEquals("title: Car | text: Brakes", EmbeddingPrompts.document(DocText("Car", "Brakes")))
        assertEquals("title: none | text: Brakes", EmbeddingPrompts.document(DocText(" ", "Brakes")))
        assertEquals("task: search result | query: brakes", EmbeddingPrompts.query("brakes"))
    }
}
