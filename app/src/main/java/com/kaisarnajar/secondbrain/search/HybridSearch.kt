package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.ChunkDao
import javax.inject.Inject

/** A note found by meaning, by its words, or both. [meaning] is null if only its words matched. */
data class HybridMatch(val noteId: Long, val fused: Float, val meaning: Float?)

/**
 * Search by meaning and by words together. Meaning finds "car repairs" for "vehicle service";
 * words find exact names, numbers and rare terms that meaning can blur. The two rankings are
 * merged by reciprocal rank fusion: each list adds 1 / (60 + place), so a note near the top of
 * both comes first, and neither list's scores need to be on the same scale.
 */
class HybridSearch @Inject constructor(
    private val retriever: Retriever,
    private val keywords: KeywordIndex,
    private val chunks: ChunkDao
) {

    /** Notes for the search screen, best first. Works with words alone if the search model isn't there. */
    suspend fun notes(query: String, limit: Int = 30): List<HybridMatch> {
        val byMeaning = meaningNotes(query)
        val byWords = keywords.search(query, limit = KEYWORD_NOTES)
        return fuse(byMeaning.map { it.noteId to it.score }, byWords.map { it.noteId }).take(limit)
    }

    /**
     * Note sections to answer [query] from, best first. Notes found only by their words give
     * the section that has most of the words, or the start of the note ([textOf]) if it isn't
     * split into sections yet. With [only], just from those notes.
     */
    suspend fun passages(query: String, limit: Int, only: Set<Long>? = null, textOf: (Long) -> String?): List<Passage> {
        val byMeaning = if (retriever.isAvailable()) {
            runCatching { retriever.passages(query, limit = limit, only = only) }.getOrDefault(emptyList())
        } else emptyList()
        val byWords = if (only == null) keywords.search(query, limit = KEYWORD_PASSAGES)
        else keywords.search(query, limit = Int.MAX_VALUE).filter { it.noteId in only }.take(KEYWORD_PASSAGES)
        val words = KeywordIndex.words(query)
        val fromWords = byWords.filter { m -> byMeaning.none { it.noteId == m.noteId } }.mapNotNull { m ->
            val sections = runCatching { chunks.forNote(m.noteId) }.getOrDefault(emptyList())
            val best = sections.maxByOrNull { section -> words.count { section.text.lowercase().contains(it) } }
            val text = best?.text ?: textOf(m.noteId)?.take(MAX_NOTE_CHARS) ?: return@mapNotNull null
            Passage(m.noteId, best?.index ?: 0, text, score = 0f)
        }
        // Rank notes, then keep each note's sections in that order.
        val noteOrder = fuse(
            HybridSearchOrder.bestPerNote(byMeaning),
            byWords.map { it.noteId }
        ).map { it.noteId }
        val all = byMeaning + fromWords
        return noteOrder.flatMap { id -> all.filter { it.noteId == id } }.take(limit)
    }

    private suspend fun meaningNotes(query: String): List<NoteMatch> =
        if (!retriever.isAvailable()) emptyList()
        else runCatching { retriever.notes(query, limit = Int.MAX_VALUE) }.getOrDefault(emptyList())

    companion object {
        private const val K = 60f
        private const val KEYWORD_NOTES = 30
        /** Ask reads few notes, so only the clearest word matches join in. */
        private const val KEYWORD_PASSAGES = 3
        private const val MAX_NOTE_CHARS = 2_000

        /** Reciprocal rank fusion of a meaning ranking (with scores) and a word ranking. */
        fun fuse(byMeaning: List<Pair<Long, Float>>, byWords: List<Long>): List<HybridMatch> {
            val fused = LinkedHashMap<Long, Float>()
            byMeaning.forEachIndexed { i, (id, _) -> fused[id] = (fused[id] ?: 0f) + 1f / (K + i + 1) }
            byWords.forEachIndexed { i, id -> fused[id] = (fused[id] ?: 0f) + 1f / (K + i + 1) }
            val meaning = byMeaning.toMap()
            return fused.map { (id, score) -> HybridMatch(id, score, meaning[id]) }
                .sortedByDescending { it.fused }
        }
    }
}

internal object HybridSearchOrder {
    /** Each note once, at its best section's score, best first. */
    fun bestPerNote(passages: List<Passage>): List<Pair<Long, Float>> =
        Retriever.groupByNote(passages).map { it.noteId to it.score }
}
