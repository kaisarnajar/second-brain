package com.kaisarnajar.secondbrain.ask

/** A note section given to the model, numbered so the answer can cite it as [number]. */
data class Source(val number: Int, val noteId: Long, val title: String, val text: String)

/** What the model gets: the rules, and the question with the note sections. */
data class Prompt(val system: String, val user: String, val sources: List<Source>)

/** One retrieved section before numbering. */
data class Excerpt(val noteId: Long, val title: String, val text: String)

/**
 * Builds the prompt for answering from notes.
 *
 * Sections are added best first until [maxContextChars] is reached (about 4 characters a
 * token, so the default leaves room in a 4096-token window for the rules, the chat so far
 * and the answer). Sections of the same note share one source number so citations point
 * at notes, not fragments.
 */
class PromptBuilder(private val maxContextChars: Int = 7_000) {

    fun build(question: String, excerpts: List<Excerpt>): Prompt {
        val sources = mutableListOf<Source>()
        var used = 0
        for (excerpt in excerpts) {
            val text = excerpt.text.trim()
            if (text.isEmpty()) continue
            val room = maxContextChars - used
            if (room < MIN_USEFUL_CHARS) break
            val fitted = if (text.length <= room) text else text.take(room).substringBeforeLast(' ') + " …"
            val existing = sources.indexOfFirst { it.noteId == excerpt.noteId }
            if (existing >= 0) {
                val s = sources[existing]
                sources[existing] = s.copy(text = s.text + "\n…\n" + fitted)
            } else {
                sources += Source(sources.size + 1, excerpt.noteId, excerpt.title.ifBlank { "Untitled" }, fitted)
            }
            used += fitted.length
        }
        return Prompt(SYSTEM, user(question.trim(), sources), sources)
    }

    private fun user(question: String, sources: List<Source>): String = buildString {
        if (sources.isEmpty()) {
            append("No notes matched this question.\n\n")
        } else {
            append("Notes:\n\n")
            sources.forEach { s ->
                append("[").append(s.number).append("] ").append(s.title).append('\n')
                append(s.text).append("\n\n")
            }
        }
        append("Question: ").append(question)
    }

    companion object {
        private const val MIN_USEFUL_CHARS = 200

        val SYSTEM = """
            You are Second Brain, an assistant that answers questions using only the user's own notes.
            Rules:
            - Use only the notes given. Do not use outside knowledge or guess.
            - After each fact, cite the note it came from like [1] or [2].
            - If the notes don't contain the answer, say "I couldn't find that in your notes." and nothing else.
            - Be brief and direct. Use a short list when there are several items.
        """.trimIndent()

        const val NOT_FOUND = "I couldn't find that in your notes."
    }
}
