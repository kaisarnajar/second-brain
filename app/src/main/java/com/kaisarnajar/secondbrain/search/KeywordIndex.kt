package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.FtsHit
import com.kaisarnajar.secondbrain.data.local.NoteDao
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.math.ln

/** A note that has the searched words, scored by BM25 (higher is better, no fixed top). */
data class KeywordMatch(val noteId: Long, val score: Float)

/**
 * Finds notes by their words with SQLite full-text search, and ranks them with BM25: rare
 * words count more than common ones, a word in the title more than one in the text, and
 * short notes are not drowned out by long ones. Works without any AI model.
 */
open class KeywordIndex @Inject constructor(private val notes: NoteDao) {

    open suspend fun search(query: String, limit: Int = 30): List<KeywordMatch> {
        val match = matchQuery(query) ?: return emptyList()
        val hits = runCatching { notes.keywordHits(match) }.getOrDefault(emptyList())
        return rank(hits).take(limit)
    }

    companion object {
        private const val K1 = 1.2
        private const val B = 0.75
        /** Title words count double. */
        private val COLUMN_WEIGHTS = doubleArrayOf(2.0, 1.0)
        private const val MAX_WORDS = 12

        /** Words people use to ask, not to name what they want. */
        private val STOP_WORDS = setOf(
            "a", "an", "the", "and", "or", "of", "to", "in", "on", "at", "for", "is", "are", "was", "were",
            "be", "it", "my", "me", "i", "you", "do", "did", "does", "what", "when", "where", "who", "how",
            "which", "about", "with", "from", "that", "this", "there", "have", "has", "had", "can", "should"
        )

        /** The words of [query] as an FTS query: each as a prefix, any of them. Null if none. */
        fun matchQuery(query: String): String? {
            val words = words(query)
            if (words.isEmpty()) return null
            return words.joinToString(" OR ") { "$it*" }
        }

        fun words(text: String): List<String> =
            text.lowercase()
                .split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))  // \p{M}: vowel signs, as in Hindi
                .filter { it.length >= 2 && it !in STOP_WORDS }
                .distinct()
                .take(MAX_WORDS)

        fun rank(hits: List<FtsHit>): List<KeywordMatch> =
            hits.map { KeywordMatch(it.noteId, bm25(it.info).toFloat()) }
                .filter { it.score > 0f }
                .sortedByDescending { it.score }

        /**
         * BM25 from `matchinfo(..., 'pcnalx')`: phrases p, columns c, rows n, average tokens per
         * column a[c], this row's tokens per column l[c], then for each phrase and column: hits
         * in this row, hits in all rows, rows with a hit.
         */
        fun bm25(info: ByteArray): Double {
            val ints = ByteBuffer.wrap(info).order(ByteOrder.nativeOrder()).asIntBuffer()
            val v = IntArray(ints.remaining()).also { ints.get(it) }
            if (v.size < 3) return 0.0
            val p = v[0]
            val c = v[1]
            val n = v[2].toDouble()
            val avg = 3
            val len = 3 + c
            val x = 3 + 2 * c
            var score = 0.0
            for (i in 0 until p) {
                for (j in 0 until c) {
                    val base = x + 3 * (i * c + j)
                    if (base + 2 >= v.size) continue
                    val tf = v[base].toDouble()
                    if (tf == 0.0) continue
                    val df = v[base + 2].toDouble()
                    val idf = ln((n - df + 0.5) / (df + 0.5) + 1.0)
                    val avgLen = v[avg + j].toDouble().coerceAtLeast(1.0)
                    val docLen = v[len + j].toDouble()
                    val weight = COLUMN_WEIGHTS.getOrElse(j) { 1.0 }
                    score += weight * idf * (tf * (K1 + 1)) / (tf + K1 * (1 - B + B * docLen / avgLen))
                }
            }
            return score
        }
    }
}
