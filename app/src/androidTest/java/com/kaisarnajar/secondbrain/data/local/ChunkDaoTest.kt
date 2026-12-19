package com.kaisarnajar.secondbrain.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChunkDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var notes: NoteDao
    private lateinit var chunks: ChunkDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java
        ).build()
        notes = db.noteDao()
        chunks = db.chunkDao()
    }

    @After
    fun tearDown() = db.close()

    private fun chunk(noteId: Long, index: Int, model: String = "m", version: Long = 1) =
        ChunkEntity(noteId = noteId, index = index, text = "t$index", vector = VectorCodec.encode(floatArrayOf(index.toFloat())), modelId = model, noteVersion = version)

    @Test
    fun replaceSwapsANotesChunks() = runBlocking {
        val id = notes.insertNote(NoteEntity(title = "a", content = "b", timestamp = 1))
        chunks.replaceForNote(id, listOf(chunk(id, 0), chunk(id, 1)))
        chunks.replaceForNote(id, listOf(chunk(id, 0, version = 2)))
        val stored = chunks.forNote(id)
        assertEquals(1, stored.size)
        assertEquals(2L, stored[0].noteVersion)
        assertEquals(0f, VectorCodec.decode(stored[0].vector)[0])
    }

    @Test
    fun deletingANoteDeletesItsChunks() = runBlocking {
        val id = notes.insertNote(NoteEntity(title = "a", content = "b", timestamp = 1))
        chunks.insertAll(listOf(chunk(id, 0)))
        notes.deleteNoteById(id)
        assertTrue(chunks.forNote(id).isEmpty())
    }

    @Test
    fun indexedNotesAndModelFilter() = runBlocking {
        val a = notes.insertNote(NoteEntity(title = "a", content = "b", timestamp = 1))
        val b = notes.insertNote(NoteEntity(title = "c", content = "d", timestamp = 1))
        chunks.insertAll(listOf(chunk(a, 0, version = 3), chunk(a, 1, version = 3), chunk(b, 0, model = "old")))
        assertEquals(setOf(IndexedNote(a, 3, "m"), IndexedNote(b, 1, "old")), chunks.indexedNotes().toSet())
        assertEquals(2, chunks.allForModel("m").size)
    }
}
