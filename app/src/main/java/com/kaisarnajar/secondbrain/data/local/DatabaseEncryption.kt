package com.kaisarnajar.secondbrain.data.local

import android.util.Log
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

/**
 * Turns the notes database into an encrypted one, once.
 *
 * Earlier versions kept it as a plain SQLite file. This copies everything into a new
 * encrypted file with SQLCipher, checks the copy, then swaps it in and removes the plain one.
 * If anything fails, the plain file is left as it was and the copy is thrown away.
 */
object DatabaseEncryption {

    private const val TAG = "DatabaseEncryption"
    private val PLAIN_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    init {
        System.loadLibrary("sqlcipher")
    }

    /** What's on disk for the database. */
    enum class State { NONE, PLAIN, ENCRYPTED }

    fun stateOf(db: File): State {
        if (!db.exists() || db.length() == 0L) return State.NONE
        val head = ByteArray(PLAIN_HEADER.size)
        val read = db.inputStream().use { it.read(head) }
        return if (read == head.size && head.contentEquals(PLAIN_HEADER)) State.PLAIN else State.ENCRYPTED
    }

    /**
     * Encrypts [db] in place with [passphrase]. Returns true when it was plain and is now
     * encrypted, false when there was nothing to do.
     */
    fun encrypt(db: File, passphrase: ByteArray): Boolean {
        val copy = File(db.path + ".encrypting")
        // A finished copy whose move into place was cut short: finish the move.
        if (stateOf(db) == State.NONE && stateOf(copy) == State.ENCRYPTED) {
            deleteWithSidecars(db)
            copy.renameTo(db)
            return false
        }
        if (stateOf(db) != State.PLAIN) return false
        deleteWithSidecars(copy)
        try {
            // Opening with an empty key reads a plain file, its write-ahead log included. It's
            // allowed to create files so ATTACH can make the copy.
            val plain = SQLiteDatabase.openDatabase(
                db.path, ByteArray(0), null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY, null, null
            )
            val version: Int
            val count: Long
            try {
                version = plain.version
                count = countRows(plain)
                plain.rawExecSQL("ATTACH DATABASE '${copy.path}' AS secure KEY \"${String(passphrase, Charsets.US_ASCII)}\"")
                plain.rawExecSQL("SELECT sqlcipher_export('secure')")
                // Closing the connection detaches it. rawExecSQL only logs failures, so the copy
                // is checked below.
            } finally {
                plain.close()
            }
            // Check the copy on its own: it opens with the key and has every row. The export
            // doesn't bring the schema version, which Room needs, so set it here.
            val secure = SQLiteDatabase.openDatabase(copy.path, passphrase, null, SQLiteDatabase.OPEN_READWRITE, null, null)
            try {
                secure.version = version
                val copied = countRows(secure)
                check(copied == count) { "Copied $copied rows of $count" }
            } finally {
                secure.close()
            }
            check(stateOf(copy) == State.ENCRYPTED)
            deleteWithSidecars(db)
            check(copy.renameTo(db)) { "Couldn't move the encrypted copy into place" }
            Log.i(TAG, "Notes database encrypted")
            return true
        } catch (e: Exception) {
            deleteWithSidecars(copy)
            throw e
        }
    }

    /** Rows in every table, to check the copy has them all. */
    private fun countRows(db: SQLiteDatabase): Long {
        val tables = db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        return tables.sumOf { table ->
            db.rawQuery("SELECT COUNT(*) FROM \"$table\"").use { c -> c.moveToFirst(); c.getLong(0) }
        }
    }

    private fun deleteWithSidecars(db: File) {
        for (suffix in listOf("", "-wal", "-shm", "-journal")) File(db.path + suffix).delete()
    }
}
