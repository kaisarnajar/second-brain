package com.kaisarnajar.secondbrain.ask

import com.kaisarnajar.secondbrain.data.local.ConversationDao
import com.kaisarnajar.secondbrain.data.local.ConversationEntity
import com.kaisarnajar.secondbrain.data.local.ConversationSummary
import com.kaisarnajar.secondbrain.data.local.MessageEntity
import com.kaisarnajar.secondbrain.data.local.SourceCodec
import com.kaisarnajar.secondbrain.data.local.SourceRef
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Saves Ask chats on the phone so they can be read again later. */
class ChatRepository @Inject constructor(private val dao: ConversationDao) {

    fun conversations(): Flow<List<ConversationSummary>> = dao.observeConversations()

    suspend fun messages(conversationId: Long): List<MessageEntity> = dao.messages(conversationId)

    suspend fun start(firstQuestion: String, now: Long = System.currentTimeMillis()): Long =
        dao.insertConversation(ConversationEntity(title = firstQuestion.trim().take(TITLE_LENGTH), createdAt = now, updatedAt = now))

    suspend fun addQuestion(conversationId: Long, text: String, now: Long = System.currentTimeMillis()): Long {
        dao.touch(conversationId, now)
        return dao.insertMessage(MessageEntity(conversationId = conversationId, fromUser = true, text = text, createdAt = now))
    }

    /** An empty answer, filled in by [saveAnswer] once written. */
    suspend fun addAnswer(conversationId: Long, now: Long = System.currentTimeMillis()): Long =
        dao.insertMessage(MessageEntity(conversationId = conversationId, fromUser = false, text = "", createdAt = now))

    suspend fun saveAnswer(messageId: Long, text: String, sources: List<SourceRef>) =
        dao.updateMessage(messageId, text, SourceCodec.encode(sources))

    suspend fun delete(conversationId: Long) = dao.deleteConversation(conversationId)

    suspend fun deleteAll() = dao.deleteAll()

    private companion object {
        const val TITLE_LENGTH = 80
    }
}
