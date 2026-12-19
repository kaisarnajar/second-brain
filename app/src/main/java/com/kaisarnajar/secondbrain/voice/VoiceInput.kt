package com.kaisarnajar.secondbrain.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Speech to text with Android's on-device recognizer, so the voice never leaves the phone.
 * Phones without one (before Android 12, or without the on-device service) get [available] false
 * and the app hides the mic. Use from the main thread.
 */
class VoiceInput(private val context: Context) {

    val available: Boolean = isOnDeviceAvailable(context)

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    /** How loud the voice is right now, from 0 (silence) to 1, while listening. */
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    /**
     * Starts listening. [onText] gets the words so far as they come, then the final words.
     * [onError] gets a message to show, or nothing if the user simply stopped.
     */
    fun start(
        onText: (String) -> Unit,
        onError: (String) -> Unit,
        language: String = "",
        /** Called once with the final words, when listening ends with something heard. */
        onDone: (String) -> Unit = {}
    ) {
        if (!available || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        cancel()
        val intent = recognizeIntent(language)
        val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                bestOf(partialResults)?.let(onText)
            }

            override fun onResults(results: Bundle?) {
                val words = bestOf(results)
                if (words != null) onText(words) else VoiceErrors.message(VoiceErrors.NO_MATCH)?.let(onError)
                finish()
                words?.let(onDone)
            }

            override fun onError(error: Int) {
                if (VoiceErrors.isLanguageMissing(error) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // Asks the phone to fetch speech for this language for next time.
                    runCatching { sr.triggerModelDownload(intent) }
                }
                VoiceErrors.message(error)?.let(onError)
                finish()
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                _level.value = VoiceErrors.level(rmsdB)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        _listening.value = true
        sr.startListening(intent)
    }

    /** Stops listening and keeps what was heard; the final words still arrive. */
    fun stop() {
        recognizer?.stopListening()
    }

    /** Stops and drops what was heard. */
    fun cancel() {
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
        _listening.value = false
        _level.value = 0f
    }

    private fun finish() {
        recognizer?.destroy()
        recognizer = null
        _listening.value = false
        _level.value = 0f
    }

    /**
     * Languages the phone can listen for without the internet: those already on it, then
     * those it can fetch. Gives null when the phone can't say (before Android 13).
     */
    fun languages(onResult: (VoiceLanguages?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !available) return onResult(null)
        val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        sr.checkRecognitionSupport(recognizeIntent(""), context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                val installed = (support.installedOnDeviceLanguages + support.pendingOnDeviceLanguages).distinct()
                onResult(VoiceLanguages(installed, support.supportedOnDeviceLanguages.filter { it !in installed }))
                sr.destroy()
            }

            override fun onError(error: Int) {
                onResult(null)
                sr.destroy()
            }
        })
    }

    /** Asks the phone to fetch speech for [language] (it does so itself, in the background). */
    fun download(language: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !available) return
        val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        runCatching { sr.triggerModelDownload(recognizeIntent(language)) }
        sr.destroy()
    }

    private fun recognizeIntent(language: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        if (language.isNotEmpty()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
    }

    private fun bestOf(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    companion object {
        fun isOnDeviceAvailable(context: Context): Boolean = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            // Android 12 has the on-device recognizer but no way to ask first; errors are shown if it's missing.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> true
            else -> false
        }
    }
}

/** Language tags the on-device recognizer has ([onPhone]) and can fetch ([canGet]). */
data class VoiceLanguages(val onPhone: List<String>, val canGet: List<String>) {
    companion object {
        /** "hi-IN" → "Hindi (India)", in the phone's own language. */
        fun displayName(tag: String): String =
            java.util.Locale.forLanguageTag(tag).let { it.getDisplayName(it).replaceFirstChar { c -> c.titlecase(it) } }
                .ifBlank { tag }
    }
}

/** What to tell the user when listening ends with an error. */
object VoiceErrors {
    // SpeechRecognizer.ERROR_* values, kept here so this can be unit tested.
    private const val NETWORK_TIMEOUT = 1
    private const val NETWORK = 2
    private const val AUDIO = 3
    private const val SERVER = 4
    private const val CLIENT = 5
    private const val SPEECH_TIMEOUT = 6
    const val NO_MATCH = 7
    private const val BUSY = 8
    private const val PERMISSIONS = 9
    private const val LANGUAGE_NOT_SUPPORTED = 12
    private const val LANGUAGE_UNAVAILABLE = 13

    fun isLanguageMissing(error: Int) = error == LANGUAGE_NOT_SUPPORTED || error == LANGUAGE_UNAVAILABLE

    /** Null when there's nothing to say, such as after the user cancels. */
    fun message(error: Int): String? = when (error) {
        CLIENT -> null
        NO_MATCH, SPEECH_TIMEOUT -> "Didn't catch that. Tap the mic and try again."
        AUDIO -> "Couldn't use the microphone."
        PERMISSIONS -> "Voice input needs the microphone permission."
        BUSY -> "Voice input is busy. Try again in a moment."
        LANGUAGE_NOT_SUPPORTED, LANGUAGE_UNAVAILABLE ->
            "Speech for your language isn't on this phone yet. Try again in a few minutes."
        NETWORK, NETWORK_TIMEOUT, SERVER -> "Voice input isn't available right now."
        else -> "Voice input stopped. Try again."
    }

    /**
     * The recognizer's loudness (about -2 dB in silence to 10 dB for clear speech) as 0..1,
     * for the level animation.
     */
    fun level(rmsdB: Float): Float = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)

    /** Puts spoken words after what was already typed. */
    fun join(typed: String, spoken: String): String = when {
        typed.isBlank() -> spoken
        spoken.isBlank() -> typed
        else -> typed.trimEnd() + " " + spoken
    }
}
