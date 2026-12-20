package com.kaisarnajar.secondbrain.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.llm.ChatTurn
import com.kaisarnajar.secondbrain.ask.AskEvent
import com.kaisarnajar.secondbrain.ask.AskRepository
import com.kaisarnajar.secondbrain.ask.AskScope
import com.kaisarnajar.secondbrain.ask.AskScopeRequests
import com.kaisarnajar.secondbrain.data.local.FolderDao
import com.kaisarnajar.secondbrain.data.local.FolderWithCount
import com.kaisarnajar.secondbrain.ask.ChatRepository
import com.kaisarnajar.secondbrain.ask.Reason
import com.kaisarnajar.secondbrain.ai.llm.LowMemoryException
import com.kaisarnajar.secondbrain.util.Sizes
import com.kaisarnajar.secondbrain.ask.SuggestedQuestions
import com.kaisarnajar.secondbrain.data.repository.NoteRepository
import com.kaisarnajar.secondbrain.data.local.ConversationSummary
import com.kaisarnajar.secondbrain.data.local.SourceCodec
import com.kaisarnajar.secondbrain.data.local.SourceRef
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What the answer is doing right now. */
enum class AnswerPhase { SEARCHING, READING, WRITING }

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val sources: List<SourceRef> = emptyList(),
    /** Still being written. */
    val live: Boolean = false,
    /** The user pressed Stop before it was finished. */
    val stopped: Boolean = false,
    val failed: Boolean = false,
    /** How long the answer took on the phone, for answers given in this session. */
    val seconds: Float? = null,
    /** Failed because memory was short; the question can be tried again anyway. */
    val lowMemory: Boolean = false
)

data class AskUiState(
    val conversationId: Long? = null,
    val messages: List<ChatMessage> = emptyList(),
    val phase: AnswerPhase? = null,
    /** How many notes the answer is reading, once known. */
    val readingNotes: Int = 0
) {
    val answering: Boolean get() = phase != null
}

