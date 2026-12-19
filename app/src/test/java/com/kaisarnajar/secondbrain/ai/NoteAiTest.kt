package com.kaisarnajar.secondbrain.ai

import com.kaisarnajar.secondbrain.ai.llm.ChatTurn
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import com.kaisarnajar.secondbrain.ai.llm.NoteAi
import com.kaisarnajar.secondbrain.ai.llm.Style
import com.kaisarnajar.secondbrain.ai.llm.TitleAndTags
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteAiTest {

    private class Llm(val pieces: List<String>) : LlmEngine {
        var prompt = ""
        override fun isAvailable() = true
        override fun generate(system: String, prompt: String, history: List<ChatTurn>, style: Style): Flow<String> {
            this.prompt = prompt
            return pieces.asFlow()
        }
        override suspend fun release() {}
    }

    @Test
    fun summaryGrows() = runBlocking {
        val ai = NoteAi(Llm(listOf("- One", "\n- Two")))
        assertEquals(listOf("- One", "- One\n- Two"), ai.summarize("T", "body").toList())
    }

    @Test
    fun suggestsFromModelReply() = runBlocking {
        val llm = Llm(listOf("Title: Car brake ", "repair\nTags: car, Money"))
        val result = NoteAi(llm).suggestTitleAndTags("", "Brakes fixed", listOf("car"))
        assertEquals(TitleAndTags("Car brake repair", listOf("car", "money")), result)
        assertTrue(llm.prompt.contains("Tags I use on other notes"))
        assertTrue(llm.prompt.trimEnd().endsWith("car"))
    }

    @Test
    fun parsesMessyReplies() {
        assertEquals(
            TitleAndTags("Weekend Trip Plan", listOf("travel", "family-time")),
            NoteAi.parseTitleAndTags("**Title:** \"Weekend Trip Plan\"\n**Tags:** #travel, family time, ")
        )
        assertEquals(TitleAndTags(null, emptyList()), NoteAi.parseTitleAndTags("Sorry, I can't."))
    }

    @Test
    fun longNotesAreClipped() {
        val clipped = NoteAi.clip("word ".repeat(5_000))
        assertTrue(clipped.length <= 9_002)
        assertTrue(clipped.endsWith("…"))
    }
}
