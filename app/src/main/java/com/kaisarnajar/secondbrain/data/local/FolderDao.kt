package com.kaisarnajar.secondbrain.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    /** Folders A to Z, each with its number of notes. */
    @Query(
        """
        SELECT f.id AS id, f.name AS name, COUNT(n.id) AS count
        FROM folders f LEFT JOIN notes n ON n.folderId = f.id
        GROUP BY f.id ORDER BY f.name COLLATE NOCASE
        """
    )
    fun observeWithCounts(): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    suspend fun all(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun byName(name: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun byId(id: Long): FolderEntity?

    @Insert
    suspend fun insert(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :id")
    suspend fun emptyFolder(id: Long)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteRow(id: Long)

    /** Deletes the folder; its notes stay, in no folder. */
    @Transaction
    suspend fun delete(id: Long) {
        emptyFolder(id)
        deleteRow(id)
    }

    @Query("UPDATE notes SET folderId = :folderId WHERE id = :noteId")
    suspend fun moveNote(noteId: Long, folderId: Long?)

    @Query("DELETE FROM folders")
    suspend fun deleteAll()

    /** Notes in no folder. */
    @Query("SELECT COUNT(*) FROM notes WHERE folderId IS NULL")
    fun observeLooseCount(): Flow<Int>
}

/** Folder names: one line, trimmed, at most 40 characters. */
object FolderNames {
    const val MAX = 40
    fun clean(name: String): String = name.replace(Regex("\\s+"), " ").trim().take(MAX)
}
