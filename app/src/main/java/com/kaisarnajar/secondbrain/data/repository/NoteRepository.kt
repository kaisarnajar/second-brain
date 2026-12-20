package com.kaisarnajar.secondbrain.data.repository

import com.kaisarnajar.secondbrain.data.local.NoteEntity
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getAllNotes(): Flow<List<NoteEntity>>
    fun searchNotes(query: String): Flow<List<NoteEntity>>
    fun observeNotes(query: String, tag: String?, folder: Long = com.kaisarnajar.secondbrain.data.local.NoteDao.FOLDER_ANY): Flow<List<NoteEntity>>
    /** Every tag in use, most used first. */
    fun observeAllTags(): Flow<List<String>>
    suspend fun getNoteById(id: Long): NoteEntity?
    suspend fun insertNote(note: NoteEntity): Long
    suspend fun updateNote(note: NoteEntity)
    suspend fun setPinned(id: Long, pinned: Boolean)
    suspend fun deleteNoteById(id: Long)
    suspend fun findByTitle(title: String): NoteEntity?
    fun observeLinksTo(id: Long, title: String): Flow<List<NoteEntity>>
    suspend fun linksTo(id: Long, title: String): List<NoteEntity>
    suspend fun titlesMatching(typed: String): List<String>
}
