package com.kaisarnajar.secondbrain.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import com.kaisarnajar.secondbrain.data.repository.ImportRepository
import com.kaisarnajar.secondbrain.data.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NoteRepository,
    private val importRepository: ImportRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = combine(_searchQuery, _selectedTag) { query, tag -> query to tag }
        .flatMapLatest { (query, tag) -> repository.observeNotes(query, tag) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allTags: StateFlow<List<String>> = repository.observeAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onTagSelected(tag: String?) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun importFile(uri: Uri, onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val noteId = importRepository.importUri(uri)
                onResult?.invoke(noteId != null)
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun togglePinned(note: NoteEntity) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.pinned)
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNoteById(id)
        }
    }

    /** Puts back a note removed with [deleteNote], keeping its id, pin and tags. */
    fun restoreNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.insertNote(note)
        }
    }

    fun saveNote(
        id: Long = 0,
        title: String,
        content: String,
        tags: List<String> = emptyList(),
        onComplete: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            if (title.isBlank() && content.isBlank()) {
                onComplete?.invoke()
                return@launch
            }
            if (id == 0L) {
                repository.insertNote(
                    NoteEntity(
                        title = title.ifBlank { "Untitled Note" },
                        content = content,
                        tags = NoteTags.encode(tags),
                        timestamp = System.currentTimeMillis()
                    )
                )
            } else {
                val existing = repository.getNoteById(id)
                    ?: NoteEntity(id = id, title = "", content = "")
                repository.updateNote(
                    existing.copy(
                        title = title.ifBlank { "Untitled Note" },
                        content = content,
                        tags = NoteTags.encode(tags),
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
            onComplete?.invoke()
        }
    }

    suspend fun getNoteById(id: Long): NoteEntity? {
        return repository.getNoteById(id)
    }

    fun addMockData() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val mockNotes = listOf(
                NoteEntity(
                    title = "🧠 Second Brain Architecture",
                    tags = ",android,architecture,",
                    content = "Second Brain is built with modern Android development standards (MAD): Jetpack Compose for UI, Hilt for DI, Room DB for local persistence, and Coroutines/Flow for reactive streaming. Everything runs 100% offline & private by design.",
                    timestamp = now - (1000 * 60 * 60 * 24 * 3)
                ),
                NoteEntity(
                    title = "⚡ Local RAG & Vector Search Ideas",
                    tags = ",ai,ideas,",
                    content = "Retrieval-Augmented Generation (RAG) works by converting notes into text embeddings. When a user asks a question, we compute the question vector, retrieve top-K relevant chunks via cosine similarity, and synthesize an accurate answer on-device.",
                    timestamp = now - (1000 * 60 * 60 * 24 * 2)
                ),
                NoteEntity(
                    title = "📚 Book Highlights - Deep Work",
                    tags = ",books,productivity,",
                    content = "1. Deep work is essential to wring maximum value out of your intellectual capacity.\n2. High-Quality Work Produced = (Time Spent) x (Intensity of Focus).\n3. Embrace focus and minimize constant digital distractions.",
                    timestamp = now - (1000 * 60 * 60 * 24 * 1)
                ),
                NoteEntity(
                    title = "🛒 Weekend Tech Shopping List",
                    tags = ",shopping,",
                    content = "- Ergonomic Mechanical Keyboard\n- High Precision Wireless Mouse\n- 4K External Monitor Stand\n- USB-C Multi-port Hub",
                    timestamp = now - (1000 * 60 * 60 * 5)
                ),
                NoteEntity(
                    title = "💡 Product Ideas & Roadmap",
                    tags = ",ideas,roadmap,",
                    content = "- Support Markdown preview and syntax highlighting in note editor.\n- Integrate local ML Kit text recognition for photo imports.\n- Export notes as JSON / Markdown backup archive.",
                    timestamp = now
                )
            )
            mockNotes.forEach { note ->
                repository.insertNote(note)
            }
        }
    }
}

