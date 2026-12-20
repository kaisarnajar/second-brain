package com.kaisarnajar.secondbrain.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.AttachmentEntity
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.security.FileCipher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Originals are stored encrypted and read back plain. Uses its own folders, not the app's. */
@RunWith(AndroidJUnit4::class)
class AttachmentStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val dir = File(context.cacheDir, "attachment-store-test")
    private val store = AttachmentStore(context, db.attachmentDao(), dir, File(dir, "cache")) { ByteArray(32) { 5 } }
    private val words = "Water the tomatoes every morning. ".repeat(5000).toByteArray()

    @Before
    fun notes() = runBlocking<Unit> {
        db.noteDao().insertNote(NoteEntity(id = 1, title = "Garden", content = ""))
        db.noteDao().insertNote(NoteEntity(id = 2, title = "Old", content = ""))
    }

    @After
    fun clean() {
        db.close()
        dir.deleteRecursively()
    }

    @Test
    fun keptEncryptedAndReadBackPlain() = runBlocking<Unit> {
        val source = File(dir, "garden.txt").apply { parentFile?.mkdirs(); writeBytes(words) }
        val row = store.addFile(1, source, "garden.txt", "text/plain")!!
        assertEquals(words.size.toLong(), row.sizeBytes)
        val stored = store.fileOf(row)
        assertTrue(FileCipher.isEncrypted(stored))
        assertFalse(stored.readText(Charsets.ISO_8859_1).contains("tomatoes"))
        assertArrayEquals(words, store.openStream(row).use { it.readBytes() })
        val copy = store.plainCopy(row)!!
        assertArrayEquals(words, copy.readBytes())
        store.emptyTrash()
        assertFalse("Plain copies go at the next start", copy.exists())
    }

    @Test
    fun originalsKeptBeforeEncryptionGetEncrypted() = runBlocking<Unit> {
        val path = "attachments/2/old.txt"
        File(dir, path).apply { parentFile?.mkdirs(); writeBytes(words) }
        val id = db.attachmentDao().insert(AttachmentEntity(noteId = 2, fileName = "old.txt", mimeType = "text/plain", sizeBytes = words.size.toLong(), path = path, createdAt = 0))
        val row = db.attachmentDao().all().single { it.id == id }
        assertArrayEquals("Plain files still read", words, store.openStream(row).use { it.readBytes() })
        assertEquals(1, store.encryptExisting())
        assertTrue(FileCipher.isEncrypted(store.fileOf(row)))
        assertArrayEquals(words, store.openStream(row).use { it.readBytes() })
        assertEquals("Nothing left to do", 0, store.encryptExisting())
    }
}
