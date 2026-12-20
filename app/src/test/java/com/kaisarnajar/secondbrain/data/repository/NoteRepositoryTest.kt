package com.kaisarnajar.secondbrain.data.repository

import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class NoteRepositoryTest {

    private lateinit var repository: NoteRepository
    private lateinit var fakeDao: FakeNoteDao

    @Before
    fun setUp() {
        fakeDao = FakeNoteDao()
        repository = NoteRepositoryImpl(fakeDao)
    }

    @Test
    fun insertAndGetNoteById(): Unit = runBlocking {
        val note = NoteEntity(id = 1L, title = "Test Note", content = "Test Content")
        repository.insertNote(note)

        val retrieved = repository.getNoteById(1L)
        assertNotNull(retrieved)
        assertEquals("Test Note", retrieved?.title)
        assertEquals("Test Content", retrieved?.content)
    }

    @Test
    fun deleteNoteById(): Unit = runBlocking {
        val note = NoteEntity(id = 1L, title = "To Delete", content = "Delete me")
        repository.insertNote(note)

        repository.deleteNoteById(1L)
        val retrieved = repository.getNoteById(1L)
        assertNull(retrieved)
    }

    @Test
    fun getAllNotes(): Unit = runBlocking {
        repository.insertNote(NoteEntity(id = 1L, title = "Note 1", content = "Content 1"))
        repository.insertNote(NoteEntity(id = 2L, title = "Note 2", content = "Content 2"))

        val notes = repository.getAllNotes().first()
        assertEquals(2, notes.size)
    }

    @Test
    fun searchNotes(): Unit = runBlocking {
        repository.insertNote(NoteEntity(id = 1L, title = "Kotlin Coroutines", content = "Flow and StateFlow"))
        repository.insertNote(NoteEntity(id = 2L, title = "Room Database", content = "SQLite local storage"))

        val searchResults = repository.searchNotes("Coroutines").first()
        assertEquals(1, searchResults.size)
        assertEquals("Kotlin Coroutines", searchResults[0].title)
    }

    @Test
    fun allTagsAreSortedByUseThenName(): Unit = runBlocking {
        repository.insertNote(NoteEntity(id = 1L, title = "a", content = "", tags = ",work,ideas,"))
        repository.insertNote(NoteEntity(id = 2L, title = "b", content = "", tags = ",ideas,"))
        repository.insertNote(NoteEntity(id = 3L, title = "c", content = "", tags = ",books,"))

        assertEquals(listOf("ideas", "books", "work"), repository.observeAllTags().first())
    }

    @Test
    fun pinnedNotesComeFirst(): Unit = runBlocking {
        repository.insertNote(NoteEntity(id = 1L, title = "Old", content = "", timestamp = 1))
        repository.insertNote(NoteEntity(id = 2L, title = "New", content = "", timestamp = 2))

        repository.setPinned(1L, true)

        val notes = repository.getAllNotes().first()
        assertEquals(listOf("Old", "New"), notes.map { it.title })
    }
}

private class FakeNoteDao : NoteDao {
    private val notesMap = mutableMapOf<Long, NoteEntity>()

    override fun getAllNotes(): Flow<List<NoteEntity>> {
        return flowOf(notesMap.values.sortedWith(compareByDescending<NoteEntity> { it.pinned }.thenByDescending { it.timestamp }))
    }

    override suspend fun allNotesOnce(): List<NoteEntity> = notesMap.values.sortedBy { it.id }

    override suspend fun deleteAll() = notesMap.clear()

    override suspend fun getNoteById(id: Long): NoteEntity? {
        return notesMap[id]
    }

    override fun searchNotes(query: String): Flow<List<NoteEntity>> {
        return flowOf(notesMap.values.filter {
            it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true)
        })
    }

    override fun observeNotes(query: String, tag: String, folder: Long): Flow<List<NoteEntity>> {
        return flowOf(notesMap.values.filter {
            (folder == 0L || (folder == -1L && it.folderId == null) || it.folderId == folder) &&
                (tag.isEmpty() || it.tags.contains(",$tag,")) &&
                (query.isEmpty() || it.title.contains(query, true) || it.content.contains(query, true))
        })
    }

    override suspend fun keywordHits(match: String): List<com.kaisarnajar.secondbrain.data.local.FtsHit> = emptyList()

    override suspend fun findByTitle(title: String): NoteEntity? =
        notesMap.values.filter { it.title.equals(title, true) }.maxByOrNull { it.timestamp }

    override fun observeLinksTo(id: Long, title: String): Flow<List<NoteEntity>> =
        flowOf(notesMap.values.filter { it.id != id && it.content.contains("[[$title]]", true) })

    override suspend fun linksTo(id: Long, title: String): List<NoteEntity> =
        notesMap.values.filter { it.id != id && it.content.contains("[[$title]]", true) }

    override suspend fun titlesMatching(typed: String): List<String> =
        notesMap.values.filter { it.title.isNotEmpty() && it.title.contains(typed, true) }.map { it.title }.take(8)

    override fun observeTagColumns(): Flow<List<String>> {
        return flowOf(notesMap.values.map { it.tags }.filter { it.isNotEmpty() })
    }

    override suspend fun insertNote(note: NoteEntity): Long {
        val id = if (note.id == 0L) (notesMap.size + 1).toLong() else note.id
        val entity = note.copy(id = id)
        notesMap[id] = entity
        return id
    }

    override suspend fun updateNote(note: NoteEntity) {
        notesMap[note.id] = note
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        notesMap[id]?.let { notesMap[id] = it.copy(pinned = pinned) }
    }

    override suspend fun deleteNoteById(id: Long) {
        notesMap.remove(id)
    }
}
