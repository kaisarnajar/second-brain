package com.kaisarnajar.secondbrain.util

/**
 * Links between notes, written as `[[Note title]]`. A link finds the note with that title,
 * ignoring case.
 */
object NoteLinks {

    const val MAX_TITLE = 120
    private val link = Regex("\\[\\[([^\\[\\]\\n]{1,$MAX_TITLE})]]")

    /** The titles [content] links to, each once, in order. */
    fun titlesIn(content: String): List<String> =
        link.findAll(content).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.toList()

    /** [content] with links to [old] pointing at [new] instead. */
    fun rename(content: String, old: String, new: String): String =
        link.replace(content) { m ->
            if (m.groupValues[1].trim().equals(old.trim(), ignoreCase = true)) "[[${new.trim()}]]" else m.value
        }

    /**
     * While typing a link: the words typed after an open `[[` before the cursor, or null when
     * the cursor isn't inside an unfinished link.
     */
    fun typing(state: EditState): String? {
        if (state.start != state.end) return null
        val before = state.text.substring(0, state.start)
        val open = before.lastIndexOf("[[")
        if (open < 0) return null
        val typed = before.substring(open + 2)
        if (typed.length > MAX_TITLE || typed.any { it == '\n' || it == '[' || it == ']' }) return null
        return typed
    }

    /** Finishes the link being typed with [title], putting the cursor after it. */
    fun complete(state: EditState, title: String): EditState {
        val open = state.text.substring(0, state.start).lastIndexOf("[[")
        if (open < 0) return state
        var after = state.text.substring(state.start)
        // Any rest of the title already typed after the cursor, and a closing ]], are replaced.
        val rest = Regex("^[^\\[\\]\\n]*]]").find(after)
        if (rest != null) after = after.substring(rest.value.length)
        val inserted = "[[" + title.trim() + "]]"
        val text = state.text.substring(0, open) + inserted + after
        return EditState(text, open + inserted.length)
    }

    /** Starts a link at the cursor, replacing the selection. */
    fun start(state: EditState): EditState {
        val selected = state.text.substring(state.start, state.end)
        val text = state.text.substring(0, state.start) + "[[" + selected + state.text.substring(state.end)
        val cursor = state.start + 2 + selected.length
        return EditState(text, cursor)
    }
}
