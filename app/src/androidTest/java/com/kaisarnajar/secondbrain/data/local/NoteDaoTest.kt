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

    @Test
    fun foldersFilterNotesAndCountThem() = runBlocking {
        val folders = db.folderDao()
        val trips = folders.insert(FolderEntity(name = "Trips"))
        val all = dao.observeNotes(query = "", tag = "").first()
        folders.moveNote(all.first { it.title == "Gulmarg trip" }.id, trips)
        assertEquals(listOf("Gulmarg trip"), dao.observeNotes("", "", trips).first().map { it.title })
        assertEquals(2, dao.observeNotes("", "", NoteDao.FOLDER_NONE).first().size)
        assertEquals(3, dao.observeNotes("", "", NoteDao.FOLDER_ANY).first().size)
        assertEquals(listOf(FolderWithCount(trips, "Trips", 1)), folders.observeWithCounts().first())

        // Deleting the folder keeps its notes, now in no folder.
        folders.delete(trips)
        assertEquals(3, dao.observeNotes("", "", NoteDao.FOLDER_NONE).first().size)
        assertEquals(emptyList<FolderWithCount>(), folders.observeWithCounts().first())
    }

    @Test
    fun linksFindTheirNoteAndItsBacklinks() = runBlocking {
        val plan = dao.insertNote(NoteEntity(title = "Garden plan", content = "Beds by the wall"))
        dao.insertNote(NoteEntity(title = "Seeds", content = "For the [[garden PLAN]]: tomatoes"))
        dao.insertNote(NoteEntity(title = "Other", content = "Nothing about [[Garden plans]]"))
        assertEquals(plan, dao.findByTitle("GARDEN plan")?.id)
        assertEquals(listOf("Seeds"), dao.observeLinksTo(plan, "Garden plan").first().map { it.title })
        assertEquals(listOf("Garden plan"), dao.titlesMatching("plan").filter { it.startsWith("Garden") })
    }

    @Test
    fun keywordIndexRanksTitleWordsFirstAndFollowsEdits() = runBlocking {
        val inText = dao.insertNote(NoteEntity(title = "Weekend", content = "Took the bicycle out by the river"))
        val inTitle = dao.insertNote(NoteEntity(title = "Bicycle repairs", content = "Chain and brakes"))
        dao.insertNote(NoteEntity(title = "Cake", content = "Flour and eggs"))
        val index = com.kaisarnajar.secondbrain.search.KeywordIndex(dao)
        assertEquals(listOf(inTitle, inText), index.search("bicycle").map { it.noteId })
        assertEquals(listOf(inTitle), index.search("brake").map { it.noteId })
        dao.deleteNoteById(inTitle)
        assertEquals(listOf(inText), index.search("bicycle").map { it.noteId })
        assertEquals(emptyList<Long>(), index.search("\"what\" OR (").map { it.noteId })
    }
}
