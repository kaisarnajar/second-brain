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
}
