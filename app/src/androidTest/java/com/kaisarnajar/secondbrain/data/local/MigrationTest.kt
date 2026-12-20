package com.kaisarnajar.secondbrain.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate1To2_keepsNotesAndFillsNewColumns() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp) VALUES (1, 'Old', 'Body', 1234)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2)

        db.query("SELECT title, content, pinned, tags, source, createdAt FROM notes WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Old", it.getString(0))
            assertEquals("Body", it.getString(1))
            assertEquals(0, it.getInt(2))
            assertEquals("", it.getString(3))
            assertEquals("", it.getString(4))
            assertEquals(1234L, it.getLong(5))
        }
    }

    @Test
    fun migrate2To3_addsChunksAndKeepsNotes() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO notes (id, title, content, timestamp, pinned, tags, source, createdAt) " +
                    "VALUES (7, 'Kept', 'Body', 5, 1, ',a,', '', 5)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3)

        db.query("SELECT title, pinned FROM notes WHERE id = 7").use {
            it.moveToFirst()
            assertEquals("Kept", it.getString(0))
            assertEquals(1, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM chunks").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migrate3To4_addsChatTables() {
        helper.createDatabase(dbName, 3).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp, pinned, tags, source, createdAt) VALUES (9, 'Kept', 'B', 1, 0, '', '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)
        db.query("SELECT COUNT(*) FROM notes").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM conversations").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test
    fun migrate4To5_addsAttachments() {
        helper.createDatabase(dbName, 4).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp, pinned, tags, source, createdAt) VALUES (3, 'Kept', 'C', 1, 0, '', '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_4_5)
        db.execSQL("INSERT INTO attachments (noteId, fileName, mimeType, sizeBytes, path, createdAt) VALUES (3, 'a.pdf', 'application/pdf', 10, 'attachments/3/a.pdf', 1)")
        db.query("SELECT COUNT(*) FROM attachments").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM notes").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
    }

    @Test
    fun migrate5To6_addsFolders() {
        helper.createDatabase(dbName, 5).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp, pinned, tags, source, createdAt) VALUES (4, 'Loose', 'C', 1, 0, '', '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6)
        db.query("SELECT folderId FROM notes WHERE id = 4").use { it.moveToFirst(); assertTrue(it.isNull(0)) }
        db.execSQL("INSERT INTO folders (name, createdAt) VALUES ('Work', 1)")
        db.execSQL("UPDATE notes SET folderId = 1 WHERE id = 4")
        db.query("SELECT f.name FROM notes n JOIN folders f ON f.id = n.folderId").use { it.moveToFirst(); assertEquals("Work", it.getString(0)) }
    }

    @Test
    fun migrateAll_from1() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp) VALUES (1, 'Old', 'Body', 5)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 7, true, *ALL_MIGRATIONS)
        db.query("SELECT title FROM notes").use { it.moveToFirst(); assertEquals("Old", it.getString(0)) }
    }

    @Test
    fun migrate6To7_indexesExistingNotesAndKeepsUp() {
        helper.createDatabase(dbName, 6).apply {
            execSQL("INSERT INTO notes (id, title, content, timestamp, pinned, tags, source, createdAt) VALUES (5, 'Bike', 'New chain fitted', 1, 0, '', '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 7, true, MIGRATION_6_7)
        db.query("SELECT rowid FROM notes_fts WHERE notes_fts MATCH 'chain*'").use { it.moveToFirst(); assertEquals(5, it.getInt(0)) }
        db.execSQL("UPDATE notes SET content = 'Tyres pumped' WHERE id = 5")
        db.query("SELECT COUNT(*) FROM notes_fts WHERE notes_fts MATCH 'chain*'").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM notes_fts WHERE notes_fts MATCH 'tyres'").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
    }
}
