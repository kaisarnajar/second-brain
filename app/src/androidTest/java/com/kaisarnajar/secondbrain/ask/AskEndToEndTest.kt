package com.kaisarnajar.secondbrain.ask

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.ai.AndroidDeviceInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.llm.GemmaLlmEngine
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import com.kaisarnajar.secondbrain.search.Chunker
import com.kaisarnajar.secondbrain.search.GemmaEmbedder
import com.kaisarnajar.secondbrain.search.NoteIndexer
import com.kaisarnajar.secondbrain.search.Retriever
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The whole Ask pipeline with the real models. Skipped unless both are installed. */
@RunWith(AndroidJUnit4::class)
class AskEndToEndTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val models = ModelManager(File(context.filesDir, "models"), AndroidDeviceInfo(context))
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val embedder = GemmaEmbedder(context, models)
    private val llm = GemmaLlmEngine(context, models, SettingsRepository(context), AndroidDeviceInfo(context))

    @After
    fun tearDown() = runBlocking<Unit> {
        embedder.release()
        llm.release()
        db.close()
    }

    @Test
    fun answersWithCitationsAndAdmitsWhenItDoesntKnow() = runBlocking<Unit> {
        assumeTrue(embedder.isAvailable() && llm.isAvailable())
        val dao = db.noteDao()
        listOf(
            "Car service" to "Took the Swift to the garage. New brake pads and an oil change, total 4,200 rupees. Next service due in March.",
            "Banana bread" to "3 ripe bananas, 2 cups flour, 1 tsp baking soda, half cup sugar, 1 egg. Bake 50 minutes at 175C.",
            "Meeting with Sara" to "Discussed the Q3 roadmap. Sara wants the export feature first. Follow up with design by Friday."
        ).forEachIndexed { i, (t, c) -> dao.insertNote(NoteEntity(title = t, content = c, timestamp = i + 1L)) }
        NoteIndexer(dao, db.chunkDao(), embedder, Chunker()).indexStale()
        val repo = AskRepository(dao, com.kaisarnajar.secondbrain.search.HybridSearch(Retriever(db.chunkDao(), embedder), com.kaisarnajar.secondbrain.search.KeywordIndex(dao), db.chunkDao()), llm)

        val start = System.currentTimeMillis()
        val answer = (repo.ask("How much did the car service cost?").toList().last() as AskEvent.Done).text
        Log.i("AskEndToEnd", "car (${System.currentTimeMillis() - start} ms): $answer")
        assertTrue(answer, answer.contains("4,200") || answer.contains("4200"))
        assertTrue(answer, answer.contains("[1]"))

        val sara = (repo.ask("What does Sara want first?").toList().last() as AskEvent.Done).text
        Log.i("AskEndToEnd", "sara: $sara")
        assertTrue(sara, sara.contains("export", ignoreCase = true))

        val unknown = (repo.ask("What is my passport number?").toList().last() as AskEvent.Done).text
        Log.i("AskEndToEnd", "unknown: $unknown")
        assertEquals(PromptBuilder.NOT_FOUND, unknown)
    }
}
