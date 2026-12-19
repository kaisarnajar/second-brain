package com.kaisarnajar.secondbrain.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConversationDaoTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
    ).build()
    private val dao = db.conversationDao()

    @After
    fun tearDown() = db.close()

    @Test
    fun listShowsLatestAnswerAndNewestFirst() = runBlocking<Unit> {
        val a = dao.insertConversation(ConversationEntity(title = "Car?", createdAt = 1, updatedAt = 1))
        dao.insertMessage(MessageEntity(conversationId = a, fromUser = true, text = "Car?", createdAt = 1))
        val answer = dao.insertMessage(MessageEntity(conversationId = a, fromUser = false, text = "…", createdAt = 2))
        dao.updateMessage(answer, "4,200 [1]", SourceCodec.encode(listOf(SourceRef(1, 7, "Car service"))))
        val b = dao.insertConversation(ConversationEntity(title = "Cake?", createdAt = 3, updatedAt = 3))

        val list = dao.observeConversations().first()
        assertEquals(listOf(b, a), list.map { it.id })
        assertEquals("4,200 [1]", list[1].preview)
        assertEquals(null, list[0].preview)
        assertEquals(listOf(SourceRef(1, 7, "Car service")), SourceCodec.decode(dao.messages(a)[1].sources))
    }

    @Test
    fun deletingAChatDeletesItsMessages() = runBlocking<Unit> {
        val a = dao.insertConversation(ConversationEntity(title = "x", createdAt = 1, updatedAt = 1))
        dao.insertMessage(MessageEntity(conversationId = a, fromUser = true, text = "x", createdAt = 1))
        dao.deleteConversation(a)
        assertTrue(dao.messages(a).isEmpty())
    }
}
