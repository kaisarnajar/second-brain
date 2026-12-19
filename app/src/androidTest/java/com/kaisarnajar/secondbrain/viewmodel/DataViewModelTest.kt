package com.kaisarnajar.secondbrain.viewmodel

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Backup and restore through a real content URI, without the system file picker. */
@RunWith(AndroidJUnit4::class)
class DataViewModelTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val target = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val file = File(context.cacheDir, "backup-test.zip")

    @After
    fun tearDown() {
        source.close()
        target.close()
        file.delete()
    }

    @Test
    fun backUpThenRestoreSkipsDuplicates() = runBlocking<Unit> {
        source.noteDao().insertNote(NoteEntity(title = "Car", content = "Brakes 4,200", tags = ",car,"))
        source.noteDao().insertNote(NoteEntity(title = "Cake", content = "Flour", pinned = true))
        target.noteDao().insertNote(NoteEntity(title = "Car", content = "Brakes 4,200"))
        val uri = Uri.fromFile(file)

        val backup = withContext(Dispatchers.Main) { DataViewModel(context, source.noteDao()) }
        withContext(Dispatchers.Main) { backup.backUp(uri) }
        assertEquals("Backed up 2 notes", backup.messages.first())

        val restore = withContext(Dispatchers.Main) { DataViewModel(context, target.noteDao()) }
        withContext(Dispatchers.Main) { restore.restore(uri) }
        assertEquals("Restored 1 note · 1 already here", restore.messages.first())
        val titles = target.noteDao().allNotesOnce().map { it.title to it.pinned }.toSet()
        assertEquals(setOf("Car" to false, "Cake" to true), titles)
    }
}
