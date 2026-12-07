package com.example.moneymanager.domain.model

/** Categorizes stored in-app and system notifications shown in the Notification Center. */
enum class AppNotificationType {
    BUDGET_ALERT,
    BANK_BALANCE,
    RECURRING,
    AI_COACH;

    companion object {
        fun fromString(raw: String?): AppNotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUDGET_ALERT
    }
}

/** Pure domain model representing a persisted notification entry. */
data class AppNotification(
    val id: String = "",
    val userId: String = "",
    val type: AppNotificationType = AppNotificationType.BUDGET_ALERT,
    val title: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val navTarget: String = ""
)
