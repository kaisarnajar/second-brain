package com.kaisarnajar.secondbrain.voice

import android.Manifest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.math.sqrt

/**
 * Records the microphone as 16 kHz mono 16-bit PCM: into [pcmFile], to keep, and into
 * [live] at the same time, for the recognizer. Recording goes on even if [live] closes.
 */
class VoiceRecorder(private val pcmFile: File, private val live: OutputStream) {

    private val _level = MutableStateFlow(0f)
    /** How loud it is right now, 0 to 1. */
    val level: StateFlow<Float> = _level.asStateFlow()

    private val _millis = MutableStateFlow(0L)
    /** How long has been recorded. */
    val millis: StateFlow<Long> = _millis.asStateFlow()

    @Volatile private var running = false
    private var thread: Thread? = null

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun start() {
        val minBuffer = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuffer, CHUNK * 4)
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IOException("Couldn't use the microphone")
        }
        running = true
        record.startRecording()
        thread = Thread({
            val buffer = ByteArray(CHUNK)
            var liveOpen = true
            var bytes = 0L
            pcmFile.outputStream().buffered().use { file ->
                while (running) {
                    val n = record.read(buffer, 0, buffer.size)
                    if (n <= 0) continue
                    file.write(buffer, 0, n)
                    if (liveOpen) {
                        try { live.write(buffer, 0, n) } catch (e: IOException) { liveOpen = false }
                    }
                    bytes += n
                    _millis.value = bytes * 1000 / (RATE * 2)
                    _level.value = levelOf(buffer, n)
                }
            }
            record.stop()
            record.release()
            runCatching { live.close() } // Tells the recognizer the sound has ended.
            _level.value = 0f
        }, "voice-recorder").apply { start() }
    }

    /** Stops recording and waits until [pcmFile] is complete. */
    fun stop() {
        running = false
        thread?.join(2_000)
        thread = null
    }

    companion object {
        const val RATE = Transcriber.SAMPLE_RATE
        /** 100 ms of sound. */
        private const val CHUNK = RATE / 10 * 2

        /** Loudness of 16-bit samples as 0..1, on a decibel-like scale so speech fills it. */
        fun levelOf(buffer: ByteArray, length: Int): Float {
            var sum = 0.0
            val samples = length / 2
            if (samples == 0) return 0f
            for (i in 0 until samples) {
                val s = (buffer[2 * i].toInt() and 0xFF) or (buffer[2 * i + 1].toInt() shl 8)
                sum += s.toDouble() * s
            }
            val rms = sqrt(sum / samples) / 32768.0
            if (rms <= 0) return 0f
            val db = 20 * kotlin.math.log10(rms) // About -60 (quiet room) to -10 (loud voice).
            return ((db + 55) / 45).toFloat().coerceIn(0f, 1f)
        }
    }
}
