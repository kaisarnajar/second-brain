package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ChunkEntity
import com.kaisarnajar.secondbrain.data.local.VectorCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** A note section that matches a question, and how well (cosine similarity, -1 to 1). */
data class Passage(val noteId: Long, val chunkIndex: Int, val text: String, val score: Float)

/** A note that matches, scored by its best section. */
data class NoteMatch(val noteId: Long, val score: Float, val best: Passage)

/**
 * Finds the note sections closest in meaning to a question.
 *
 * Vectors are normalized, so cosine similarity is a dot product. Notes number in the
 * hundreds or low thousands on a phone, so comparing against every section is fast enough
 * (about 1 ms per thousand sections) and needs no extra index structure.
 */
class Retriever @Inject constructor(
    private val chunks: ChunkDao,
    private val embedder: Embedder
) {

    fun isAvailable(): Boolean = embedder.isAvailable()

    /** The [limit] best sections for [query], best first, ignoring weak matches; only from notes in [only], if given. */
    suspend fun passages(query: String, limit: Int = 6, minScore: Float = MIN_SCORE, only: Set<Long>? = null): List<Passage> {
        val q = embedder.embedQuery(query)
        return withContext(Dispatchers.Default) {
            val candidates = chunks.allForModel(embedder.modelId).let { all -> if (only == null) all else all.filter { it.noteId in only } }
            rank(q, candidates, limit, minScore)
        }
    }

    /** Notes ranked by their best section. */
    suspend fun notes(query: String, limit: Int = 30, minScore: Float = MIN_SCORE): List<NoteMatch> =
        groupByNote(passages(query, limit = Int.MAX_VALUE, minScore = minScore)).take(limit)

    /** Notes whose sections are closest to [noteId]'s sections, excluding itself. */
    suspend fun related(noteId: Long, limit: Int = 3, minScore: Float = RELATED_MIN_SCORE): List<NoteMatch> =
        withContext(Dispatchers.Default) {
            val all = chunks.allForModel(embedder.modelId)
            val own = all.filter { it.noteId == noteId }.map { VectorCodec.decode(it.vector) }
            if (own.isEmpty()) return@withContext emptyList()
            val others = all.filter { it.noteId != noteId }
            val best = own.flatMap { rank(it, others, Int.MAX_VALUE, minScore) }
            groupByNote(best).take(limit)
        }

    companion object {
        /**
         * Below this, a match is more likely noise than meaning. Measured on EmbeddingGemma 2
         * (RetrievalQualityTest): unrelated notes score 0.52-0.65, real answers 0.72 and up.
         */
        const val MIN_SCORE = 0.66f
        /**
         * Note-to-note scores run higher than question-to-note ones: unrelated notes reach
         * 0.73, related ones start around 0.74 (RetrievalQualityTest.relatedScores).
         */
        const val RELATED_MIN_SCORE = 0.735f

        fun dot(a: FloatArray, b: FloatArray): Float {
            var sum = 0f
            for (i in 0 until minOf(a.size, b.size)) sum += a[i] * b[i]
            return sum
        }

        fun rank(query: FloatArray, candidates: List<ChunkEntity>, limit: Int, minScore: Float): List<Passage> =
            candidates.asSequence()
                .map { Passage(it.noteId, it.index, it.text, dot(query, VectorCodec.decode(it.vector))) }
                .filter { it.score >= minScore }
                .sortedByDescending { it.score }
                .take(limit)
                .toList()

        fun groupByNote(passages: List<Passage>): List<NoteMatch> =
            passages.groupBy { it.noteId }
                .map { (id, list) -> list.maxBy { it.score }.let { NoteMatch(id, it.score, it) } }
                .sortedByDescending { it.score }
    }
}
