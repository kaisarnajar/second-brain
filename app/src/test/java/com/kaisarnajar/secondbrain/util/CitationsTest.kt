package com.kaisarnajar.secondbrain.util

import com.kaisarnajar.secondbrain.util.Citations.Segment
import org.junit.Assert.assertEquals
import org.junit.Test

class CitationsTest {

    @Test
    fun splitsTextAndCitations() {
        assertEquals(
            listOf(Segment.Text("Paid 4,200"), Segment.Cite("[1]", listOf(1)), Segment.Text(".")),
            Citations.split("Paid 4,200 [1].")
        )
    }

    @Test
    fun handlesListsAndRuns() {
        assertEquals(
            listOf(Segment.Text("A"), Segment.Cite("[1, 2]", listOf(1, 2)), Segment.Cite("[3]", listOf(3))),
            Citations.split("A [1, 2][3]")
        )
    }

    @Test
    fun ignoresOtherBrackets() {
        assertEquals(listOf(Segment.Text("see [link] and [a1]")), Citations.split("see [link] and [a1]"))
    }

    @Test
    fun usedInFirstOrder() {
        assertEquals(listOf(2, 1, 3), Citations.used("x [2] y [1, 2] z [3][1]"))
        assertEquals(emptyList<Int>(), Citations.used("none"))
    }

    @Test
    fun stripRemovesMarks() {
        assertEquals("Paid 4,200. Done.", Citations.strip("Paid 4,200 [1]. Done [1, 2]."))
    }
}
