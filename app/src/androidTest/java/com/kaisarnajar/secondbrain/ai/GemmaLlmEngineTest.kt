package com.kaisarnajar.secondbrain.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.ai.llm.GemmaLlmEngine
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Runs the real chat model; skipped when none is installed. */
@RunWith(AndroidJUnit4::class)
class GemmaLlmEngineTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val engine = GemmaLlmEngine(
        context,
        ModelManager(File(context.filesDir, "models"), AndroidDeviceInfo(context)),
        SettingsRepository(context),
        AndroidDeviceInfo(context)
    )

    @After
    fun tearDown() = runBlocking<Unit> { engine.release() }

    @Test
    fun answersAndStreams() = runBlocking<Unit> {
        assumeTrue(engine.isAvailable())
        val loadStart = System.currentTimeMillis()
        val pieces = engine.generate(
            system = "You answer in one short sentence.",
            prompt = "What is the capital of France?"
        ).toList()
        val answer = pieces.joinToString("")
        val ms = System.currentTimeMillis() - loadStart
        Log.i("GemmaLlmEngineTest", "backend=${engine.backendInUse} pieces=${pieces.size} total=${ms}ms answer=$answer")
        assertTrue(answer, answer.contains("Paris"))
        assertTrue("should stream in pieces", pieces.size > 1)

        // Second question: model already loaded. Measure speed on a longer answer.
        val start = System.currentTimeMillis()
        val long = engine.generate("Be helpful.", "List five fruits, one per line, with a short fact about each.").toList()
        val secs = (System.currentTimeMillis() - start) / 1000.0
        Log.i("GemmaLlmEngineTest", "pieces=${long.size} in ${"%.1f".format(secs)} s (~${"%.1f".format(long.size / secs)} pieces/s)")
    }

    @Test
    fun stoppingEarlyEndsTheAnswer() = runBlocking<Unit> {
        assumeTrue(engine.isAvailable())
        val firstThree = engine.generate("Be helpful.", "Write a long story about a cat.").take(3).toList()
        assertEquals(3, firstThree.size)
        // The model is free again right away.
        val next = engine.generate("Answer with one word.", "Say hello.").toList().joinToString("")
        assertTrue(next.isNotBlank())
    }
}
