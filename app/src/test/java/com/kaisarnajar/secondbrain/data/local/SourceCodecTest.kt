package com.kaisarnajar.secondbrain.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceCodecTest {
    @Test
    fun roundTripKeepsPipesInTitles() {
        val refs = listOf(SourceRef(1, 5, "Car | service"), SourceRef(2, 9, "Multi\nline"))
        assertEquals(listOf(SourceRef(1, 5, "Car | service"), SourceRef(2, 9, "Multi line")), SourceCodec.decode(SourceCodec.encode(refs)))
    }

    @Test
    fun emptyAndBadLines() {
        assertEquals(emptyList<SourceRef>(), SourceCodec.decode(""))
        assertEquals(listOf(SourceRef(2, 3, "ok")), SourceCodec.decode("x|y|z\n2|3|ok"))
    }
}
