package com.kaisarnajar.secondbrain.util

/** Text plus a selection, so formatting can be tested without Compose. */
data class EditState(val text: String, val start: Int, val end: Int = start)

/** Formatting actions for the note editor's toolbar. */
object MarkdownEditing {

    /** Wraps the selection in [marker] (e.g. "**"), or removes it if already wrapped. */
    fun toggleWrap(state: EditState, marker: String): EditState {
        val (text, s, e) = state
        val before = text.substring(0, s)
        val selected = text.substring(s, e)
        val after = text.substring(e)
        if (before.endsWith(marker) && after.startsWith(marker)) {
            return EditState(
                before.dropLast(marker.length) + selected + after.drop(marker.length),
                s - marker.length,
                e - marker.length
            )
        }
        return EditState(before + marker + selected + marker + after, s + marker.length, e + marker.length)
    }

    /**
     * Adds [prefix] (e.g. "# ", "- ", "1. ") to every line touched by the selection,
     * or removes it if all those lines already have it.
     */
    fun toggleLinePrefix(state: EditState, prefix: String): EditState {
        val (text, s, e) = state
        val lineStart = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (s == 0 || it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', e).let { if (it < 0) text.length else it }
        val lines = text.substring(lineStart, lineEnd).split('\n')
        val remove = lines.all { it.startsWith(prefix) }
        val changed = lines.map { if (remove) it.removePrefix(prefix) else stripListPrefix(it).let { l -> prefix + l } }
        val newBlock = changed.joinToString("\n")
        val newText = text.substring(0, lineStart) + newBlock + text.substring(lineEnd)
        val delta = newBlock.length - (lineEnd - lineStart)
        val firstDelta = changed.first().length - lines.first().length
        return EditState(newText, (s + firstDelta).coerceAtLeast(lineStart), (e + delta).coerceAtLeast(lineStart))
    }

    private val listPrefix = Regex("^(#{1,6} |[-*+] |\\d+[.)] |> )")

    // Switching a heading line to a bullet replaces the old marker instead of stacking both.
    private fun stripListPrefix(line: String) = line.replace(listPrefix, "")
}
