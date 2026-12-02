package com.example.moneymanager.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_sessions",
    indices = [
        Index(value = ["userId", "updatedAt"]),
        Index(value = ["userId"])
    ]
)
data class ChatSessionEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
)
