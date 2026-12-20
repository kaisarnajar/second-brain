package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.ai.llm.ChatTurn
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import com.kaisarnajar.secondbrain.ai.llm.Style
import com.kaisarnajar.secondbrain.data.local.ChunkEntity
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.VectorCodec
import com.kaisarnajar.secondbrain.search.DocText
import com.kaisarnajar.secondbrain.search.Embedder
import com.kaisarnajar.secondbrain.search.FakeChunkDao
import com.kaisarnajar.secondbrain.search.Retriever
import com.kaisarnajar.secondbrain.search.HybridSearch
import com.kaisarnajar.secondbrain.search.FakeKeywordIndex
import com.kaisarnajar.secondbrain.search.fakeNoteDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskRepositoryTest {

    private class FakeLlm(var available: Boolean = true) : LlmEngine {
        var lastPrompt: String? = null
        var lastHistory: List<ChatTurn> = emptyList()
        override fun isAvailable() = available
        override fun generate(system: String, prompt: String, history: List<ChatTurn>, style: Style): Flow<String> {
            lastPrompt = prompt
            lastHistory = history
            return flowOf("Paid 4,200 ", "rupees [1].")
        }
        override suspend fun release() {}
    }

    /** Every query matches note 1 perfectly when [match], nothing otherwise. */
    private class Embed(var available: Boolean = true, var match: Boolean = true) : Embedder {
        override val modelId = "e/1"
        override fun isAvailable() = available
        override suspend fun embedDocuments(docs: List<DocText>) = docs.map { floatArrayOf(1f, 0f) }
        override suspend fun embedQuery(query: String) = if (match) floatArrayOf(1f, 0f) else floatArrayOf(0f, 1f)
    }

    private val notesList = listOf(
        NoteEntity(id = 1, title = "Car service", content = "Brake pads cost 4,200 rupees.", timestamp = 1),
        NoteEntity(id = 2, title = "Cake", content = "Flour and eggs.", timestamp = 1)
    )
    private val noteDao: NoteDao = object : NoteDao by fakeNoteDao({ notesList }) {
        override suspend fun allNotesOnce() = notesList
    }
    private val chunks = FakeChunkDao().apply {
        rows += ChunkEntity(noteId = 1, index = 0, text = "Brake pads cost 4,200 rupees.", vector = VectorCodec.encode(floatArrayOf(1f, 0f)), modelId = "e/1", noteVersion = 1)
    }
    private val llm = FakeLlm()
    private val embed = Embed()
    private val repo = AskRepository(noteDao, HybridSearch(Retriever(chunks, embed), FakeKeywordIndex { notesList }, chunks), llm)

    @Test
    fun answersFromTheMatchingNote() = runBlocking {
        val events = repo.ask("how much were the brakes?").toList()
        assertEquals(AskEvent.Searching, events[0])
        val sources = (events[1] as AskEvent.Sources).sources
        assertEquals(listOf(1L), sources.map { it.noteId })
        assertEquals(AskEvent.Thinking, events[2])
        assertEquals(AskEvent.Answer("Paid 4,200 "), events[3])
        assertEquals(AskEvent.Done("Paid 4,200 rupees [1]."), events.last())
        assertTrue(llm.lastPrompt!!.contains("[1] Car service"))
    }

    @Test
    fun saysNotFoundWithoutAskingTheModel() = runBlocking {
        embed.match = false
        val events = repo.ask("what is quantum physics").toList()
        assertEquals(AskEvent.Done(PromptBuilder.NOT_FOUND), events.last())
        assertEquals(null, llm.lastPrompt)
    }

    @Test
    fun noChatModel() = runBlocking {
        llm.available = false
        assertEquals(listOf<AskEvent>(AskEvent.Failed(Reason.NO_CHAT_MODEL)), repo.ask("q").toList())
    }

    @Test
    fun fallsBackToWordsWithoutTheSearchModel() = runBlocking {
        embed.available = false
        val events = repo.ask("what did the brake pads cost").toList()
        val sources = events.filterIsInstance<AskEvent.Sources>().single().sources
        assertEquals(listOf(1L), sources.map { it.noteId })
    }

    @Test
    fun wordMatchesJoinMeaningMatches() = runBlocking {
        // Meaning finds only the car note; "flour" is found by its word.
        val events = repo.ask("brake pads and flour").toList()
        val sources = events.filterIsInstance<AskEvent.Sources>().single().sources
        assertEquals(setOf(1L, 2L), sources.map { it.noteId }.toSet())
        assertEquals(1L, sources.first().noteId)
    }

    @Test
    fun scopeKeepsAnswersToItsNotes() = runBlocking {
        // The car note matches by meaning, but only the cake note is in scope.
        val events = repo.ask("brake pads and flour", scope = AskScope.Note(2, "Cake")).toList()
        val sources = events.filterIsInstance<AskEvent.Sources>().single().sources
        assertEquals(listOf(2L), sources.map { it.noteId })
    }

    @Test
    fun oneNoteIsReadEvenWhenNoWordsMatch() = runBlocking {
        embed.match = false
        val events = repo.ask("sum this up", scope = AskScope.Note(2, "Cake")).toList()
        val sources = events.filterIsInstance<AskEvent.Sources>().single().sources
        assertEquals(listOf(2L), sources.map { it.noteId })
        assertTrue(llm.lastPrompt!!.contains("Flour and eggs."))
    }

    @Test
    fun emptyTagFindsNothing() = runBlocking {
        val events = repo.ask("brake pads", scope = AskScope.Tag("nothing-here")).toList()
        assertEquals(AskEvent.Done(PromptBuilder.NOT_FOUND), events.last())
    }

    @Test
    fun passesRecentHistory() = runBlocking {
        val history = (1..6).map { ChatTurn(it % 2 == 1, "turn $it") }
        repo.ask("and the brakes?", history).toList()
        assertEquals(4, llm.lastHistory.size)
        assertEquals("turn 6", llm.lastHistory.last().text)
    }
}
