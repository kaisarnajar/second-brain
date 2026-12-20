package com.kaisarnajar.secondbrain.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kaisarnajar.secondbrain.security.DatabaseKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Moves a plain notes database to an encrypted one. Uses its own files, not the app's notes. */
@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "encryption-test-db"
    private val file get() = context.getDatabasePath(name)
    private val keyFile get() = File(context.cacheDir, "encryption-test.key")

    @Before
    @After
    fun clean() {
        for (s in listOf("", "-wal", "-shm", "-journal", ".encrypting")) File(file.path + s).delete()
        keyFile.delete()
    }

    private fun room(passphrase: ByteArray?) =
        Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(*ALL_MIGRATIONS).apply {
            if (passphrase != null) openHelperFactory(SupportOpenHelperFactory(passphrase))
        }.build()

    @Test
    fun plainNotesSurviveEncryption() = runBlocking<Unit> {
        room(null).apply {
            noteDao().insertNote(NoteEntity(title = "Garden", content = "Water the tomatoes every morning"))
            noteDao().insertNote(NoteEntity(title = "Books", content = "Deep Work"))
            close()
        }
        assertEquals(DatabaseEncryption.State.PLAIN, DatabaseEncryption.stateOf(file))

        val passphrase = DatabaseKey.passphrase(DatabaseKey(keyFile).get())
        assertTrue(DatabaseEncryption.encrypt(file, passphrase))
        assertEquals(DatabaseEncryption.State.ENCRYPTED, DatabaseEncryption.stateOf(file))
        assertFalse("The words are no longer readable in the file", file.readText(Charsets.ISO_8859_1).contains("tomatoes"))
        assertFalse("Second run does nothing", DatabaseEncryption.encrypt(file, passphrase))

        // The same key, read back from its sealed file, opens it with every note there.
        val again = DatabaseKey.passphrase(DatabaseKey(keyFile).get())
        room(again).apply {
            val notes = noteDao().getAllNotes().first()
            assertEquals(setOf("Garden", "Books"), notes.map { it.title }.toSet())
            close()
        }
    }

    @Test
    fun wrongKeyCannotOpen() = runBlocking<Unit> {
        val passphrase = DatabaseKey.passphrase(DatabaseKey(keyFile).get())
        room(passphrase).apply { noteDao().insertNote(NoteEntity(title = "Secret", content = "x")); close() }
        val wrong = DatabaseKey.passphrase(ByteArray(32) { 7 })
        try {
            room(wrong).apply { noteDao().getNoteById(1); close() }
            fail("Opened with the wrong key")
        } catch (_: Exception) {
        }
    }
}
