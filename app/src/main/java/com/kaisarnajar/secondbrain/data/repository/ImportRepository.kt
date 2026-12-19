package com.kaisarnajar.secondbrain.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.util.DocumentParser
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a picked or shared file into a note: extracts its text and saves it.
 */
@Singleton
class ImportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noteRepository: NoteRepository
) {
    /** Returns the new note's id, or null if nothing could be extracted. */
    suspend fun importUri(uri: Uri): Long? {
        val parsed = runCatching { DocumentParser.parseDocument(context, uri) }
            .onFailure { Log.w(TAG, "Could not read $uri", it) }
            .getOrNull() ?: return null
        if (parsed.content.isBlank() && parsed.title.isBlank()) return null
        return noteRepository.insertNote(
            NoteEntity(
                title = parsed.title,
                content = parsed.content,
                source = sourceLabel(parsed.fileName, parsed.kind),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    companion object {
        private const val TAG = "ImportRepository"

        /** "trip-notes.pdf · PDF", or just the kind when the name is unknown. */
        fun sourceLabel(fileName: String, kind: String): String =
            listOf(fileName, kind).filter { it.isNotBlank() }.joinToString(" · ")
    }
}
