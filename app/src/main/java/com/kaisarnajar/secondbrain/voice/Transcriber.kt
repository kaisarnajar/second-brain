package com.kaisarnajar.secondbrain.voice

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi

/**
 * Turns a stream of sound into text with the phone's on-device recognizer, for as long as
 * the stream lasts (not only one sentence). The sound is 16 kHz mono 16-bit PCM, read from
 * [source]; closing its other end finishes the text. Use from the main thread. Android 13+.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class Transcriber(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    fun start(
        source: ParcelFileDescriptor,
        language: String,
        /** All the words so far, including the sentence being heard. */
        onText: (String) -> Unit,
        /** All the words, once the stream has ended. */
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        cancel()
        val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = sr
        val heard = StringBuilder()
        var finished = false
        fun joined(extra: String?) = listOfNotNull(heard.toString().trim().ifEmpty { null }, extra?.trim()?.ifEmpty { null })
            .joinToString(" ")

        fun finish() {
            if (finished) return
            finished = true
            onDone(joined(null))
            sr.destroy()
            if (recognizer === sr) recognizer = null
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) = onText(joined(best(partialResults)))

            override fun onSegmentResults(segmentResults: Bundle) {
                best(segmentResults)?.let { heard.append(' ').append(it) }
                onText(joined(null))
            }

            override fun onEndOfSegmentedSession() = finish()

            // Recognizers without segments give one result at the end.
            override fun onResults(results: Bundle?) {
                best(results)?.let { heard.append(' ').append(it) }
                finish()
            }

            override fun onError(error: Int) {
                if (finished) return
                if (heard.isNotBlank() || error == VoiceErrors.NO_MATCH) {
                    finish() // Keep what was heard; silence at the end is fine.
                } else {
                    finished = true
                    VoiceErrors.message(error)?.let(onError) ?: onDone("")
                    sr.destroy()
                    if (recognizer === sr) recognizer = null
                }
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            if (language.isNotEmpty()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SAMPLE_RATE)
            // Keep going through pauses until the sound stream ends.
            putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
        }
        sr.startListening(intent)
    }

    fun cancel() {
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    private fun best(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    companion object {
        const val SAMPLE_RATE = 16_000
    }
}
