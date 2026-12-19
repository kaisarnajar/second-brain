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
class AttachmentStore(
    private val context: Context,
    private val dao: AttachmentDao,
    /** The app's files folder; tests pass a folder of their own. */
    private val baseDir: File
) {
    @Inject constructor(@ApplicationContext context: Context, dao: AttachmentDao) : this(context, dao, context.filesDir)

    private val root: File get() = File(baseDir, ROOT)
    private val trash: File get() = File(baseDir, TRASH)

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
                path = target.relativeTo(baseDir).path,
                createdAt = System.currentTimeMillis()
            )
            row.copy(id = dao.insert(row))
        }

    /** Copies a file in as an attachment of [noteId], e.g. an original from a backup. */
    suspend fun addFile(noteId: Long, file: File, fileName: String, mimeType: String): AttachmentEntity? =
        add(noteId, Uri.fromFile(file), fileName, mimeType)

    suspend fun all(): List<AttachmentEntity> = dao.all()

    fun observeForNote(noteId: Long): Flow<List<AttachmentEntity>> = dao.observeForNote(noteId)

    fun observeTotalBytes(): Flow<Long> = dao.observeTotalBytes()

    fun fileOf(attachment: AttachmentEntity): File = File(baseDir, attachment.path)

    /**
     * Moves a note's originals aside before the note is deleted, so Undo can put them back.
     * Returns their rows, which go with the note. The trash is emptied at the next start.
     */
    suspend fun trashForNote(noteId: Long): List<AttachmentEntity> = withContext(Dispatchers.IO) {
        val rows = dao.forNote(noteId)
        val dir = File(root, noteId.toString())
        if (dir.exists()) {
            val trashed = File(trash, noteId.toString())
            trashed.deleteRecursively()
            trash.mkdirs()
            if (!dir.renameTo(trashed)) dir.deleteRecursively()
        }
        rows
    }

    /** Undo: brings back a trashed note's originals and their rows. */
    suspend fun restoreForNote(noteId: Long, rows: List<AttachmentEntity>) = withContext(Dispatchers.IO) {
        val trashed = File(trash, noteId.toString())
        if (!trashed.exists()) return@withContext
        val dir = File(root, noteId.toString())
        dir.deleteRecursively()
        root.mkdirs()
        if (trashed.renameTo(dir)) rows.forEach { dao.insert(it) }
    }

    /** Deletes originals of notes that stayed deleted. */
    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        trash.deleteRecursively()
        // Folders left by notes deleted some other way.
        val live = dao.all().map { it.noteId.toString() }.toSet()
        root.listFiles()?.filter { it.name !in live }?.forEach { it.deleteRecursively() }
    }

    /** Removes every attachment, files and rows. */
    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dao.deleteAll()
        root.deleteRecursively()
        trash.deleteRecursively()
    }

    companion object {
        const val ROOT = "attachments"
        private const val TRASH = "attachments-trash"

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
