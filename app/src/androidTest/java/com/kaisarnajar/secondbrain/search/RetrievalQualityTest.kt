package com.kaisarnajar.secondbrain.search

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.ai.AndroidDeviceInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** End-to-end: index realistic notes with the real model, then search them. Skipped without the model. */
@RunWith(AndroidJUnit4::class)
class RetrievalQualityTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val embedder = GemmaEmbedder(context, ModelManager(File(context.filesDir, "models"), AndroidDeviceInfo(context)))

    @After
    fun tearDown() {
        runBlocking { embedder.release() }
        db.close()
    }

    private val notes = listOf(
        "Car service" to "Took the Swift to the garage. New brake pads and an oil change, total 4,200 rupees. Next service due in March.",
        "Banana bread" to "3 ripe bananas, 2 cups flour, 1 tsp baking soda, half cup sugar, 1 egg. Bake 50 minutes at 175C.",
        "Gulmarg trip" to "Booked the gondola for phase 2 on Saturday. Hotel near the ski slopes, check-in 2 pm. Pack gloves and boots.",
        "Meeting with Sara" to "Discussed the Q3 roadmap. Sara wants the export feature first. Follow up with design by Friday.",
        "Book ideas" to "Read Atomic Habits next, then Deep Work. Maybe a novel for the trip, something by Murakami.",
        "Workout plan" to "Monday push, Wednesday pull, Friday legs. Run 5 km on Sunday. Stretch every morning.",
        "Wifi password" to "The router is in the hall cupboard. Restart it if the internet drops; the admin page is 192.168.1.1.",
        "Plant care" to "Water the monstera once a week. The snake plant needs very little water. Move the basil to the window."
    )

    private val questions = listOf(
        "how much did I pay to fix the car" to "Car service",
        "what do I need to bake banana bread" to "Banana bread",
        "when is the gondola booked" to "Gulmarg trip",
        "what did Sara want built first" to "Meeting with Sara",
        "which book should I read next" to "Book ideas",
        "what is my exercise routine" to "Workout plan",
        "internet is not working" to "Wifi password",
        "how often should I water plants" to "Plant care",
        "quantum physics lecture" to null // nothing relevant
    )

    @Test
    fun findsTheRightNote() = runBlocking {
        assumeTrue(embedder.isAvailable())
        val dao = db.noteDao()
        notes.forEachIndexed { i, (t, c) -> dao.insertNote(NoteEntity(title = t, content = c, timestamp = i.toLong() + 1)) }
        NoteIndexer(dao, db.chunkDao(), embedder, Chunker()).indexStale()
        val retriever = Retriever(db.chunkDao(), embedder)
        val titles = dao.allNotesOnce().associate { it.id to it.title }

        var correct = 0
        for ((q, expected) in questions) {
            val ranked = retriever.notes(q, minScore = -1f)
            val line = ranked.take(3).joinToString { "${titles[it.noteId]}=${"%.3f".format(it.score)}" }
            Log.i("RetrievalQuality", "$q -> $line")
            if (expected != null && titles[ranked.first().noteId] == expected) correct++
            // With the real cut-off: the right note is found, and nothing for an unrelated question.
            val kept = retriever.notes(q).map { titles[it.noteId] }
            if (expected == null) assertEquals(emptyList<String>(), kept) else assertEquals(expected, kept.first())
        }
        assertEquals(questions.count { it.second != null }, correct)
    }

    /** Logs note-to-note scores so the related-notes cut-off can be checked. */
    @Test
    fun relatedScores() = runBlocking {
        assumeTrue(embedder.isAvailable())
        val dao = db.noteDao()
        val extra = listOf(
            "Brake noise" to "The car brakes squeak again when stopping. Ask the mechanic if the pads were fitted badly.",
            "Cookie recipe" to "Butter, sugar, flour, chocolate chips. Bake 12 minutes at 180C until golden."
        )
        (notes + extra).forEachIndexed { i, (t, c) -> dao.insertNote(NoteEntity(title = t, content = c, timestamp = i.toLong() + 1)) }
        NoteIndexer(dao, db.chunkDao(), embedder, Chunker()).indexStale()
        val retriever = Retriever(db.chunkDao(), embedder)
        val all = dao.allNotesOnce()
        val titles = all.associate { it.id to it.title }
        for (n in all) {
            val line = retriever.related(n.id, limit = 3, minScore = -1f).joinToString { "${titles[it.noteId]}=${"%.3f".format(it.score)}" }
            Log.i("RetrievalQuality", "related ${n.title} -> $line")
        }
        val car = all.first { it.title == "Car service" }.id
        assertEquals(listOf("Brake noise"), retriever.related(car).map { titles[it.noteId] })
        val bread = all.first { it.title == "Banana bread" }.id
        assertEquals(listOf("Cookie recipe"), retriever.related(bread).map { titles[it.noteId] })
    }
}
