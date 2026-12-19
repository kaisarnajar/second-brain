package com.kaisarnajar.secondbrain.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: NoteDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        dao = db.noteDao()
        runBlocking {
            dao.insertNote(NoteEntity(title = "Gulmarg trip", content = "gondola", tags = ",travel,kashmir,", timestamp = 3))
            dao.insertNote(NoteEntity(title = "Work plan", content = "travel budget", tags = ",work,", timestamp = 2))
            dao.insertNote(NoteEntity(title = "Travel tips", content = "pack light", tags = ",travel,", timestamp = 1))
        }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun filtersByTag() = runBlocking {
        val titles = dao.observeNotes(query = "", tag = "travel").first().map { it.title }
        assertEquals(listOf("Gulmarg trip", "Travel tips"), titles)
    }

    @Test
    fun tagMatchIsExactNotPrefix() = runBlocking {
        assertEquals(0, dao.observeNotes(query = "", tag = "trav").first().size)
    }

    @Test
    fun combinesTagAndText() = runBlocking {
        val titles = dao.observeNotes(query = "gondola", tag = "travel").first().map { it.title }
        assertEquals(listOf("Gulmarg trip"), titles)
    }

    @Test
    fun emptyFiltersReturnEverything() = runBlocking {
        assertEquals(3, dao.observeNotes(query = "", tag = "").first().size)
    }
}
