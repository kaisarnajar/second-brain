package com.kaisarnajar.secondbrain.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One searchable section of a note and its embedding.
 *
 * [noteVersion] is the note's `timestamp` when the section was made, and [modelId] the
 * embedding model used: if either no longer matches, the note needs indexing again.
 * Deleting a note deletes its chunks.
 */
@Entity(
    tableName = "chunks",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class ChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    @ColumnInfo(name = "chunkIndex") val index: Int,
    val text: String,
    /** Float32 values, little-endian; see [VectorCodec]. */
    val vector: ByteArray,
    val modelId: String,
    val noteVersion: Long
) {
    // ByteArray needs content equality for data-class comparisons in tests.
    override fun equals(other: Any?): Boolean =
        other is ChunkEntity && id == other.id && noteId == other.noteId && index == other.index &&
            text == other.text && vector.contentEquals(other.vector) && modelId == other.modelId &&
            noteVersion == other.noteVersion

    override fun hashCode(): Int = id.hashCode() * 31 + vector.contentHashCode()
}

/** What's indexed for one note, without loading its vectors. */
data class IndexedNote(val noteId: Long, val noteVersion: Long, val modelId: String)
