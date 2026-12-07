package com.example.moneymanager.domain.repository

import com.example.moneymanager.domain.model.AppNotification
import kotlinx.coroutines.flow.Flow

/**
 * Domain contract for storing and observing notification history locally.
 */
interface NotificationRepository {
    fun observeNotifications(userId: String): Flow<List<AppNotification>>
    fun observeUnreadCount(userId: String): Flow<Int>
    suspend fun saveNotification(notification: AppNotification)
    suspend fun markAsRead(notificationId: String)
    suspend fun markAllAsRead(userId: String)
    suspend fun deleteNotification(notificationId: String)
    suspend fun clearAll(userId: String)
}
