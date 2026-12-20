package com.kaisarnajar.secondbrain.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, timestamp DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    /** Every note, once (for indexing and backups). */
    @Query("SELECT * FROM notes ORDER BY id")
    suspend fun allNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' ORDER BY pinned DESC, timestamp DESC")
    fun searchNotes(query: String): Flow<List<NoteEntity>>

    /**
     * Notes matching an optional text [query], an optional normalized [tag] (empty = any) and
     * a [folder]: [FOLDER_ANY], [FOLDER_NONE] for notes in no folder, or a folder's id.
     */
    @Query(
        """
        SELECT * FROM notes
        WHERE (:tag = '' OR tags LIKE '%,' || :tag || ',%')
          AND (:folder = 0 OR (:folder = -1 AND folderId IS NULL) OR folderId = :folder)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%')
        ORDER BY pinned DESC, timestamp DESC
        """
    )
    fun observeNotes(query: String, tag: String, folder: Long = FOLDER_ANY): Flow<List<NoteEntity>>

    @Query("SELECT tags FROM notes WHERE tags != ''")
    fun observeTagColumns(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @androidx.room.Update
    suspend fun updateNote(note: NoteEntity)

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)

    companion object {
        const val FOLDER_ANY = 0L
        const val FOLDER_NONE = -1L
    }

    /** Deletes every note (and, through the database, its search sections). */
    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

