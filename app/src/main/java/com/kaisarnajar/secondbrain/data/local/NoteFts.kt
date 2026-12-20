package com.kaisarnajar.secondbrain.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions

/**
 * The keyword index: every word of each note's title and text, kept in step with the notes
 * table by SQLite itself. Words are split the Unicode way, so it works beyond English.
 */
@Fts4(contentEntity = NoteEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "notes_fts")
data class NoteFts(
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "content") val content: String
)

/** A note the keyword index found, with SQLite's match statistics for ranking. */
data class FtsHit(val noteId: Long, val info: ByteArray)
