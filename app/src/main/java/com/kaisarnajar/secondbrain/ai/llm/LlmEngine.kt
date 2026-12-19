package com.kaisarnajar.secondbrain.ai.llm

import kotlinx.coroutines.flow.Flow

/** One earlier turn of a chat, given to the model as context. */
data class ChatTurn(val fromUser: Boolean, val text: String)

/** How sure-footed or creative the answer should be. */
enum class Style(val temperature: Double) {
    /** Answers from notes: stay close to the text. */
    FACTUAL(0.2),
    /** Titles, tags, summaries: a little freedom. */
    BALANCED(0.6)
}

/** A local chat model that streams its answer. */
interface LlmEngine {

    /** True when a chat model is on the phone. */
    fun isAvailable(): Boolean

    /**
     * Streams the answer to [prompt] as it's written, piece by piece. Cancelling the
     * collector stops the model.
     */
    fun generate(
        system: String,
        prompt: String,
        history: List<ChatTurn> = emptyList(),
        style: Style = Style.FACTUAL
    ): Flow<String>

    /** Frees the model's memory; it loads again on next use. */
    suspend fun release()

    /** Load the model next time even if memory looks short; the user chose to try anyway. */
    fun allowLowMemoryOnce() {}
}

class NoChatModelException : IllegalStateException("No chat model on this phone yet")

/** Too little free memory to load [modelName] now: [freeBytes] free, about [neededBytes] needed. */
class LowMemoryException(val modelName: String, val freeBytes: Long, val neededBytes: Long) :
    IllegalStateException("Not enough free memory to load $modelName")
