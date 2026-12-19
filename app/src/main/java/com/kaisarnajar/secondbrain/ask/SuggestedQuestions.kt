package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.tagList

/** A few starter questions built from the user's own notes, so Ask never starts blank. */
object SuggestedQuestions {

    fun from(notes: List<NoteEntity>, max: Int = 3): List<String> {
        if (notes.isEmpty()) return emptyList()
        val out = linkedSetOf<String>()
        val byRecent = notes.sortedByDescending { it.timestamp }
        val titled = byRecent.filter { clean(it.title).isNotEmpty() }

        notes.filter { it.pinned }.maxByOrNull { it.timestamp }?.let { pinned ->
            clean(pinned.title).takeIf { it.isNotEmpty() }?.let { out += "Summarize “$it”" }
        }
        titled.firstOrNull()?.let { out += "What did I write about ${clean(it.title)}?" }

        val topTag = notes.flatMap { it.tagList }.groupingBy { it }.eachCount().maxByOrNull { it.value }
        if (topTag != null && topTag.value >= 2) out += "What do my #${topTag.key} notes say?"

        titled.drop(1).forEach { if (out.size < max) out += "What are the key points in “${clean(it.title)}”?" }
        return out.take(max)
    }

    /** Titles often start with an emoji or symbol; questions read better without. */
    private fun clean(title: String): String =
        title.trim().dropWhile { !it.isLetterOrDigit() }.trim().take(60)
}
