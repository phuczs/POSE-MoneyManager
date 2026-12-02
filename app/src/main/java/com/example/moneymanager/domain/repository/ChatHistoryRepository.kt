package com.example.moneymanager.domain.repository

import com.example.moneymanager.domain.model.ChatMessage
import com.example.moneymanager.domain.model.ChatSession
import kotlinx.coroutines.flow.Flow

interface ChatHistoryRepository {
    // --- Sessions ---
    fun getSessions(userId: String): Flow<List<ChatSession>>
    suspend fun getOrCreateLatestSession(userId: String, defaultTitle: String): ChatSession
    suspend fun createNewSession(userId: String, title: String): ChatSession
    suspend fun updateSessionTitle(sessionId: String, title: String): Result<Unit>
    suspend fun deleteSession(sessionId: String): Result<Unit>

    // --- Messages ---
    fun getMessages(userId: String): Flow<List<ChatMessage>>
    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessage>>
    suspend fun saveMessage(userId: String, sessionId: String, message: ChatMessage): Result<Unit>
    suspend fun saveMessage(userId: String, message: ChatMessage): Result<Unit>
    suspend fun clearHistory(userId: String): Result<Unit>
    suspend fun clearSession(sessionId: String): Result<Unit>
}
