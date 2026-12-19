package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestedQuestionsTest {

    private fun note(id: Long, title: String, time: Long, pinned: Boolean = false, tags: List<String> = emptyList()) =
        NoteEntity(id = id, title = title, content = "x", timestamp = time, pinned = pinned, tags = NoteTags.encode(tags))

    @Test
    fun noNotesNoSuggestions() {
        assertTrue(SuggestedQuestions.from(emptyList()).isEmpty())
    }

    @Test
    fun usesPinnedRecentAndTopTag() {
        val notes = listOf(
            note(1, "📚 Book Highlights", 1, pinned = true, tags = listOf("books")),
            note(2, "Trip notes", 5, tags = listOf("books")),
            note(3, "Old idea", 0)
        )
        assertEquals(
            listOf("Summarize “Book Highlights”", "What did I write about Trip notes?", "What do my #books notes say?"),
            SuggestedQuestions.from(notes)
        )
    }

    @Test
    fun fillsWithKeyPointsAndSkipsUntitled() {
        val notes = listOf(note(1, "", 9), note(2, "Car", 5), note(3, "Cake", 4))
        assertEquals(
            listOf("What did I write about Car?", "What are the key points in “Cake”?"),
            SuggestedQuestions.from(notes)
        )
    }
}
