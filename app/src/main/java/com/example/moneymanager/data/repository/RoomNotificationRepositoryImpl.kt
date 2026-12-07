package com.example.moneymanager.data.repository

import com.example.moneymanager.data.local.AppNotificationDao
import com.example.moneymanager.data.local.AppNotificationEntity
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.repository.NotificationRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room-backed implementation of [NotificationRepository] scoped per user.
 */
@Singleton
class RoomNotificationRepositoryImpl internal constructor(
    private val dao: AppNotificationDao,
    private val auth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher
) : NotificationRepository {

    @Inject
    constructor(
        dao: AppNotificationDao,
        auth: FirebaseAuth
    ) : this(dao, auth, Dispatchers.IO)

    private fun resolveUserId(explicitUserId: String = ""): String =
        explicitUserId.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.uid.orEmpty().ifBlank { "local" }

    override fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        dao.observeNotifications(resolveUserId(userId))
            .map { list -> list.map { it.toDomain() } }

    override fun observeUnreadCount(userId: String): Flow<Int> =
        dao.observeUnreadCount(resolveUserId(userId))

    override suspend fun saveNotification(notification: AppNotification) {
        withContext(ioDispatcher) {
            val resolved = notification.copy(
                id = notification.id.ifBlank { UUID.randomUUID().toString() },
                userId = resolveUserId(notification.userId)
            )
            dao.insert(AppNotificationEntity.fromDomain(resolved))
        }
    }

    override suspend fun markAsRead(notificationId: String) {
        withContext(ioDispatcher) {
            dao.markAsRead(notificationId)
        }
    }

    override suspend fun markAllAsRead(userId: String) {
        withContext(ioDispatcher) {
            dao.markAllAsRead(resolveUserId(userId))
        }
    }

    override suspend fun deleteNotification(notificationId: String) {
        withContext(ioDispatcher) {
            dao.deleteById(notificationId)
        }
    }

    override suspend fun clearAll(userId: String) {
        withContext(ioDispatcher) {
            dao.clearAll(resolveUserId(userId))
        }
    }
}
