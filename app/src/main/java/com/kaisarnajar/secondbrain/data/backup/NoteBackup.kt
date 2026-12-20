package com.kaisarnajar.secondbrain.data.backup

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import com.kaisarnajar.secondbrain.data.local.tagList
import java.io.File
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
 * folder: Car
 * ---
 * The note itself…
 * ```
 *
 * When originals are included, a note's files sit in `originals/<note file name>/`,
 * for example `originals/car-service/bill.pdf` next to `notes/car-service.md`.
 */
object NoteBackup {

    private const val MARKER = "second-brain-backup.txt"
    private const val FOLDER = "notes/"
    private const val ORIGINALS = "originals/"
    private const val MAX_FILE_BYTES = 5_000_000

    /** An original file to put in the backup: its name and where it is now. */
    /** A kept original: its name and how to read its plain bytes (the file, unless given). */
    data class Original(val name: String, val file: File, val open: () -> InputStream = { file.inputStream() })

    /** A note read back from a backup, with its originals copied out to temporary files. */
    data class Restored(val note: NoteEntity, val originals: List<Original>, val folder: String? = null)

    fun write(
        notes: List<NoteEntity>,
        out: OutputStream,
        folderOf: (NoteEntity) -> String? = { null },
        originals: (NoteEntity) -> List<Original> = { emptyList() }
    ) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(MARKER))
            zip.write("Second Brain backup, format 2. Notes are in the notes folder as Markdown; originals, if any, in the originals folder.\n".toByteArray())
            zip.closeEntry()
            val used = mutableSetOf<String>()
            notes.forEach { note ->
                var name = fileName(note)
                var n = 2
                while (!used.add(name)) name = fileName(note).removeSuffix(".md") + "-${n++}.md"
                zip.putNextEntry(ZipEntry(FOLDER + name))
                zip.write(encode(note, folderOf(note)).toByteArray())
                zip.closeEntry()
                val folder = ORIGINALS + name.removeSuffix(".md") + "/"
                originals(note).forEach { original ->
                    zip.putNextEntry(ZipEntry(folder + safeName(original.name)))
                    original.open().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** Notes in a backup (without ids). Files that aren't notes are skipped. */
    fun read(input: InputStream): List<NoteEntity> = readWithOriginals(input, tempDir = null).map { it.note }

    /**
     * Notes in a backup with their originals, which are copied into [tempDir] (skipped when
     * it's null). The caller moves them where they belong and deletes [tempDir].
     */
    fun readWithOriginals(input: InputStream, tempDir: File?): List<Restored> {
        val notes = linkedMapOf<String, Pair<NoteEntity, String?>>()
        val originals = mutableMapOf<String, MutableList<Original>>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                // Only plain files in the two folders; no paths that climb out.
                if (!entry.isDirectory && ".." !in name) {
                    if (name.startsWith(FOLDER) && name.endsWith(".md")) {
                        val bytes = zip.readNBytesCompat(MAX_FILE_BYTES)
                        val text = String(bytes)
                        decode(text)?.let { notes[name.removePrefix(FOLDER).removeSuffix(".md")] = it to folderIn(text) }
                    } else if (tempDir != null && name.startsWith(ORIGINALS)) {
                        val parts = name.removePrefix(ORIGINALS).split('/')
                        if (parts.size == 2 && parts[1].isNotEmpty()) {
                            val dir = File(tempDir, originals.size.toString()).apply { mkdirs() }
                            val file = File(dir, safeName(parts[1]))
                            file.outputStream().use { zip.copyTo(it) }
                            originals.getOrPut(parts[0]) { mutableListOf() } += Original(parts[1], file)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
        return notes.map { (base, found) -> Restored(found.first, originals[base].orEmpty(), found.second) }
    }

    /** Keeps letters, digits, dots, dashes and underscores. */
    private fun safeName(name: String): String =
        name.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('.', '_').take(120).ifEmpty { "file" }

    fun encode(note: NoteEntity, folder: String? = null): String = buildString {
        append("---\n")
        append("title: ").append(oneLine(note.title)).append('\n')
        if (note.tagList.isNotEmpty()) append("tags: ").append(note.tagList.joinToString(", ")).append('\n')
        if (note.pinned) append("pinned: true\n")
        append("created: ").append(note.createdAt).append('\n')
        append("updated: ").append(note.timestamp).append('\n')
        if (note.source.isNotBlank()) append("source: ").append(oneLine(note.source)).append('\n')
        if (!folder.isNullOrBlank()) append("folder: ").append(oneLine(folder)).append('\n')
        append("---\n")
        append(note.content)
    }

    /** The folder named in a note file's header, if any. */
    fun folderIn(text: String): String? = header(text.replace("\r\n", "\n"))?.get("folder")?.takeIf { it.isNotBlank() }

    private fun header(normalized: String): Map<String, String>? {
        if (!normalized.startsWith("---\n")) return null
        val end = normalized.indexOf("\n---\n", 3)
        if (end < 0) return null
        return normalized.substring(4, end).lines().mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }.toMap()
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
