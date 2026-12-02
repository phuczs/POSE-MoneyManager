package com.example.moneymanager.data.repository

import com.example.moneymanager.data.local.ChatDao
import com.example.moneymanager.data.local.ChatMessageEntity
import com.example.moneymanager.data.local.ChatSessionEntity
import com.example.moneymanager.domain.model.ChatMessage
import com.example.moneymanager.domain.model.ChatSession
import com.example.moneymanager.domain.repository.ChatHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

class RoomChatHistoryRepositoryImpl @Inject constructor(
    private val chatDao: ChatDao
) : ChatHistoryRepository {

    override fun getSessions(userId: String): Flow<List<ChatSession>> {
        return chatDao.getSessions(userId).map { entities ->
            entities.map { entity ->
                ChatSession(
                    id = entity.id,
                    userId = entity.userId,
                    title = entity.title,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }
        }
    }

    override suspend fun getOrCreateLatestSession(userId: String, defaultTitle: String): ChatSession {
        val existingSessions = chatDao.getSessions(userId).first()
        if (existingSessions.isNotEmpty()) {
            val latest = existingSessions.first()
            return ChatSession(
                id = latest.id,
                userId = latest.userId,
                title = latest.title,
                createdAt = latest.createdAt,
                updatedAt = latest.updatedAt
            )
        }
        return createNewSession(userId, defaultTitle)
    }

    override suspend fun createNewSession(userId: String, title: String): ChatSession {
        val now = System.currentTimeMillis()
        val session = ChatSession(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = title,
            createdAt = now,
            updatedAt = now
        )
        val entity = ChatSessionEntity(
            id = session.id,
            userId = session.userId,
            title = session.title,
            createdAt = session.createdAt,
            updatedAt = session.updatedAt
        )
        chatDao.insertSession(entity)
        return session
    }

    override suspend fun updateSessionTitle(sessionId: String, title: String): Result<Unit> {
        return try {
            chatDao.updateSessionTitle(sessionId, title, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteSession(sessionId: String): Result<Unit> {
        return try {
            chatDao.deleteMessagesForSession(sessionId)
            chatDao.deleteSession(sessionId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getMessages(userId: String): Flow<List<ChatMessage>> {
        return chatDao.getMessages(userId).map { entities ->
            entities.map { entity ->
                ChatMessage(
                    id = entity.id,
                    sessionId = entity.sessionId,
                    content = entity.content,
                    isFromUser = entity.isFromUser,
                    timestamp = entity.timestamp,
                    isError = entity.isError
                )
            }
        }
    }

    override fun getMessagesForSession(sessionId: String): Flow<List<ChatMessage>> {
        return chatDao.getMessagesForSession(sessionId).map { entities ->
            entities.map { entity ->
                ChatMessage(
                    id = entity.id,
                    sessionId = entity.sessionId,
                    content = entity.content,
                    isFromUser = entity.isFromUser,
                    timestamp = entity.timestamp,
                    isError = entity.isError
                )
            }
        }
    }

    override suspend fun saveMessage(
        userId: String,
        sessionId: String,
        message: ChatMessage
    ): Result<Unit> {
        return try {
            val entity = ChatMessageEntity(
                id = message.id,
                sessionId = sessionId,
                userId = userId,
                content = message.content,
                isFromUser = message.isFromUser,
                timestamp = message.timestamp,
                isError = message.isError
            )
            chatDao.insert(entity)
            if (sessionId.isNotBlank()) {
                val existingSession = chatDao.getSessionById(sessionId)
                if (existingSession != null) {
                    chatDao.updateSession(existingSession.copy(updatedAt = message.timestamp))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveMessage(userId: String, message: ChatMessage): Result<Unit> {
        return saveMessage(userId, message.sessionId, message)
    }

    override suspend fun clearHistory(userId: String): Result<Unit> {
        return try {
            chatDao.clearHistory(userId)
            chatDao.clearAllSessions(userId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearSession(sessionId: String): Result<Unit> {
        return try {
            chatDao.deleteMessagesForSession(sessionId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
