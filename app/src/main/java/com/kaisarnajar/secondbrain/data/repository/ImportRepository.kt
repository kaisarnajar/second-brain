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
    suspend fun importUri(uri: Uri, maxPdfPages: Int? = null, onPage: (Int, Int) -> Unit = { _, _ -> }): Long? {
        val parsed = runCatching { DocumentParser.parseDocument(context, uri, maxPdfPages, onPage) }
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

    /** PDFs among [uris] longer than [DocumentParser.LARGE_PDF_PAGES], with their names and page counts. */
    suspend fun largePdfs(uris: List<Uri>): List<LargePdf> = uris.mapNotNull { uri ->
        val pages = DocumentParser.pdfPageCount(context, uri) ?: return@mapNotNull null
        if (pages <= DocumentParser.LARGE_PDF_PAGES) return@mapNotNull null
        LargePdf(DocumentParser.getFileName(context, uri) ?: "This PDF", pages)
    }

    /** Saves text shared from another app (a web link, a message, a selection) as a note. */
    suspend fun importSharedText(subject: String?, text: String): Long? {
        val body = text.trim()
        if (body.isEmpty()) return null
        val title = subject?.trim()?.takeIf { it.isNotEmpty() }
            ?: body.lineSequence().first().take(60).trim()
        return noteRepository.insertNote(
            NoteEntity(title = title, content = body, source = "Shared text", timestamp = System.currentTimeMillis())
        )
    }

    companion object {
        private const val TAG = "ImportRepository"

        /** "trip-notes.pdf · PDF", or just the kind when the name is unknown. */
        fun sourceLabel(fileName: String, kind: String): String =
            listOf(fileName, kind).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

/** A PDF long enough to ask about before reading it all. */
data class LargePdf(val name: String, val pages: Int)
