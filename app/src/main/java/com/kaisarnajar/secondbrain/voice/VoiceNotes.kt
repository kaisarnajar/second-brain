package com.kaisarnajar.secondbrain.voice

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VoiceNotes {
    /** The first few words, or "Voice note, 20 Dec 09:15" when nothing was heard. */
    fun title(text: String, recordedAt: Long): String {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            return "Voice note, " + SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(recordedAt))
        }
        val first = words.take(7).joinToString(" ").trimEnd('.', ',', ';', ':')
        return first.replaceFirstChar { it.titlecase() } + if (words.size > 7) "…" else ""
    }
}
