package com.kaisarnajar.secondbrain.ask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    @Test
    fun numbersSourcesAndIncludesTheQuestion() {
        val p = PromptBuilder().build(
            "  when is the service due? ",
            listOf(Excerpt(1, "Car", "Next service in March."), Excerpt(2, "", "Brakes done."))
        )
        assertEquals(listOf(1, 2), p.sources.map { it.number })
        assertEquals("Untitled", p.sources[1].title)
        assertTrue(p.user.contains("[1] Car\nNext service in March."))
        assertTrue(p.user.endsWith("Question: when is the service due?"))
        assertTrue(p.system.contains("cite"))
    }

    @Test
    fun sectionsOfOneNoteShareANumber() {
        val p = PromptBuilder().build("q", listOf(Excerpt(1, "A", "one"), Excerpt(2, "B", "two"), Excerpt(1, "A", "three")))
        assertEquals(2, p.sources.size)
        assertEquals("one\n…\nthree", p.sources[0].text)
    }

    @Test
    fun staysWithinTheBudget() {
        val long = "word ".repeat(400) // 2000 chars
        val p = PromptBuilder(maxContextChars = 3000).build("q", (1..5L).map { Excerpt(it, "N$it", long) })
        val total = p.sources.sumOf { it.text.length }
        assertTrue("used $total", total <= 3000 + 10)
        assertEquals(2, p.sources.size)
        assertTrue(p.sources[1].text.endsWith("…"))
    }

    @Test
    fun saysWhenNothingMatched() {
        val p = PromptBuilder().build("q", emptyList())
        assertTrue(p.user.startsWith("No notes matched"))
        assertTrue(p.sources.isEmpty())
    }
}
