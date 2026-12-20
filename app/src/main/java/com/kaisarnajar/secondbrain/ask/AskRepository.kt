package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.ai.llm.ChatTurn
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import com.kaisarnajar.secondbrain.ai.llm.LowMemoryException
import com.kaisarnajar.secondbrain.ai.llm.NoChatModelException
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.search.Retriever
import com.kaisarnajar.secondbrain.search.KeywordIndex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** What happens while a question is answered, in order. */
sealed interface AskEvent {
    /** Looking through the notes. */
    data object Searching : AskEvent
    /** The notes the answer will be based on (may be empty). */
    data class Sources(val sources: List<Source>) : AskEvent
    /** The model is loading or reading the notes; nothing written yet. */
    data object Thinking : AskEvent
    /** The answer so far. */
    data class Answer(val text: String) : AskEvent
    data class Done(val text: String) : AskEvent
    data class Failed(val reason: Reason, val lowMemory: LowMemoryException? = null) : AskEvent
}

enum class Reason { NO_CHAT_MODEL, LOW_MEMORY, ERROR }

/** Answers questions from the user's notes, on the phone. */
class AskRepository @Inject constructor(
    private val notes: NoteDao,
    private val retriever: Retriever,
    private val llm: LlmEngine,
    private val keywords: KeywordIndex
) {
    private val prompts = PromptBuilder()

    fun isAvailable(): Boolean = llm.isAvailable()

    /** The user chose to load the model even though memory looks short. */
    fun allowLowMemoryOnce() = llm.allowLowMemoryOnce()

    fun ask(question: String, history: List<ChatTurn> = emptyList()): Flow<AskEvent> = flow {
        if (!llm.isAvailable()) {
            emit(AskEvent.Failed(Reason.NO_CHAT_MODEL))
            return@flow
        }
        emit(AskEvent.Searching)
        val excerpts = find(searchText(question, history))
        val prompt = prompts.build(question, excerpts)
        emit(AskEvent.Sources(prompt.sources))

        // Nothing relevant: say so rather than let the model guess.
        if (prompt.sources.isEmpty()) {
            emit(AskEvent.Done(PromptBuilder.NOT_FOUND))
            return@flow
        }

        emit(AskEvent.Thinking)
        val answer = StringBuilder()
        try {
            llm.generate(prompt.system, prompt.user, history.takeLast(MAX_HISTORY_TURNS)).collect { piece ->
                answer.append(piece)
                emit(AskEvent.Answer(answer.toString()))
            }
        } catch (e: NoChatModelException) {
            emit(AskEvent.Failed(Reason.NO_CHAT_MODEL))
            return@flow
        } catch (e: LowMemoryException) {
            emit(AskEvent.Failed(Reason.LOW_MEMORY, e))
            return@flow
        }
        emit(AskEvent.Done(answer.toString().trim()))
    }

    /** A short follow-up ("and when?") is searched together with the question before it. */
    private fun searchText(question: String, history: List<ChatTurn>): String {
        val previous = history.lastOrNull { it.fromUser }?.text
        val short = question.trim().split(Regex("\\s+")).size < FOLLOW_UP_WORDS
        return if (short && previous != null) "$previous $question" else question
    }

    private suspend fun find(text: String): List<Excerpt> {
        val all = notes.allNotesOnce().associateBy { it.id }
        if (retriever.isAvailable()) {
            val found = runCatching { retriever.passages(text, limit = MAX_PASSAGES) }.getOrNull()
            if (found != null) {
                return found.mapNotNull { p -> all[p.noteId]?.let { Excerpt(it.id, it.title, p.text) } }
            }
        }
        // Without the search model: the notes the keyword index ranks highest.
        return keywords.search(text, limit = 3).mapNotNull { match ->
            all[match.noteId]?.let { Excerpt(it.id, it.title, it.content.take(2_000)) }
        }
    }

    private companion object {
        const val MAX_PASSAGES = 6
        const val MAX_HISTORY_TURNS = 4
        const val FOLLOW_UP_WORDS = 6
    }
}
