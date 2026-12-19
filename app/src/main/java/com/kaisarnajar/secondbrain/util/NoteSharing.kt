package com.kaisarnajar.secondbrain.util

import android.content.Context
import android.content.Intent
import com.kaisarnajar.secondbrain.data.local.NoteEntity

/** Opens the Android share sheet with a note's title and text. */
fun shareNote(context: Context, note: NoteEntity) {
    val text = listOf(note.title, note.content).filter { it.isNotBlank() }.joinToString("\n\n")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, note.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share note"))
}
