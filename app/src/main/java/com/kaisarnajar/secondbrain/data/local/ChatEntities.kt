package com.kaisarnajar.secondbrain.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One Ask chat. [title] is the first question. */
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * A question or an answer in a chat. For answers, [sources] lists the notes it was based
 * on (see [SourceCodec]), so citations still work when the chat is reopened.
 */
@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val fromUser: Boolean,
    val text: String,
    val sources: String = "",
    val createdAt: Long
)

/** A chat in the history list, with its latest answer for a preview. */
data class ConversationSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val preview: String?
)

/** A cited note: the number used in the answer, the note, and its title at the time. */
data class SourceRef(val number: Int, val noteId: Long, val title: String)

/** Stores [SourceRef]s as text: one per line, "number|noteId|title". */
object SourceCodec {
    fun encode(sources: List<SourceRef>): String =
        sources.joinToString("\n") { "${it.number}|${it.noteId}|${it.title.replace('\n', ' ')}" }

    fun decode(text: String): List<SourceRef> =
        text.lineSequence().mapNotNull { line ->
            val parts = line.split('|', limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val number = parts[0].toIntOrNull() ?: return@mapNotNull null
            val noteId = parts[1].toLongOrNull() ?: return@mapNotNull null
            SourceRef(number, noteId, parts[2])
        }.toList()
}
