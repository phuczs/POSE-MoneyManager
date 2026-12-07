package com.example.moneymanager

import com.example.moneymanager.data.local.AppNotificationDao
import com.example.moneymanager.data.local.AppNotificationEntity
import com.example.moneymanager.data.repository.RoomNotificationRepositoryImpl
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.model.AppNotificationType
import com.example.moneymanager.domain.model.User
import com.example.moneymanager.domain.repository.AuthRepository
import com.example.moneymanager.ui.viewmodel.NotificationsViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeAppNotificationDao : AppNotificationDao {
    private val rows = MutableStateFlow<List<AppNotificationEntity>>(emptyList())

    override fun observeNotifications(userId: String): Flow<List<AppNotificationEntity>> =
        rows.map { list -> list.filter { it.userId == userId }.sortedByDescending { it.timestamp } }

    override fun observeUnreadCount(userId: String): Flow<Int> =
        rows.map { list -> list.count { it.userId == userId && !it.isRead } }

    override suspend fun insert(entity: AppNotificationEntity) {
        rows.value = rows.value.filterNot { it.id == entity.id } + entity
    }

    override suspend fun markAsRead(id: String) {
        rows.value = rows.value.map { if (it.id == id) it.copy(isRead = true) else it }
    }

    override suspend fun markAllAsRead(userId: String) {
        rows.value = rows.value.map { if (it.userId == userId) it.copy(isRead = true) else it }
    }

    override suspend fun deleteById(id: String) {
        rows.value = rows.value.filterNot { it.id == id }
    }

    override suspend fun clearAll(userId: String) {
        rows.value = rows.value.filterNot { it.userId == userId }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsCenterTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `roomNotificationRepository saves, filters per user, marks read, and clears cleanly`() = runTest {
        val dao = FakeAppNotificationDao()
        val firebaseUser = mockk<FirebaseUser>(relaxed = true).also { every { it.uid } returns "user_1" }
        val auth = mockk<FirebaseAuth>(relaxed = true).also { every { it.currentUser } returns firebaseUser }
        val repo = RoomNotificationRepositoryImpl(dao, auth, Dispatchers.Unconfined)

        repo.saveNotification(
            AppNotification(
                id = "n1",
                type = AppNotificationType.BUDGET_ALERT,
                title = "Budget Alert: Food",
                message = "Reached 90%",
                timestamp = 1000L
            )
        )
        repo.saveNotification(
            AppNotification(
                id = "n2",
                type = AppNotificationType.BANK_BALANCE,
                title = "VCB -50.000đ",
                message = "Highlands Coffee",
                timestamp = 2000L
            )
        )

        val list = repo.observeNotifications("user_1").first()
        assertEquals(2, list.size)
        assertEquals("n2", list.first().id) // Newest first
        assertEquals(2, repo.observeUnreadCount("user_1").first())

        repo.markAsRead("n2")
        assertEquals(1, repo.observeUnreadCount("user_1").first())

        repo.markAllAsRead("user_1")
        assertEquals(0, repo.observeUnreadCount("user_1").first())

        repo.deleteNotification("n1")
        assertEquals(1, repo.observeNotifications("user_1").first().size)

        repo.clearAll("user_1")
        assertTrue(repo.observeNotifications("user_1").first().isEmpty())
    }

    @Test
    fun `notificationsViewModel filters by notification type and tracks unread count`() = runTest {
        val dao = FakeAppNotificationDao()
        val firebaseUser = mockk<FirebaseUser>(relaxed = true).also { every { it.uid } returns "u1" }
        val firebaseAuth = mockk<FirebaseAuth>(relaxed = true).also { every { it.currentUser } returns firebaseUser }
        val repo = RoomNotificationRepositoryImpl(dao, firebaseAuth, testDispatcher)
        val authRepo = mockk<AuthRepository>(relaxed = true).also {
            every { it.currentUser } returns flowOf(User(id = "u1", displayName = "Test"))
        }

        repo.saveNotification(
            AppNotification(id = "a", type = AppNotificationType.BUDGET_ALERT, title = "Budget", message = "95%", timestamp = 100L)
        )
        repo.saveNotification(
            AppNotification(id = "b", type = AppNotificationType.AI_COACH, title = "AI Digest", message = "Weekly summary", timestamp = 200L)
        )

        val vm = NotificationsViewModel(repo, authRepo)
        val job1 = backgroundScope.launch { vm.unreadCount.collect {} }
        val job2 = backgroundScope.launch { vm.filteredNotifications.collect {} }
        advanceUntilIdle()

        assertEquals(2, vm.unreadCount.value)
        assertEquals(2, vm.filteredNotifications.value.size)

        vm.selectFilter(AppNotificationType.BUDGET_ALERT)
        advanceUntilIdle()
        assertEquals(1, vm.filteredNotifications.value.size)
        assertEquals("a", vm.filteredNotifications.value.single().id)

        vm.markAllAsRead()
        advanceUntilIdle()
        assertEquals(0, vm.unreadCount.value)
        job1.cancel()
        job2.cancel()
    }
}
