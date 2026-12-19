package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ChunkEntity
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.VectorCodec
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject

/**
 * Brings the search index up to date: (re)embeds every note that is new, changed since it
 * was indexed, or indexed with another model. Notes deleted since are cleaned up by the
 * database (their chunks go with them).
 */
class NoteIndexer @Inject constructor(
    private val notes: NoteDao,
    private val chunks: ChunkDao,
    private val embedder: Embedder,
    private val chunker: Chunker
) {

    /** Notes that need (re)indexing. */
    suspend fun staleNotes(): List<NoteEntity> {
        val indexed = chunks.indexedNotes().associateBy { it.noteId }
        return notes.allNotesOnce().filter { note ->
            val done = indexed[note.id]
            done == null || done.noteVersion != note.timestamp || done.modelId != embedder.modelId
        }
    }

    /** @return how many notes were indexed. */
    suspend fun indexStale(onProgress: suspend (done: Int, total: Int) -> Unit = { _, _ -> }): Int {
        if (!embedder.isAvailable()) return 0
        val stale = staleNotes()
        stale.forEachIndexed { i, note ->
            currentCoroutineContext().ensureActive()
            onProgress(i, stale.size)
            index(note)
        }
        onProgress(stale.size, stale.size)
        return stale.size
    }

    suspend fun index(note: NoteEntity) {
        val sections = chunker.split(note.content).map { it.text }
            .ifEmpty { listOfNotNull(note.title.takeIf { it.isNotBlank() }) }
        val vectors = embedder.embedDocuments(sections.map { DocText(note.title, it) })
        chunks.replaceForNote(
            note.id,
            sections.mapIndexed { i, text ->
                ChunkEntity(
                    noteId = note.id,
                    index = i,
                    text = text,
                    vector = VectorCodec.encode(vectors[i]),
                    modelId = embedder.modelId,
                    noteVersion = note.timestamp
                )
            }
        )
    }
}
