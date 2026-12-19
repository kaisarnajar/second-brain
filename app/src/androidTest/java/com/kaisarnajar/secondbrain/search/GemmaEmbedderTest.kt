package com.kaisarnajar.secondbrain.search

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.ai.AndroidDeviceInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.sqrt

/** Runs the real model; skipped when EmbeddingGemma 2 isn't on the phone. */
@RunWith(AndroidJUnit4::class)
class GemmaEmbedderTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val embedder = GemmaEmbedder(context, ModelManager(File(context.filesDir, "models"), AndroidDeviceInfo(context)))

    @After
    fun tearDown() = runBlocking { embedder.release() }

    private fun dot(a: FloatArray, b: FloatArray) = a.indices.sumOf { (a[it] * b[it]).toDouble() }

    @Test
    fun vectorsAreNormalizedAndCaptureMeaning() = runBlocking {
        assumeTrue("EmbeddingGemma 2 not installed", embedder.isAvailable())

        val docs = listOf(
            DocText("Car repair costs", "Paid the mechanic 300 for new brake pads and an oil change."),
            DocText("Birthday cake", "Mix flour, sugar, eggs and butter, then bake for 35 minutes."),
            DocText("Trip to Gulmarg", "Booked the gondola tickets and a hotel near the ski slopes.")
        )
        embedder.embedDocuments(docs.take(1)) // warm up: first call loads the model
        val start = System.nanoTime()
        val vectors = embedder.embedDocuments(docs)
        val perChunkMs = (System.nanoTime() - start) / 1e6 / docs.size
        val query = embedder.embedQuery("how much did I spend fixing the car")
        Log.i("GemmaEmbedderTest", "dims=${query.size} timePerChunk=${"%.1f".format(perChunkMs)} ms")

        assertEquals(GemmaEmbedder.DIMENSIONS, query.size)
        assertEquals(1.0, sqrt(dot(query, query)), 0.01)
        val scores = vectors.map { dot(query, it) }
        Log.i("GemmaEmbedderTest", "scores=$scores")
        assertTrue("car note should match best: $scores", scores[0] > scores[1] && scores[0] > scores[2])
    }
}
