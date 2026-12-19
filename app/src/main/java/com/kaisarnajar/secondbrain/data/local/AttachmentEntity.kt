package com.kaisarnajar.secondbrain.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * An original file kept with a note: the PDF, photo or document it was imported from,
 * or a voice recording. The file itself is in `files/attachments/<noteId>/`, at [path]
 * relative to the app's files folder. Deleting a note deletes its rows; the files are
 * removed by [com.kaisarnajar.secondbrain.data.AttachmentStore].
 */
@Entity(
    tableName = "attachments",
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
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    /** The name it had when imported, e.g. "trip-notes.pdf". */
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** Relative to the app's files folder, e.g. "attachments/12/trip-notes.pdf". */
    val path: String,
    val createdAt: Long
)
