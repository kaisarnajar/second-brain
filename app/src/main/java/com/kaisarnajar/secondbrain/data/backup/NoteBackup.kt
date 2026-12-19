package com.kaisarnajar.secondbrain.data.backup

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import com.kaisarnajar.secondbrain.data.local.tagList
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backups are a ZIP of plain Markdown files, one per note, so they open in any text
 * editor or notes app. Each file starts with a small header:
 *
 * ```
 * ---
 * title: Car service
 * tags: car, money
 * pinned: true
 * created: 1734600000000
 * updated: 1734600000000
 * source: bill.pdf · PDF
 * ---
 * The note itself…
 * ```
 */
object NoteBackup {

    private const val MARKER = "second-brain-backup.txt"
    private const val FOLDER = "notes/"
    private const val MAX_FILE_BYTES = 5_000_000

    fun write(notes: List<NoteEntity>, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(MARKER))
            zip.write("Second Brain backup, format 1. Notes are in the notes folder as Markdown.\n".toByteArray())
            zip.closeEntry()
            val used = mutableSetOf<String>()
            notes.forEach { note ->
                var name = fileName(note)
                var n = 2
                while (!used.add(name)) name = fileName(note).removeSuffix(".md") + "-${n++}.md"
                zip.putNextEntry(ZipEntry(FOLDER + name))
                zip.write(encode(note).toByteArray())
                zip.closeEntry()
            }
        }
    }

    /** Notes in a backup (without ids). Files that aren't notes are skipped. */
    fun read(input: InputStream): List<NoteEntity> {
        val notes = mutableListOf<NoteEntity>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                // Only plain .md files in the notes folder; no paths that climb out.
                if (!entry.isDirectory && name.startsWith(FOLDER) && name.endsWith(".md") && ".." !in name) {
                    val bytes = zip.readNBytesCompat(MAX_FILE_BYTES)
                    decode(String(bytes))?.let { notes += it }
                }
                zip.closeEntry()
            }
        }
        return notes
    }

    fun encode(note: NoteEntity): String = buildString {
        append("---\n")
        append("title: ").append(oneLine(note.title)).append('\n')
        if (note.tagList.isNotEmpty()) append("tags: ").append(note.tagList.joinToString(", ")).append('\n')
        if (note.pinned) append("pinned: true\n")
        append("created: ").append(note.createdAt).append('\n')
        append("updated: ").append(note.timestamp).append('\n')
        if (note.source.isNotBlank()) append("source: ").append(oneLine(note.source)).append('\n')
        append("---\n")
        append(note.content)
    }

    fun decode(text: String): NoteEntity? {
        val normalized = text.replace("\r\n", "\n")
        if (!normalized.startsWith("---\n")) {
            // A plain Markdown file: first line is the title.
            if (normalized.isBlank()) return null
            val title = normalized.lineSequence().first().trimStart('#', ' ').take(120)
            val now = System.currentTimeMillis()
            return NoteEntity(title = title, content = normalized, timestamp = now, createdAt = now)
        }
        val end = normalized.indexOf("\n---\n", 3)
        if (end < 0) return null
        val header = normalized.substring(4, end).lines().mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }.toMap()
        val content = normalized.substring(end + 5)
        val now = System.currentTimeMillis()
        val updated = header["updated"]?.toLongOrNull() ?: now
        return NoteEntity(
            title = header["title"].orEmpty(),
            content = content,
            timestamp = updated,
            pinned = header["pinned"] == "true",
            tags = NoteTags.encode(header["tags"].orEmpty().split(',').map(NoteTags::normalize).filter { it.isNotEmpty() }),
            source = header["source"].orEmpty(),
            createdAt = header["created"]?.toLongOrNull() ?: updated
        )
    }

    private fun oneLine(s: String) = s.replace('\n', ' ').trim()

    private fun fileName(note: NoteEntity): String {
        val slug = note.title.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
            .trim('-')
            .take(50)
            .ifEmpty { "note" }
        return "$slug.md"
    }

    private fun ZipInputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() < max) {
            val n = read(buffer, 0, minOf(buffer.size, max - out.size()))
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
}
