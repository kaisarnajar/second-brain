package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.ChunkEntity
import com.kaisarnajar.secondbrain.data.local.VectorCodec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class RetrieverTest {

    private fun unit(vararg v: Float): FloatArray {
        val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(v.size) { v[it] / n }
    }

    private fun chunk(note: Long, index: Int, vector: FloatArray, model: String = "q/1") =
        ChunkEntity(noteId = note, index = index, text = "n$note-$index", vector = VectorCodec.encode(vector), modelId = model, noteVersion = 1)

    /** Queries map to a fixed vector. */
    private class QueryEmbedder(private val q: FloatArray) : Embedder {
        override val modelId = "q/1"
        override fun isAvailable() = true
        override suspend fun embedDocuments(docs: List<DocText>) = docs.map { q }
        override suspend fun embedQuery(query: String) = q
    }

    private val dao = FakeChunkDao().apply {
        rows += chunk(1, 0, unit(1f, 0f, 0f))        // exact match
        rows += chunk(1, 1, unit(0.6f, 0.8f, 0f))    // partial
        rows += chunk(2, 0, unit(0.8f, 0.6f, 0f))    // good
        rows += chunk(3, 0, unit(0f, 0f, 1f))        // unrelated
        rows += chunk(4, 0, unit(1f, 0f, 0f), model = "old/1") // other model: ignored
    }
    private val retriever = Retriever(dao, QueryEmbedder(unit(1f, 0f, 0f)))

    @Test
    fun passagesAreRankedAndWeakOnesDropped() = runBlocking {
        val result = retriever.passages("anything")
        // n1-1 scores 0.6, under the cut-off; n3-0 scores 0.
        assertEquals(listOf("n1-0", "n2-0"), result.map { it.text })
        assertEquals(1f, result[0].score, 1e-5f)
    }

    @Test
    fun notesUseTheirBestSection() = runBlocking {
        val notes = retriever.notes("anything")
        assertEquals(listOf(1L, 2L), notes.map { it.noteId })
        assertEquals("n1-0", notes[0].best.text)
    }

    @Test
    fun relatedExcludesTheNoteItself() = runBlocking {
        val related = retriever.related(2)
        assertEquals(1L, related.first().noteId)
        assertTrue(related.none { it.noteId == 2L || it.noteId == 3L })
    }

    @Test
    fun limitIsRespected() = runBlocking {
        assertEquals(1, retriever.passages("x", limit = 1).size)
    }
}
