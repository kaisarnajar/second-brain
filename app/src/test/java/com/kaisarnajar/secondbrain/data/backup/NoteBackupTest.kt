package com.kaisarnajar.secondbrain.data.backup

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NoteBackupTest {

    private val note = NoteEntity(
        id = 4, title = "Car service", content = "---\nBrakes: 4,200\n\n## Next\nMarch",
        timestamp = 2000, pinned = true, tags = NoteTags.encode(listOf("car", "money")),
        source = "bill.pdf · PDF", createdAt = 1000
    )

    @Test
    fun noteRoundTrip() {
        assertEquals(note.copy(id = 0), NoteBackup.decode(NoteBackup.encode(note)))
    }

    @Test
    fun zipRoundTripKeepsEveryNote() {
        val notes = listOf(note, note.copy(id = 5, title = "Car service", content = "same title"), note.copy(id = 6, title = "", tags = ""))
        val bytes = ByteArrayOutputStream().also { NoteBackup.write(notes, it) }.toByteArray()
        val back = NoteBackup.read(ByteArrayInputStream(bytes))
        assertEquals(notes.map { it.copy(id = 0) }.toSet(), back.toSet())
    }

    @Test
    fun plainMarkdownFilesUseFirstLineAsTitle() {
        val n = NoteBackup.decode("# Ideas\n- one")!!
        assertEquals("Ideas", n.title)
        assertEquals("# Ideas\n- one", n.content)
        assertNull(NoteBackup.decode("   "))
    }

    @Test
    fun skipsFilesOutsideNotesAndPathTricks() {
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("notes/../evil.md")); zip.write("x".toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("other/a.md")); zip.write("x".toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("notes/ok.md")); zip.write("ok".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        assertEquals(listOf("ok"), NoteBackup.read(ByteArrayInputStream(bytes)).map { it.title })
    }

    @Test
    fun originalsTravelWithTheirNotes() {
        val dir = java.nio.file.Files.createTempDirectory("backup-test").toFile()
        try {
            val pdf = java.io.File(dir, "bill.pdf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val bill = com.kaisarnajar.secondbrain.data.local.NoteEntity(id = 1, title = "Car service", content = "Paid", timestamp = 5, createdAt = 5)
            val plain = com.kaisarnajar.secondbrain.data.local.NoteEntity(id = 2, title = "Plain", content = "Text", timestamp = 6, createdAt = 6)
            val out = java.io.ByteArrayOutputStream()
            NoteBackup.write(listOf(bill, plain), out) { note ->
                if (note.id == 1L) listOf(NoteBackup.Original("bill.pdf", pdf)) else emptyList()
            }
            val temp = java.io.File(dir, "restore")
            val restored = NoteBackup.readWithOriginals(java.io.ByteArrayInputStream(out.toByteArray()), temp)
            assertEquals(listOf("Car service", "Plain"), restored.map { it.note.title })
            val originals = restored.first().originals
            assertEquals(listOf("bill.pdf"), originals.map { it.name })
            assertEquals(listOf<Byte>(1, 2, 3), originals.single().file.readBytes().toList())
            assertEquals(emptyList<NoteBackup.Original>(), restored[1].originals)
            // Notes alone still read as before.
            assertEquals(2, NoteBackup.read(java.io.ByteArrayInputStream(out.toByteArray())).size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun foldersTravelByName() {
        val notes = listOf(
            NoteEntity(id = 1, title = "Oil change", content = "Every 10,000 km", folderId = 5),
            NoteEntity(id = 2, title = "Loose", content = "No folder")
        )
        val out = java.io.ByteArrayOutputStream()
        NoteBackup.write(notes, out, folderOf = { if (it.folderId == 5L) "Car" else null })
        val back = NoteBackup.readWithOriginals(java.io.ByteArrayInputStream(out.toByteArray()), tempDir = null)
        assertEquals(mapOf("Oil change" to "Car", "Loose" to null), back.associate { it.note.title to it.folder })
    }
}
