package com.example.moneymanager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.model.AppNotificationType
import com.example.moneymanager.domain.repository.AuthRepository
import com.example.moneymanager.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    authRepository: AuthRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<AppNotificationType?>(null)
    val selectedFilter: StateFlow<AppNotificationType?> = _selectedFilter.asStateFlow()

    private val currentUidFlow = authRepository.currentUser

    private val allNotifications: StateFlow<List<AppNotification>> = currentUidFlow
        .flatMapLatest { user ->
            notificationRepository.observeNotifications(user?.id ?: "local")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredNotifications: StateFlow<List<AppNotification>> = combine(
        allNotifications,
        _selectedFilter
    ) { list, filter ->
        if (filter == null) list else list.filter { it.type == filter }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadCount: StateFlow<Int> = currentUidFlow
        .flatMapLatest { user ->
            notificationRepository.observeUnreadCount(user?.id ?: "local")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val totalCount: StateFlow<Int> = allNotifications
        .combine(_selectedFilter) { list, _ -> list.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun selectFilter(type: AppNotificationType?) {
        _selectedFilter.value = type
    }

    fun markAsRead(id: String) {
        viewModelScope.launch {
            notificationRepository.markAsRead(id)
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            notificationRepository.markAllAsRead("")
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            notificationRepository.deleteNotification(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            notificationRepository.clearAll("")
        }
    }
}