@HiltViewModel
class AskViewModel @Inject constructor(
    private val ask: AskRepository,
    private val chats: ChatRepository,
    models: ModelManager,
    notes: NoteRepository,
    settings: SettingsRepository,
    folderDao: FolderDao,
    private val scopeRequests: AskScopeRequests
) : ViewModel() {

    /** Which notes answers come from. */
    private val _scope = MutableStateFlow<AskScope>(AskScope.All)
    val scope: StateFlow<AskScope> = _scope.asStateFlow()

    fun setScope(scope: AskScope) {
        _scope.value = scope
    }

    /** Set when a note's page asks to open Ask about that note. */
    val scopeRequested: StateFlow<AskScope?> = scopeRequests.pending

    /** "Ask about this note" from a note's page: a new chat about that note. */
    fun takeScopeRequest() {
        val requested = scopeRequests.take() ?: return
        if (requested != _scope.value || _state.value.messages.isNotEmpty()) newChat()
        _scope.value = requested
    }

    /** Folders and tags to choose from. */
    val folders: StateFlow<List<FolderWithCount>> = folderDao.observeWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tags: StateFlow<List<String>> = notes.observeAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The language voice questions are heard in; empty follows the phone. */
    val voiceLanguage: StateFlow<String> = settings.voiceLanguage
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** Whether a voice question is sent as soon as you stop speaking. */
    val voiceAutoSend: StateFlow<Boolean> = settings.voiceAutoSend
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Starter questions from the user's notes, shown on an empty chat. */
    val suggestions: StateFlow<List<String>> = notes.getAllNotes()
        .map { SuggestedQuestions.from(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(AskUiState())
    val state: StateFlow<AskUiState> = _state.asStateFlow()

    /** False until a chat model is on the phone. */
    val modelReady: StateFlow<Boolean> = models.statuses
        .map { models.activeChatModel(null, it) != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), models.activeChatModel(null) != null)

    private var answering: Job? = null

    /** Saved chats, newest first. */
    val history: StateFlow<List<ConversationSummary>> = chats.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(conversationId: Long) {
        if (_state.value.conversationId == conversationId) newChat()
        viewModelScope.launch { chats.delete(conversationId) }
    }

    /** Ask the last question again, loading the model even though memory looked short. */
    fun retryDespiteLowMemory() {
        val question = _state.value.messages.lastOrNull { it.fromUser }?.text ?: return
        ask.allowLowMemoryOnce()
        send(question)
    }

    fun send(question: String) {
        val text = question.trim()
        if (text.isEmpty() || _state.value.answering) return
        answering = viewModelScope.launch {
            val started = android.os.SystemClock.elapsedRealtime()
            val history = _state.value.messages.filter { !it.failed && it.text.isNotBlank() }
                .map { ChatTurn(it.fromUser, it.text) }
            val conversationId = _state.value.conversationId ?: chats.start(text)
            val questionId = chats.addQuestion(conversationId, text)
            val answerId = chats.addAnswer(conversationId)
            _state.update {
                it.copy(
                    conversationId = conversationId,
                    messages = it.messages + ChatMessage(questionId, true, text) + ChatMessage(answerId, false, "", live = true),
                    phase = AnswerPhase.SEARCHING,
                    readingNotes = 0
                )
            }

            var sources = emptyList<SourceRef>()
            var written = ""
            try {
                ask.ask(text, history, _scope.value).collect { event ->
                    when (event) {
                        AskEvent.Searching -> setPhase(AnswerPhase.SEARCHING)
                        is AskEvent.Sources -> {
                            sources = event.sources.map { SourceRef(it.number, it.noteId, it.title) }
                            _state.update { it.copy(readingNotes = sources.size) }
                        }
                        AskEvent.Thinking -> setPhase(AnswerPhase.READING)
                        is AskEvent.Answer -> {
                            written = event.text
                            setPhase(AnswerPhase.WRITING)
                            updateAnswer(answerId) { it.copy(text = written) }
                        }
                        is AskEvent.Done -> {
                            written = event.text
                            val seconds = (android.os.SystemClock.elapsedRealtime() - started) / 1000f
                            updateAnswer(answerId) { it.copy(text = written, sources = sources, live = false, seconds = seconds) }
                        }
                        is AskEvent.Failed -> {
                            written = when (event.reason) {
                                Reason.NO_CHAT_MODEL -> NO_MODEL
                                Reason.LOW_MEMORY -> event.lowMemory?.let(::lowMemoryMessage) ?: FAILED
                                Reason.ERROR -> FAILED
                            }
                            val lowMemory = event.reason == Reason.LOW_MEMORY
                            updateAnswer(answerId) { it.copy(text = written, live = false, failed = true, lowMemory = lowMemory) }
                        }
                    }
                }
                chats.saveAnswer(answerId, written, sources)
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Stopped: keep what was written so far.
                updateAnswer(answerId) { it.copy(text = written, sources = sources, live = false, stopped = true) }
                withContext(NonCancellable) { chats.saveAnswer(answerId, written, sources) }
                throw e
            } catch (e: Exception) {
                updateAnswer(answerId) { it.copy(text = FAILED, live = false, failed = true) }
                chats.saveAnswer(answerId, FAILED, emptyList())
            } finally {
                _state.update { it.copy(phase = null) }
            }
        }
    }

    /** Stops the answer being written. */
    fun stop() {
        answering?.cancel()
    }

    /** Starts a new, empty chat. */
    fun newChat() {
        stop()
        _state.value = AskUiState()
    }

    /** Opens a saved chat. */
    fun open(conversationId: Long) {
        stop()
        viewModelScope.launch {
            val messages = chats.messages(conversationId).map {
                ChatMessage(it.id, it.fromUser, it.text, SourceCodec.decode(it.sources))
            }
            _state.value = AskUiState(conversationId = conversationId, messages = messages)
        }
    }

    private fun setPhase(phase: AnswerPhase) {
        if (_state.value.phase != phase) _state.update { it.copy(phase = phase) }
    }

    private fun updateAnswer(id: Long, change: (ChatMessage) -> ChatMessage) {
        _state.update { s -> s.copy(messages = s.messages.map { if (it.id == id) change(it) else it }) }
    }

    companion object {
        const val NO_MODEL = "Ask needs the AI model. Set it up in Settings → AI models."

        fun lowMemoryMessage(e: LowMemoryException): String =
            "Not enough free memory for ${e.modelName} right now: ${Sizes.format(e.freeBytes)} free, " +
                "it needs about ${Sizes.format(e.neededBytes)}. Close a few apps and try again, " +
                "or pick a smaller model in Settings → AI models."
        const val FAILED = "Something went wrong while answering. Please try again."
    }
}
