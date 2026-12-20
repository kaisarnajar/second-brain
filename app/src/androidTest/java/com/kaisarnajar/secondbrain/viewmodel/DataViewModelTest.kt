package com.kaisarnajar.secondbrain.viewmodel

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.ConversationEntity
import com.kaisarnajar.secondbrain.data.local.MessageEntity
import com.kaisarnajar.secondbrain.data.AttachmentStore
import com.kaisarnajar.secondbrain.data.DataEraser
import com.kaisarnajar.secondbrain.ai.AndroidDeviceInfo
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.llm.ChatTurn
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import com.kaisarnajar.secondbrain.ai.llm.Style
import com.kaisarnajar.secondbrain.search.DocText
import com.kaisarnajar.secondbrain.search.Embedder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertTrue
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
    private val modelsDir = File(context.cacheDir, "erase-test-models")
    /** Stands in for the app's files folder, so the test never touches real originals. */
    private val filesDir = File(context.cacheDir, "erase-test-files")

    private object NoLlm : LlmEngine {
        override fun isAvailable() = false
        override fun generate(system: String, prompt: String, history: List<ChatTurn>, style: Style): Flow<String> = emptyFlow()
        override suspend fun release() {}
    }

    private object NoEmbedder : Embedder {
        override val modelId = "none"
        override fun isAvailable() = false
        override suspend fun embedDocuments(docs: List<DocText>) = emptyList<FloatArray>()
        override suspend fun embedQuery(query: String) = FloatArray(0)
    }

    /** Each database gets its own stand-in files folder. */
    private fun store(db: AppDatabase): AttachmentStore {
        val dir = File(filesDir, if (db === source) "source" else "target")
        return AttachmentStore(context, db.attachmentDao(), dir, File(dir, "cache")) { ByteArray(32) { 3 } }
    }

    private fun viewModel(db: AppDatabase) = DataViewModel(
        context,
        db.noteDao(),
        DataEraser(
            db.noteDao(), db.chunkDao(), db.conversationDao(), ModelManager(modelsDir, AndroidDeviceInfo(context)), NoLlm, NoEmbedder,
            store(db), db.folderDao()
        ),
        store(db),
        db.folderDao()
    )

    @After
    fun tearDown() {
        source.close()
        target.close()
        file.delete()
        modelsDir.deleteRecursively()
        filesDir.deleteRecursively()
    }

    @Test
    fun backUpThenRestoreSkipsDuplicates() = runBlocking<Unit> {
        source.noteDao().insertNote(NoteEntity(title = "Car", content = "Brakes 4,200", tags = ",car,"))
        val cake = source.noteDao().insertNote(NoteEntity(title = "Cake", content = "Flour", pinned = true))
        val photo = File(filesDir, "cake.jpg").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(7, 7)) }
        store(source).addFile(cake, photo, "cake.jpg", "image/jpeg")
        target.noteDao().insertNote(NoteEntity(title = "Car", content = "Brakes 4,200"))
        val uri = Uri.fromFile(file)

        val backup = withContext(Dispatchers.Main) { viewModel(source) }
        withContext(Dispatchers.Main) { backup.backUp(uri, withOriginals = true) }
        assertEquals("Backed up 2 notes and 1 original", backup.messages.first())

        val restore = withContext(Dispatchers.Main) { viewModel(target) }
        withContext(Dispatchers.Main) { restore.restore(uri) }
        assertEquals("Restored 1 note · 1 already here", restore.messages.first())
        val titles = target.noteDao().allNotesOnce().map { it.title to it.pinned }.toSet()
        assertEquals(setOf("Car" to false, "Cake" to true), titles)
        val restoredPhoto = store(target).all().single()
        assertEquals("cake.jpg", restoredPhoto.fileName)
        assertEquals(listOf<Byte>(7, 7), store(target).openStream(restoredPhoto).use { it.readBytes() }.toList())
        assertTrue("Kept encrypted", com.kaisarnajar.secondbrain.security.FileCipher.isEncrypted(store(target).fileOf(restoredPhoto)))
    }

    @Test
    fun eraseDeletesNotesAndChatsAndOptionallyModels() = runBlocking<Unit> {
        source.noteDao().insertNote(NoteEntity(title = "Car", content = "x"))
        val chat = source.conversationDao().insertConversation(ConversationEntity(title = "q", createdAt = 1, updatedAt = 1))
        source.conversationDao().insertMessage(MessageEntity(conversationId = chat, fromUser = true, text = "q", createdAt = 1))
        val model = ModelCatalog.EMBEDDING_GEMMA
        File(modelsDir, model.id).apply { mkdirs() }.resolve(model.files.single().fileName).writeText("fake")

        val vm = withContext(Dispatchers.Main) { viewModel(source) }
        withContext(Dispatchers.Main) { vm.eraseAll(models = false) }
        assertEquals("Erased all notes and chats", vm.messages.first())
        assertEquals(0, source.noteDao().allNotesOnce().size)
        assertEquals(0, source.conversationDao().observeConversations().first().size)
        assertTrue(File(modelsDir, model.id).exists())

        withContext(Dispatchers.Main) { vm.eraseAll(models = true) }
        assertEquals("Erased all notes, chats and AI models", vm.messages.first())
        assertTrue(!File(modelsDir, model.id).resolve(model.files.single().fileName).exists())
    }
}
