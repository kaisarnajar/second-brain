package com.kaisarnajar.secondbrain.data

import android.content.Context
import android.net.Uri
import com.kaisarnajar.secondbrain.data.local.AttachmentDao
import com.kaisarnajar.secondbrain.data.local.AttachmentEntity
import com.kaisarnajar.secondbrain.security.FileCipher
import com.kaisarnajar.secondbrain.security.SealedKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps original files with their notes, in `files/attachments/<noteId>/`, private to the app
 * and encrypted with [FileCipher]. They're decrypted only to show or open one, into the cache,
 * which is cleared at the next start.
 */
@Singleton
class AttachmentStore(
    private val context: Context,
    private val dao: AttachmentDao,
    /** The app's files folder; tests pass a folder of their own. */
    private val baseDir: File,
    /** Where plain copies go; the app's cache, which another app can be given a file from. */
    private val cacheDir: File,
    /** The 32-byte key the files are encrypted with. */
    keyOf: () -> ByteArray
) {
    @Inject constructor(@ApplicationContext context: Context, dao: AttachmentDao) : this(
        context, dao, context.filesDir, context.cacheDir, { SealedKey(File(context.noBackupFilesDir, "files.key")).get() }
    )

    private val key: ByteArray by lazy(keyOf)

    private val root: File get() = File(baseDir, ROOT)
    private val trash: File get() = File(baseDir, TRASH)

    /** Where originals are decrypted to be shown or opened in another app. */
    private val opened: File get() = File(cacheDir, OPENED)

    /** Copies [uri] in as an attachment of [noteId]. Returns null when the file can't be read. */
    suspend fun add(noteId: Long, uri: Uri, fileName: String, mimeType: String): AttachmentEntity? =
        withContext(Dispatchers.IO) {
            val dir = File(root, noteId.toString()).apply { mkdirs() }
            val target = uniqueFile(dir, safeName(fileName))
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().buffered().use { FileCipher.encrypt(key, input, it) }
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
                sizeBytes = copied,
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

    /** The stored file, encrypted. */
    fun fileOf(attachment: AttachmentEntity): File = File(baseDir, attachment.path)

    /** The original's plain bytes. Files kept before encryption came in are read as they are. */
    fun openStream(attachment: AttachmentEntity): InputStream {
        val file = fileOf(attachment)
        return if (FileCipher.isEncrypted(file)) FileCipher.decrypt(key, file.inputStream().buffered()) else file.inputStream()
    }

    /**
     * A plain copy of the original in the cache, to show it or hand it to another app.
     * Null when it can't be read. Copies are removed at the next start.
     */
    suspend fun plainCopy(attachment: AttachmentEntity): File? = withContext(Dispatchers.IO) {
        val target = File(File(opened, attachment.id.toString()), safeName(attachment.fileName))
        if (target.exists()) return@withContext target
        target.parentFile?.mkdirs()
        val tmp = File(target.path + ".tmp")
        runCatching {
            openStream(attachment).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            check(tmp.renameTo(target))
            target
        }.getOrElse {
            tmp.delete()
            null
        }
    }

    /** Encrypts originals kept before encryption came in. Returns how many it encrypted. */
    suspend fun encryptExisting(): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (row in dao.all()) {
            val file = fileOf(row)
            if (!file.exists() || FileCipher.isEncrypted(file)) continue
            val tmp = File(file.path + ".encrypting")
            runCatching {
                file.inputStream().use { input -> tmp.outputStream().buffered().use { FileCipher.encrypt(key, input, it) } }
                check(tmp.renameTo(file))
                count++
            }.onFailure { tmp.delete() }
        }
        count
    }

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

    /** Deletes originals of notes that stayed deleted, and plain copies made to show them. */
    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        trash.deleteRecursively()
        opened.deleteRecursively()
        // Folders left by notes deleted some other way.
        val live = dao.all().map { it.noteId.toString() }.toSet()
        root.listFiles()?.filter { it.name !in live }?.forEach { it.deleteRecursively() }
    }

    /** Removes every attachment, files and rows. */
    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dao.deleteAll()
        root.deleteRecursively()
        trash.deleteRecursively()
        opened.deleteRecursively()
    }

    companion object {
        const val ROOT = "attachments"
        const val OPENED = "opened"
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
