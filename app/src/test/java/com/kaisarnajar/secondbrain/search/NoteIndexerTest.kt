package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ChunkEntity
import com.kaisarnajar.secondbrain.data.local.IndexedNote
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

/** A fake embedder: one value per text, its length. Records what it was asked to embed. */
class FakeEmbedder(override var modelId: String = "fake/1", var available: Boolean = true) : Embedder {
    val embedded = mutableListOf<String>()
    override fun isAvailable() = available
    override suspend fun embedDocuments(docs: List<DocText>) =
        docs.map { embedded += it.text; floatArrayOf(it.text.length.toFloat()) }
    override suspend fun embedQuery(query: String) = floatArrayOf(query.length.toFloat())
}

class FakeChunkDao : ChunkDao {
    val rows = mutableListOf<ChunkEntity>()
    override suspend fun insertAll(chunks: List<ChunkEntity>) { rows += chunks }
    override suspend fun deleteForNote(noteId: Long) { rows.removeAll { it.noteId == noteId } }
    override suspend fun allForModel(modelId: String) = rows.filter { it.modelId == modelId }
    override suspend fun forNote(noteId: Long) = rows.filter { it.noteId == noteId }.sortedBy { it.index }
    override suspend fun indexedNotes() =
        rows.groupBy { it.noteId to it.modelId }.map { (k, v) -> IndexedNote(k.first, v.maxOf { it.noteVersion }, k.second) }
    override fun observeIndexedNoteCount(modelId: String): Flow<Int> = flowOf(rows.filter { it.modelId == modelId }.map { it.noteId }.distinct().size)
    override suspend fun deleteAll() { rows.clear() }
}

/** Keyword search without SQLite: notes sharing the most words with the query. */
class FakeKeywordIndex(private val notes: () -> List<NoteEntity>) : KeywordIndex(fakeNoteDao(notes)) {
    override suspend fun search(query: String, limit: Int): List<KeywordMatch> {
        val words = KeywordIndex.words(query)
        return notes().map { n -> KeywordMatch(n.id, words.count { (n.title + " " + n.content).lowercase().contains(it) }.toFloat()) }
            .filter { it.score > 0 }.sortedByDescending { it.score }.take(limit)
    }
}

/** Only allNotesOnce is used by the indexer. */
fun fakeNoteDao(notes: () -> List<NoteEntity>): NoteDao =
    Proxy.newProxyInstance(NoteDao::class.java.classLoader, arrayOf(NoteDao::class.java)) { _, method, _ ->
        if (method.name == "allNotesOnce") notes() else error("not faked: ${method.name}")
    } as NoteDao

class NoteIndexerTest {

    private var notes = mutableListOf(
        NoteEntity(id = 1, title = "Car", content = "Brakes squeak.", timestamp = 10),
        NoteEntity(id = 2, title = "Cake", content = "Flour and eggs.", timestamp = 20)
    )
    private val chunks = FakeChunkDao()
    private val embedder = FakeEmbedder()

    // The indexer calls the suspend method through the proxy; wrap it in a small adapter instead.
    private val noteDao = object : NoteDao by fakeNoteDao({ notes }) {
        override suspend fun allNotesOnce(): List<NoteEntity> = notes
    }
    private val indexer = NoteIndexer(noteDao, chunks, embedder, Chunker())

    @Test
    fun indexesEverythingOnceThenNothing() = runBlocking {
        assertEquals(2, indexer.indexStale())
        assertEquals(2, chunks.rows.size)
        assertEquals(0, indexer.indexStale())
    }

    @Test
    fun changedNoteIsIndexedAgainAlone() = runBlocking {
        indexer.indexStale()
        notes[0] = notes[0].copy(content = "Brakes fixed.", timestamp = 11)
        embedder.embedded.clear()
        assertEquals(1, indexer.indexStale())
        assertEquals(listOf("Brakes fixed."), embedder.embedded)
        assertEquals(11L, chunks.forNote(1).single().noteVersion)
    }

    @Test
    fun newModelReindexesAll() = runBlocking {
        indexer.indexStale()
        embedder.modelId = "fake/2"
        assertEquals(2, indexer.indexStale())
        assertEquals(setOf("fake/2"), chunks.rows.map { it.modelId }.toSet())
    }

    @Test
    fun emptyNoteIsFoundByItsTitle() = runBlocking {
        notes = mutableListOf(NoteEntity(id = 3, title = "Ideas", content = "", timestamp = 1))
        indexer.indexStale()
        assertEquals("Ideas", chunks.rows.single().text)
    }

    @Test
    fun nothingHappensWithoutTheModel() = runBlocking {
        embedder.available = false
        assertEquals(0, indexer.indexStale())
        assertEquals(0, chunks.rows.size)
    }
}
