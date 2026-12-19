package com.kaisarnajar.secondbrain.voice

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Feeds a spoken WAV file (16 kHz mono, pushed to the app's cache as voice-test.wav) to the
 * on-device recognizer, the way a voice note does with the microphone.
 */
class TranscriberTest {

    @Test
    fun transcribesSpokenAudio() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val wav = File(context.cacheDir, "voice-test.wav")
        assumeTrue("Push voice-test.wav first", wav.exists())
        // The sound starts after the "data" chunk header, wherever that is.
        val pcm = wav.readBytes().let { bytes ->
            val at = String(bytes, Charsets.ISO_8859_1).indexOf("data")
            bytes.copyOfRange(at + 8, bytes.size)
        }

        val (read, write) = ParcelFileDescriptor.createPipe()
        val done = CountDownLatch(1)
        var text = ""
        var error: String? = null
        instrumentation.runOnMainSync {
            Transcriber(context).start(read, "", onText = {}, onDone = { text = it; done.countDown() }, onError = { error = it; done.countDown() })
        }
        // Real time, like a microphone: 100 ms of sound every 100 ms.
        ParcelFileDescriptor.AutoCloseOutputStream(write).use { out ->
            pcm.toList().chunked(3200).forEach { out.write(it.toByteArray()); Thread.sleep(100) }
        }
        assertTrue("Timed out", done.await(30, TimeUnit.SECONDS))
        println("TRANSCRIPT: $text ERROR: $error")
        assertTrue("Got: '$text', error: $error", text.contains("garden", ignoreCase = true))
    }
}
