package com.kaisarnajar.secondbrain.data

import android.content.Context
import android.net.Uri
import com.kaisarnajar.secondbrain.data.local.AttachmentDao
import com.kaisarnajar.secondbrain.data.local.AttachmentEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps original files with their notes, in `files/attachments/<noteId>/`, private to the app. */
@Singleton
class AttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: AttachmentDao
) {
    private val root: File get() = File(context.filesDir, ROOT)

    /** Copies [uri] in as an attachment of [noteId]. Returns null when the file can't be read. */
    suspend fun add(noteId: Long, uri: Uri, fileName: String, mimeType: String): AttachmentEntity? =
        withContext(Dispatchers.IO) {
            val dir = File(root, noteId.toString()).apply { mkdirs() }
            val target = uniqueFile(dir, safeName(fileName))
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
            }.getOrNull()
            if (copied == null) {
                target.delete()
                return@withContext null
            }
            val row = AttachmentEntity(
                noteId = noteId,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = target.length(),
                path = target.relativeTo(context.filesDir).path,
                createdAt = System.currentTimeMillis()
            )
            row.copy(id = dao.insert(row))
        }

    fun observeForNote(noteId: Long): Flow<List<AttachmentEntity>> = dao.observeForNote(noteId)

    fun observeTotalBytes(): Flow<Long> = dao.observeTotalBytes()

    fun fileOf(attachment: AttachmentEntity): File = File(context.filesDir, attachment.path)

    /** Removes a note's files; its rows go with the note. */
    suspend fun deleteForNote(noteId: Long) = withContext(Dispatchers.IO) {
        File(root, noteId.toString()).deleteRecursively()
    }

    /** Removes every attachment, files and rows. */
    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dao.deleteAll()
        root.deleteRecursively()
    }

    companion object {
        const val ROOT = "attachments"

        /** Keeps letters, digits, dots, dashes and underscores, so a name can't leave its folder. */
        fun safeName(name: String): String =
            name.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('.', '_').take(120).ifEmpty { "file" }

        private fun uniqueFile(dir: File, name: String): File {
            var file = File(dir, name)
            var n = 2
            val dot = name.lastIndexOf('.')
            while (file.exists()) {
                file = if (dot > 0) File(dir, "${name.substring(0, dot)}-$n${name.substring(dot)}") else File(dir, "$name-$n")
                n++
            }
            return file
        }
    }
}
