package com.example.moneymanager.domain.model

import java.util.UUID

/**
 * Represents a conversation thread/session with the AI advisor.
 */
data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
