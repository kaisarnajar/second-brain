package com.kaisarnajar.secondbrain.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notes", indices = [Index("folderId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val content: String,
    /** Last time the note was changed. */
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val pinned: Boolean = false,
    /** Tags encoded by [NoteTags]: ",work,ideas," (empty string for none). */
    @ColumnInfo(defaultValue = "")
    val tags: String = "",
    /** Where an imported note came from, e.g. "trip-notes.pdf · PDF". Empty for typed notes. */
    @ColumnInfo(defaultValue = "")
    val source: String = "",
    @ColumnInfo(defaultValue = "0")
    val createdAt: Long = System.currentTimeMillis(),
    /** The folder the note is in; null for none. */
    val folderId: Long? = null
)
