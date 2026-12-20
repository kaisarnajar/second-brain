package com.kaisarnajar.secondbrain.data.repository

import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteTags
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepositoryImpl @Inject constructor(
    private val noteDao: NoteDao
) : NoteRepository {

    override fun getAllNotes(): Flow<List<NoteEntity>> {
        return noteDao.getAllNotes()
    }

    override fun searchNotes(query: String): Flow<List<NoteEntity>> {
        return noteDao.searchNotes(query)
    }

    override fun observeNotes(query: String, tag: String?, folder: Long): Flow<List<NoteEntity>> {
        return noteDao.observeNotes(query.trim(), tag.orEmpty(), folder)
    }

    override fun observeAllTags(): Flow<List<String>> {
        return noteDao.observeTagColumns().map { columns ->
            columns.flatMap(NoteTags::decode)
                .groupingBy { it }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key }
        }
    }

    override suspend fun getNoteById(id: Long): NoteEntity? {
        return noteDao.getNoteById(id)
    }

    override suspend fun insertNote(note: NoteEntity): Long {
        return noteDao.insertNote(note)
    }

    override suspend fun updateNote(note: NoteEntity) {
        noteDao.updateNote(note)
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        noteDao.setPinned(id, pinned)
    }

    override suspend fun deleteNoteById(id: Long) {
        noteDao.deleteNoteById(id)
    }

    override suspend fun findByTitle(title: String): NoteEntity? = noteDao.findByTitle(title.trim())

    override fun observeLinksTo(id: Long, title: String): Flow<List<NoteEntity>> = noteDao.observeLinksTo(id, title.trim())

    override suspend fun linksTo(id: Long, title: String): List<NoteEntity> = noteDao.linksTo(id, title.trim())

    override suspend fun titlesMatching(typed: String): List<String> = noteDao.titlesMatching(typed.trim())
}
