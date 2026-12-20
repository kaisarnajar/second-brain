package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Which notes Ask answers from. */
sealed interface AskScope {
    /** Shown on the Ask screen, after "Asking". */
    val label: String

    data object All : AskScope {
        override val label = "All notes"
    }

    data class Note(val id: Long, val title: String) : AskScope {
        override val label = title.ifBlank { "Untitled" }
    }

    data class Tag(val name: String) : AskScope {
        override val label = "#$name"
    }

    data class Folder(val id: Long, val name: String) : AskScope {
        override val label = name
    }

    /** The ids of the notes in this scope, or null for every note. */
    fun notesIn(notes: Collection<NoteEntity>): Set<Long>? = when (this) {
        All -> null
        is Note -> setOf(id)
        is Tag -> notes.filter { name in NoteTags.decode(it.tags) }.map { it.id }.toSet()
        is Folder -> notes.filter { it.folderId == id }.map { it.id }.toSet()
    }
}

/** "Ask about this note" from a note's page: picked up by the Ask screen when it opens. */
@Singleton
class AskScopeRequests @Inject constructor() {
    private val _pending = MutableStateFlow<AskScope?>(null)
    val pending: StateFlow<AskScope?> = _pending.asStateFlow()

    fun request(scope: AskScope) {
        _pending.value = scope
    }

    fun take(): AskScope? = _pending.value.also { _pending.value = null }
}
