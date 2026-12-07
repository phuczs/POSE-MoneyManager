package com.example.moneymanager.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.model.AppNotificationType

@Entity(
    tableName = "app_notifications",
    indices = [
        Index(value = ["userId", "timestamp"]),
        Index(value = ["userId", "isRead"])
    ]
)
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val title: String,
    val message: String,
    val timestamp: Long,
    val isRead: Boolean,
    val navTarget: String
) {
    fun toDomain(): AppNotification = AppNotification(
        id = id,
        userId = userId,
        type = AppNotificationType.fromString(type),
        title = title,
        message = message,
        timestamp = timestamp,
        isRead = isRead,
        navTarget = navTarget
    )

    companion object {
        fun fromDomain(model: AppNotification): AppNotificationEntity = AppNotificationEntity(
            id = model.id,
            userId = model.userId,
            type = model.type.name,
            title = model.title,
            message = model.message,
            timestamp = model.timestamp,
            isRead = model.isRead,
            navTarget = model.navTarget
        )
    }
}
