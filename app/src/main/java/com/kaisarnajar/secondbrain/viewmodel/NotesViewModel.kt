package com.kaisarnajar.secondbrain.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.FolderDao
import com.kaisarnajar.secondbrain.data.local.FolderEntity
import com.kaisarnajar.secondbrain.data.local.FolderNames
import com.kaisarnajar.secondbrain.data.local.FolderWithCount
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.util.NoteLinks
import com.kaisarnajar.secondbrain.data.local.NoteTags
import com.kaisarnajar.secondbrain.data.AttachmentStore
import com.kaisarnajar.secondbrain.data.local.AttachmentEntity
import com.kaisarnajar.secondbrain.data.repository.ImportRepository
import com.kaisarnajar.secondbrain.data.repository.LargePdf
import com.kaisarnajar.secondbrain.util.DocumentParser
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.kaisarnajar.secondbrain.search.IndexStatus
import com.kaisarnajar.secondbrain.search.SearchIndex
import com.kaisarnajar.secondbrain.search.Retriever
import com.kaisarnajar.secondbrain.search.HybridSearch
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.llm.NoteAi
import com.kaisarnajar.secondbrain.ai.llm.TitleAndTags
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NoteRepository,
    private val importRepository: ImportRepository,
    searchIndex: SearchIndex,
    private val retriever: Retriever,
    private val hybridSearch: HybridSearch,
    private val askScopeRequests: com.kaisarnajar.secondbrain.ask.AskScopeRequests,
    private val noteAi: NoteAi,
    models: ModelManager,
    private val attachmentStore: AttachmentStore,
    settings: com.kaisarnajar.secondbrain.data.settings.SettingsRepository,
    private val folderDao: FolderDao
) : ViewModel() {

    /** Folders A to Z with their note counts. */
    val folders: StateFlow<List<FolderWithCount>> = folderDao.observeWithCounts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** How many notes are in no folder. */
    val looseCount: StateFlow<Int> = folderDao.observeLooseCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Folder names by id, to show which folder a note is in. */
    val folderNames: StateFlow<Map<Long, String>> = folders
        .map { list -> list.associate { it.id to it.name } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The folder the home screen shows: [NoteDao.FOLDER_ANY], [NoteDao.FOLDER_NONE] or an id. */
    private val _selectedFolder = MutableStateFlow(NoteDao.FOLDER_ANY)
    val selectedFolder: StateFlow<Long> = _selectedFolder.asStateFlow()

    fun onFolderSelected(folder: Long) {
        _selectedFolder.value = folder
    }

    /** Makes a folder. Returns its id, or null with the reason shown to the user. */
    suspend fun createFolder(name: String): Result<Long> {
        val clean = FolderNames.clean(name)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Give the folder a name."))
        if (folderDao.byName(clean) != null) return Result.failure(IllegalArgumentException("There's already a folder called “$clean”."))
        return Result.success(folderDao.insert(FolderEntity(name = clean)))
    }

    /** Renames a folder. Returns the reason when it can't. */
    suspend fun renameFolder(id: Long, name: String): Result<Unit> {
        val clean = FolderNames.clean(name)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Give the folder a name."))
        val same = folderDao.byName(clean)
        if (same != null && same.id != id) return Result.failure(IllegalArgumentException("There's already a folder called “$clean”."))
        folderDao.rename(id, clean)
        return Result.success(Unit)
    }

    /** Deletes a folder; its notes stay, in no folder. */
    fun deleteFolder(id: Long) {
        viewModelScope.launch {
            folderDao.delete(id)
            if (_selectedFolder.value == id) _selectedFolder.value = NoteDao.FOLDER_ANY
        }
    }

    /** Notes that link to this one with `[[its title]]`. */
    fun backlinks(note: NoteEntity): Flow<List<NoteEntity>> =
        if (note.title.isBlank()) flowOf(emptyList()) else repository.observeLinksTo(note.id, note.title)

    /** Where a `[[title]]` link leads, if there's a note with that title. */
    suspend fun noteTitled(title: String): NoteEntity? = repository.findByTitle(title)

    /** Titles to offer while a link is being typed, leaving out the note being written. */
    suspend fun linkSuggestions(typed: String, exceptTitle: String): List<String> =
        repository.titlesMatching(typed).filterNot { it.equals(exceptTitle.trim(), ignoreCase = true) }.distinctBy { it.lowercase() }

    /** Makes an empty note for a link that leads nowhere yet. Gives its id. */
    suspend fun createLinkedNote(title: String): Long =
        repository.insertNote(NoteEntity(title = title.trim().take(NoteLinks.MAX_TITLE), content = "", timestamp = System.currentTimeMillis()))

    /** Puts a note in a folder, or in none with null. */
    fun moveNote(noteId: Long, folderId: Long?) {
        viewModelScope.launch { folderDao.moveNote(noteId, folderId) }
    }

    /** Set by the widget or a shortcut: open the voice note recorder on the home screen. */
    private val _voiceNoteRequested = MutableStateFlow(false)
    val voiceNoteRequested: StateFlow<Boolean> = _voiceNoteRequested.asStateFlow()

    fun requestVoiceNote() {
        _voiceNoteRequested.value = true
    }

    fun voiceNoteRequestHandled() {
        _voiceNoteRequested.value = false
    }

    /** The language voice notes are heard in; empty follows the phone. */
    val voiceLanguage: StateFlow<String> = settings.voiceLanguage
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** The original files kept with [noteId]. */
    fun attachments(noteId: Long): Flow<List<AttachmentEntity>> = attachmentStore.observeForNote(noteId)

    /** A plain copy of a kept original, to show it or open it in another app. */
    suspend fun plainCopy(attachment: AttachmentEntity): java.io.File? = attachmentStore.plainCopy(attachment)

    /**
     * Saves a voice note: the words as the note, the recording ([pcm], deleted after) kept
     * with it as a small .m4a. Gives the new note's id.
     */
    suspend fun saveVoiceNote(text: String, pcm: java.io.File, recordedAt: Long): Long {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US).format(java.util.Date(recordedAt))
        val id = repository.insertNote(
            NoteEntity(
                title = com.kaisarnajar.secondbrain.voice.VoiceNotes.title(text, recordedAt),
                content = text.ifBlank { "_No words were heard. The recording is kept with this note._" },
                source = "Voice note",
                timestamp = System.currentTimeMillis(),
                createdAt = recordedAt
            )
        )
        val m4a = java.io.File(pcm.parentFile, "voice-note-$stamp.m4a")
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.kaisarnajar.secondbrain.voice.AudioEncoder.pcmToM4a(pcm, m4a)
            }
            attachmentStore.addFile(id, m4a, m4a.name, "audio/mp4")
        } catch (e: Exception) {
            android.util.Log.w("NotesViewModel", "Couldn't keep the recording", e)
        } finally {
            pcm.delete()
            m4a.delete()
        }
        return id
    }


    /** True when a chat model is on the phone, so AI actions can be offered. */
    val aiAvailable: StateFlow<Boolean> = models.statuses
        .map { models.activeChatModel(null, it) != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), models.activeChatModel(null) != null)

    /** The summary so far; cancelling the collector stops the model. */
    fun summarize(note: NoteEntity): Flow<String> = noteAi.summarize(note.title, note.content)

    /** Asks Gemma for a title and tags, preferring tags already in use. */
    suspend fun suggestTitleAndTags(title: String, content: String): TitleAndTags =
        noteAi.suggestTitleAndTags(title, content, allTags.value)

    /** Puts a summary at the top of the note. */
    fun addSummary(note: NoteEntity, summary: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val current = repository.getNoteById(note.id) ?: return@launch
            repository.updateNote(
                current.copy(
                    content = "## Summary\n${summary.trim()}\n\n---\n\n${current.content}",
                    timestamp = System.currentTimeMillis()
                )
            )
            onDone()
        }
    }

    /** Shown on the home screen while notes are being prepared for smart search. */
    val indexStatus: StateFlow<IndexStatus?> = searchIndex.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _importProgress = MutableStateFlow<ImportProgress?>(null)
    val importProgress: StateFlow<ImportProgress?> = _importProgress.asStateFlow()

    private val _importResults = Channel<ImportResult>(Channel.BUFFERED)
    val importResults = _importResults.receiveAsFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = combine(_searchQuery, _selectedTag, _selectedFolder) { query, tag, folder ->
        Triple(query, tag, folder)
    }
        .flatMapLatest { (query, tag, folder) -> repository.observeNotes(query, tag, folder) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allTags: StateFlow<List<String>> = repository.observeAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchMode = MutableStateFlow(SearchMode.SMART)
    val searchMode: StateFlow<SearchMode> = _searchMode.asStateFlow()

    /** Smart search needs EmbeddingGemma on the phone. */
    val smartAvailable: StateFlow<Boolean> = indexStatus
        .map { it?.modelReady == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun onSearchModeChange(mode: SearchMode) {
        _searchMode.value = mode
    }

    /**
     * Results by meaning and by words together (see HybridSearch), best first, followed by any
     * other notes that contain the typed text. Null when smart search isn't in use.
     */
    val smartSearch: StateFlow<SmartSearch?> =
        combine(_searchQuery, _searchMode, smartAvailable, _selectedTag, _selectedFolder) { q, mode, available, tag, folder ->
            SmartQuery(q.trim(), tag, mode == SearchMode.SMART && available && q.isNotBlank(), folder)
        }
            .distinctUntilChanged()
            .flatMapLatest { query ->
                if (!query.active) flowOf(null) else smartResults(query)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var lastSmartNotes: List<NoteEntity> = emptyList()
    private var lastScores: Map<Long, Float> = emptyMap()

    private fun smartResults(query: SmartQuery): Flow<SmartSearch> = flow {
        emit(SmartSearch(query.text, loading = true, notes = lastSmartNotes, scores = lastScores))
        delay(SMART_SEARCH_DEBOUNCE_MS) // wait for typing to pause
        val ranked = runCatching { hybridSearch.notes(query.text) }.getOrDefault(emptyList())
        // The closeness shown on a result is its meaning score; word-only matches show none.
        val scores = ranked.mapNotNull { m -> m.meaning?.let { m.noteId to it } }.toMap()
        emitAll(
            combine(
                repository.observeNotes("", query.tag, query.folder),
                repository.observeNotes(query.text, query.tag, query.folder)
            ) { all, exact ->
                val byId = all.associateBy { it.id }
                val byMeaning = ranked.mapNotNull { byId[it.noteId] }
                val ids = byMeaning.map { it.id }.toSet()
                (byMeaning + exact.filter { it.id !in ids })
            }.map { notes ->
                lastSmartNotes = notes
                lastScores = scores
                SmartSearch(query.text, loading = false, notes = notes, scores = scores)
            }
        )
    }

    /** Opens Ask about just this note (the caller then goes to the Ask tab). */
    fun askAbout(note: NoteEntity) {
        askScopeRequests.request(com.kaisarnajar.secondbrain.ask.AskScope.Note(note.id, note.title))
    }

    /** Notes closest in meaning to [noteId] with how close each is, best first; empty without the search model. */
    suspend fun relatedNotes(noteId: Long): List<Pair<NoteEntity, Float>> {
        if (!retriever.isAvailable()) return emptyList()
        val matches = runCatching { retriever.related(noteId) }.getOrDefault(emptyList())
        return matches.mapNotNull { match -> repository.getNoteById(match.noteId)?.let { it to match.score } }
    }

    fun onTagSelected(tag: String?) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    /** Imports each file as its own note, then reports how it went through [importResults]. */
    /** Long PDFs waiting for the user to choose how much to read. */
    private val _largePdfQuestion = MutableStateFlow<LargePdfQuestion?>(null)
    val largePdfQuestion: StateFlow<LargePdfQuestion?> = _largePdfQuestion.asStateFlow()

    /** Imports [uris], first asking about any PDF long enough to take minutes to read. */
    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val large = importRepository.largePdfs(uris)
            if (large.isEmpty()) runImport(uris, maxPdfPages = null)
            else _largePdfQuestion.value = LargePdfQuestion(uris, large)
        }
    }

    /** The user's answer about long PDFs: read the first pages only, all of them, or nothing. */
    fun answerLargePdf(choice: LargePdfChoice) {
        val question = _largePdfQuestion.value ?: return
        _largePdfQuestion.value = null
        when (choice) {
            LargePdfChoice.FIRST_PAGES -> viewModelScope.launch { runImport(question.uris, DocumentParser.LARGE_PDF_PAGES) }
            LargePdfChoice.ALL_PAGES -> viewModelScope.launch { runImport(question.uris, null) }
            LargePdfChoice.CANCEL -> Unit
        }
    }

    private suspend fun runImport(uris: List<Uri>, maxPdfPages: Int?) {
        var imported = 0
        uris.forEachIndexed { index, uri ->
            _importProgress.value = ImportProgress(current = index + 1, total = uris.size)
            val id = importRepository.importUri(uri, maxPdfPages) { page, pages ->
                _importProgress.value = ImportProgress(index + 1, uris.size, page, pages)
            }
            if (id != null) imported++
        }
        _importProgress.value = null
        _importResults.send(ImportResult(imported = imported, failed = uris.size - imported))
    }

    fun importSharedText(subject: String?, text: String) {
        viewModelScope.launch {
            val id = importRepository.importSharedText(subject, text)
            _importResults.send(ImportResult(imported = if (id != null) 1 else 0, failed = if (id != null) 0 else 1))
        }
    }

    fun togglePinned(note: NoteEntity) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.pinned)
        }
    }

    /** Originals of recently deleted notes, kept until the app next starts so Undo can restore them. */
    private val trashedOriginals = mutableMapOf<Long, List<AttachmentEntity>>()

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            trashedOriginals[id] = attachmentStore.trashForNote(id)
            repository.deleteNoteById(id)
        }
    }

    /** Puts back a note removed with [deleteNote], keeping its id, pin, tags and originals. */
    fun restoreNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.insertNote(note)
            trashedOriginals.remove(note.id)?.let { attachmentStore.restoreForNote(note.id, it) }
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
                        timestamp = System.currentTimeMillis(),
                        // A note written while a folder is open goes in that folder.
                        folderId = _selectedFolder.value.takeIf { it > 0 }
                    )
                )
            } else {
                val existing = repository.getNoteById(id)
                    ?: NoteEntity(id = id, title = "", content = "")
                val newTitle = title.ifBlank { "Untitled Note" }
                // Renamed: links to the old title follow the note.
                if (existing.title.isNotBlank() && !existing.title.equals(newTitle, ignoreCase = false)) {
                    repository.linksTo(id, existing.title).forEach { other ->
                        repository.updateNote(other.copy(content = NoteLinks.rename(other.content, existing.title, newTitle)))
                    }
                }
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

data class ImportProgress(
    val current: Int,
    val total: Int,
    /** For a PDF: the page being read, and how many will be read. */
    val page: Int? = null,
    val pages: Int? = null
)

data class LargePdfQuestion(val uris: List<Uri>, val pdfs: List<LargePdf>)

enum class LargePdfChoice { FIRST_PAGES, ALL_PAGES, CANCEL }

data class ImportResult(val imported: Int, val failed: Int) {
    val message: String
        get() = when {
            failed == 0 && imported == 1 -> "Imported 1 note"
            failed == 0 -> "Imported $imported notes"
            imported == 0 -> if (failed == 1) "Couldn't read that file" else "Couldn't read those $failed files"
            else -> "Imported $imported, couldn't read $failed"
        }
}

enum class SearchMode { EXACT, SMART }

data class SmartSearch(
    val query: String,
    val loading: Boolean,
    val notes: List<NoteEntity>,
    /** How close each note found by meaning is, from 0 to 1. Notes found only by exact words have none. */
    val scores: Map<Long, Float> = emptyMap()
)

private data class SmartQuery(val text: String, val tag: String?, val active: Boolean, val folder: Long)

private const val SMART_SEARCH_DEBOUNCE_MS = 300L
