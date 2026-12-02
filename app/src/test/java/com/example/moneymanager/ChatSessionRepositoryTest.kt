package com.example.moneymanager

import com.example.moneymanager.data.local.ChatDao
import com.example.moneymanager.data.local.ChatMessageEntity
import com.example.moneymanager.data.local.ChatSessionEntity
import com.example.moneymanager.data.repository.RoomChatHistoryRepositoryImpl
import com.example.moneymanager.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChatSessionRepositoryTest {

    private lateinit var fakeChatDao: FakeChatDao
    private lateinit var repository: RoomChatHistoryRepositoryImpl

    @Before
    fun setUp() {
        fakeChatDao = FakeChatDao()
        repository = RoomChatHistoryRepositoryImpl(fakeChatDao)
    }

    @Test
    fun testCreateNewSessionAndRetrieve() = runBlocking {
        val userId = "user_123"
        val session = repository.createNewSession(userId, "Tư vấn chi tiêu tháng 11")

        assertNotNull(session.id)
        assertEquals("user_123", session.userId)
        assertEquals("Tư vấn chi tiêu tháng 11", session.title)

        val sessions = repository.getSessions(userId).first()
        assertEquals(1, sessions.size)
        assertEquals(session.id, sessions.first().id)
        assertEquals("Tư vấn chi tiêu tháng 11", sessions.first().title)
    }

    @Test
    fun testSaveMessagesForDifferentSessions() = runBlocking {
        val userId = "user_123"
        val session1 = repository.createNewSession(userId, "Session 1")
        val session2 = repository.createNewSession(userId, "Session 2")

        val msg1 = ChatMessage(sessionId = session1.id, content = "Hello Session 1", isFromUser = true)
        val msg2 = ChatMessage(sessionId = session2.id, content = "Hello Session 2", isFromUser = true)

        repository.saveMessage(userId, session1.id, msg1)
        repository.saveMessage(userId, session2.id, msg2)

        val messagesSession1 = repository.getMessagesForSession(session1.id).first()
        val messagesSession2 = repository.getMessagesForSession(session2.id).first()

        assertEquals(1, messagesSession1.size)
        assertEquals("Hello Session 1", messagesSession1.first().content)

        assertEquals(1, messagesSession2.size)
        assertEquals("Hello Session 2", messagesSession2.first().content)
    }

    @Test
    fun testUpdateSessionTitle() = runBlocking {
        val userId = "user_123"
        val session = repository.createNewSession(userId, "Cuộc trò chuyện mới")

        repository.updateSessionTitle(session.id, "Lập ngân sách du lịch")

        val sessions = repository.getSessions(userId).first()
        assertEquals("Lập ngân sách du lịch", sessions.first().title)
    }

    @Test
    fun testDeleteSessionCleansUpMessages() = runBlocking {
        val userId = "user_123"
        val session = repository.createNewSession(userId, "To be deleted")
        val msg = ChatMessage(sessionId = session.id, content = "Will be deleted", isFromUser = true)
        repository.saveMessage(userId, session.id, msg)

        assertEquals(1, repository.getSessions(userId).first().size)
        assertEquals(1, repository.getMessagesForSession(session.id).first().size)

        repository.deleteSession(session.id)

        assertTrue(repository.getSessions(userId).first().isEmpty())
        assertTrue(repository.getMessagesForSession(session.id).first().isEmpty())
    }

    @Test
    fun testGetOrCreateLatestSession() = runBlocking {
        val userId = "user_456"
        // Initially empty -> creates new
        val created = repository.getOrCreateLatestSession(userId, "Default Chat")
        assertEquals("Default Chat", created.title)

        // Second call -> returns existing latest session
        val retrieved = repository.getOrCreateLatestSession(userId, "Ignored Title")
        assertEquals(created.id, retrieved.id)
        assertEquals("Default Chat", retrieved.title)
    }

    private class FakeChatDao : ChatDao {
        private val sessionsFlow = MutableStateFlow<List<ChatSessionEntity>>(emptyList())
        private val messagesFlow = MutableStateFlow<List<ChatMessageEntity>>(emptyList())

        override fun getSessions(userId: String): Flow<List<ChatSessionEntity>> {
            return sessionsFlow.map { list -> list.filter { it.userId == userId }.sortedByDescending { it.updatedAt } }
        }

        override suspend fun getSessionById(sessionId: String): ChatSessionEntity? {
            return sessionsFlow.value.find { it.id == sessionId }
        }

        override suspend fun insertSession(session: ChatSessionEntity) {
            val list = sessionsFlow.value.filterNot { it.id == session.id } + session
            sessionsFlow.value = list
        }

        override suspend fun updateSession(session: ChatSessionEntity) {
            insertSession(session)
        }

        override suspend fun updateSessionTitle(sessionId: String, title: String, updatedAt: Long) {
            val existing = sessionsFlow.value.find { it.id == sessionId }
            if (existing != null) {
                insertSession(existing.copy(title = title, updatedAt = updatedAt))
            }
        }

        override suspend fun deleteSession(sessionId: String) {
            sessionsFlow.value = sessionsFlow.value.filterNot { it.id == sessionId }
        }

        override suspend fun clearAllSessions(userId: String) {
            sessionsFlow.value = sessionsFlow.value.filterNot { it.userId == userId }
        }

        override fun getMessagesForSession(sessionId: String): Flow<List<ChatMessageEntity>> {
            return messagesFlow.map { list -> list.filter { it.sessionId == sessionId }.sortedBy { it.timestamp } }
        }

        override fun getMessages(userId: String): Flow<List<ChatMessageEntity>> {
            return messagesFlow.map { list -> list.filter { it.userId == userId }.sortedBy { it.timestamp } }
        }

        override suspend fun insert(message: ChatMessageEntity) {
            val list = messagesFlow.value.filterNot { it.id == message.id } + message
            messagesFlow.value = list
        }

        override suspend fun insertAll(messages: List<ChatMessageEntity>) {
            val newIds = messages.map { it.id }.toSet()
            val list = messagesFlow.value.filterNot { it.id in newIds } + messages
            messagesFlow.value = list
        }

        override suspend fun deleteMessagesForSession(sessionId: String) {
            messagesFlow.value = messagesFlow.value.filterNot { it.sessionId == sessionId }
        }

        override suspend fun clearHistory(userId: String) {
            messagesFlow.value = messagesFlow.value.filterNot { it.userId == userId }
        }
    }
}
