package com.kaisarnajar.secondbrain.search

/** One searchable section of a note. [heading] is the Markdown heading it sits under, if any. */
data class Chunk(val index: Int, val text: String, val heading: String?)

/**
 * Splits a note into overlapping sections small enough for the embedding model.
 *
 * - A Markdown heading always starts a new section, and its text goes with that section.
 * - Paragraphs are packed together up to [maxChars] (about 300 tokens at ~4 characters a token).
 * - A paragraph longer than that is split at sentence ends, and as a last resort mid-text.
 * - The next section repeats the end of the previous one (up to [overlapChars]) so an idea
 *   that straddles a boundary is still found.
 */
class Chunker(
    private val maxChars: Int = 1200,
    private val overlapChars: Int = 200
) {
    init {
        require(overlapChars < maxChars)
    }

    fun split(content: String): List<Chunk> {
        val sections = sections(content)
        val chunks = mutableListOf<Chunk>()
        for ((heading, paragraphs) in sections) {
            val pieces = paragraphs.flatMap { splitLong(it) }
            if (pieces.isEmpty() && heading != null) {
                chunks += Chunk(chunks.size, heading, heading)
                continue
            }
            var current = StringBuilder(heading?.let { "$it\n\n" } ?: "")
            var hasBody = false
            for (piece in pieces) {
                val extra = (if (hasBody) 2 else 0) + piece.length
                if (hasBody && current.length + extra > maxChars) {
                    chunks += Chunk(chunks.size, current.toString().trim(), heading)
                    val overlap = tail(current.toString())
                    current = StringBuilder(heading?.let { "$it\n\n" } ?: "")
                    if (overlap.isNotEmpty()) current.append(overlap).append("\n\n")
                    hasBody = false
                }
                if (hasBody) current.append("\n\n")
                current.append(piece)
                hasBody = true
            }
            if (hasBody) chunks += Chunk(chunks.size, current.toString().trim(), heading)
        }
        return chunks
    }

    /** Groups paragraphs under the heading before them. Blank lines separate paragraphs. */
    private fun sections(content: String): List<Pair<String?, List<String>>> {
        val result = mutableListOf<Pair<String?, MutableList<String>>>()
        var heading: String? = null
        var paragraphs = mutableListOf<String>()
        val paragraph = StringBuilder()

        fun endParagraph() {
            val text = paragraph.toString().trim()
            if (text.isNotEmpty()) paragraphs += text
            paragraph.clear()
        }

        fun endSection() {
            endParagraph()
            if (heading != null || paragraphs.isNotEmpty()) result += heading to paragraphs
            paragraphs = mutableListOf()
        }

        for (line in content.lines()) {
            val trimmed = line.trim()
            when {
                HEADING.matches(trimmed) -> {
                    endSection()
                    heading = trimmed.trimStart('#').trim()
                }
                trimmed.isEmpty() -> endParagraph()
                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(trimmed)
                }
            }
        }
        endSection()
        return result
    }

    /** Splits a paragraph longer than the room left after a heading and overlap. */
    private fun splitLong(paragraph: String): List<String> {
        val limit = maxChars - overlapChars - 80
        if (paragraph.length <= limit) return listOf(paragraph)
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in SENTENCE_END.split(paragraph).map { it.trim() }.filter { it.isNotEmpty() }) {
            if (sentence.length > limit) {
                if (current.isNotEmpty()) { pieces += current.toString(); current.clear() }
                sentence.chunked(limit).forEach { pieces += it.trim() }
                continue
            }
            if (current.isNotEmpty() && current.length + 1 + sentence.length > limit) {
                pieces += current.toString()
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
        if (current.isNotEmpty()) pieces += current.toString()
        return pieces
    }

    /** The last whole sentences (or words) of [text] that fit in [overlapChars]. */
    private fun tail(text: String): String {
        if (overlapChars == 0) return ""
        val body = text.trim()
        if (body.length <= overlapChars) return ""
        val window = body.takeLast(overlapChars)
        val sentenceStart = SENTENCE_START.find(window)?.range?.last?.plus(1)
        val start = sentenceStart ?: (window.indexOf(' ').takeIf { it >= 0 }?.plus(1) ?: 0)
        return window.substring(start).trim()
    }

    private companion object {
        val HEADING = Regex("^#{1,6}\\s+.+")
        val SENTENCE_END = Regex("(?<=[.!?])\\s+")
        val SENTENCE_START = Regex("[.!?]\\s+")
    }
}
