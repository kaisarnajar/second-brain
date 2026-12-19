package com.kaisarnajar.secondbrain.ai.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.fold
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.drop
import javax.inject.Inject

/** A title and tags the model suggests for a note. */
data class TitleAndTags(val title: String?, val tags: List<String>)

/** AI actions on a single note: summarize it, suggest a title and tags. */
class NoteAi @Inject constructor(private val llm: LlmEngine) {

    fun isAvailable(): Boolean = llm.isAvailable()

    /** The summary so far, growing as it's written. */
    fun summarize(title: String, content: String): Flow<String> =
        llm.generate(
            system = SUMMARY_RULES,
            prompt = "Note title: ${title.ifBlank { "Untitled" }}\n\n${clip(content)}",
            style = Style.BALANCED
        ).runningFold("") { acc, piece -> acc + piece }.drop(1)

    suspend fun suggestTitleAndTags(title: String, content: String, existingTags: List<String>): TitleAndTags {
        val answer = llm.generate(
            system = TITLE_RULES,
            prompt = buildString {
                if (title.isNotBlank()) append("Current title: ").append(title).append("\n\n")
                append("Note:\n").append(clip(content))
                if (existingTags.isNotEmpty()) {
                    append("\n\nTags I use on other notes (reuse one only if it clearly describes this note's topic): ")
                    append(existingTags.take(30).joinToString(", "))
                }
            },
            style = Style.BALANCED
        ).fold("") { acc, piece -> acc + piece }
        return parseTitleAndTags(answer)
    }

    companion object {
        /** Leaves room in the 4096-token window for the rules and the reply. */
        private const val MAX_NOTE_CHARS = 9_000

        fun clip(content: String): String =
            if (content.length <= MAX_NOTE_CHARS) content else content.take(MAX_NOTE_CHARS).substringBeforeLast(' ') + " …"

        val SUMMARY_RULES = """
            You summarize the user's note.
            - Write 3 to 5 short bullet points with the most important facts, decisions and to-dos.
            - Use only what the note says. Keep names, numbers and dates exact.
            - No introduction or closing line, just the bullet points, each starting with "- ".
        """.trimIndent()

        val TITLE_RULES = """
            You suggest a short title and tags for the user's note.
            Reply in exactly this format and nothing else:
            Title: <a title of 2 to 6 words>
            Tags: <1 to 3 lowercase single-word tags about the note's topic, comma separated>
            Tags must describe what this note is about. Never add a tag just because the user has it elsewhere.
        """.trimIndent()

        /** Reads "Title: …" and "Tags: …" lines, tolerating Markdown and stray formatting. */
        fun parseTitleAndTags(text: String): TitleAndTags {
            var title: String? = null
            var tags = emptyList<String>()
            text.lines().forEach { raw ->
                val line = raw.trim().trim('*', '_', '-', ' ')
                val lower = line.lowercase()
                when {
                    lower.startsWith("title:") -> title = line.substringAfter(':').trim().trim('*', '"', '“', '”', '\'', ' ').takeIf { it.isNotEmpty() }
                    lower.startsWith("tags:") -> tags = line.substringAfter(':')
                        .split(',', ';')
                        .map { it.trim().trim('*', '#', '"', ' ').lowercase().replace(Regex("\\s+"), "-") }
                        .filter { it.isNotEmpty() && it.length <= 24 }
                        .distinct()
                        .take(3)
                }
            }
            return TitleAndTags(title?.take(80), tags)
        }
    }
}
