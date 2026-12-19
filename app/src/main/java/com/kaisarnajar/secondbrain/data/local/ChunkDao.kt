package com.kaisarnajar.secondbrain.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChunkDao {

    @Insert
    suspend fun insertAll(chunks: List<ChunkEntity>)

    @Query("DELETE FROM chunks WHERE noteId = :noteId")
    suspend fun deleteForNote(noteId: Long)

    /** Swaps a note's chunks in one step so search never sees half an update. */
    @Transaction
    suspend fun replaceForNote(noteId: Long, chunks: List<ChunkEntity>) {
        deleteForNote(noteId)
        if (chunks.isNotEmpty()) insertAll(chunks)
    }

    @Query("SELECT * FROM chunks WHERE modelId = :modelId")
    suspend fun allForModel(modelId: String): List<ChunkEntity>

    @Query("SELECT * FROM chunks WHERE noteId = :noteId ORDER BY chunkIndex")
    suspend fun forNote(noteId: Long): List<ChunkEntity>

    /** One row per indexed note. */
    @Query("SELECT noteId, MAX(noteVersion) AS noteVersion, modelId FROM chunks GROUP BY noteId, modelId")
    suspend fun indexedNotes(): List<IndexedNote>

    @Query("SELECT COUNT(DISTINCT noteId) FROM chunks WHERE modelId = :modelId")
    fun observeIndexedNoteCount(modelId: String): Flow<Int>

    @Query("DELETE FROM chunks")
    suspend fun deleteAll()
}
