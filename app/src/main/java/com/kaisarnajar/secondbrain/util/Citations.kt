package com.kaisarnajar.secondbrain.util

/** Finds citations like [1], [2, 3] or [1][2] in an answer. */
object Citations {

    sealed interface Segment {
        data class Text(val text: String) : Segment
        data class Cite(val raw: String, val numbers: List<Int>) : Segment
    }

    private val PATTERN = Regex("\\[(\\d+(?:\\s*,\\s*\\d+)*)]")

    fun split(text: String): List<Segment> {
        val out = mutableListOf<Segment>()
        var last = 0
        for (m in PATTERN.findAll(text)) {
            // "capacity [1]" reads better as "capacity¹": drop the space before a citation.
            val before = text.substring(last, m.range.first).trimEnd(' ')
            if (before.isNotEmpty()) out += Segment.Text(before)
            out += Segment.Cite(m.value, m.groupValues[1].split(',').map { it.trim().toInt() })
            last = m.range.last + 1
        }
        if (last < text.length) out += Segment.Text(text.substring(last))
        return out
    }

    /** The numbers cited, in the order first used. */
    fun used(text: String): List<Int> =
        PATTERN.findAll(text).flatMap { m -> m.groupValues[1].split(',').map { it.trim().toInt() } }.distinct().toList()

    /** Plain text without citation marks, for previews. */
    fun strip(text: String): String = PATTERN.replace(text, "").replace(Regex(" +([.,;:])"), "$1")
}
