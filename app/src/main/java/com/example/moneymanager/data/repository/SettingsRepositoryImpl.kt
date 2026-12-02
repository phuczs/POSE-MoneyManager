package com.example.moneymanager.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.moneymanager.domain.model.BankAppRegistry
import com.example.moneymanager.domain.model.CapturedBankNotification
import com.example.moneymanager.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SharedPreferences-backed implementation of [SettingsRepository].
 *
 * Clean Architecture note:
 * - The [SharedPreferences] dependency stays in this data-layer class.
 *   The domain [SettingsRepository] interface knows nothing about Android storage.
 * - [_alertedBudgets] is now persisted in SharedPreferences to ensure that alerts
 *   are not lost or repeatedly triggered across app restarts.
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    // ─── Budget Alert Tracking ───────────────────────────────────────────────
    private val _alertedBudgets: MutableSet<String> =
        prefs.getStringSet(KEY_ALERTED_BUDGETS, emptySet())?.toMutableSet() ?: mutableSetOf()

    override fun hasAlerted(budgetId: String): Boolean = _alertedBudgets.contains(budgetId)
    
    override fun setAlerted(budgetId: String) { 
        _alertedBudgets.add(budgetId)
        prefs.edit().putStringSet(KEY_ALERTED_BUDGETS, _alertedBudgets.toSet()).apply()
    }

    // ─── Notifications ───────────────────────────────────────────────────────
    private val _isNotificationsEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    override val isNotificationsEnabled: StateFlow<Boolean> = _isNotificationsEnabled.asStateFlow()

    override fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _isNotificationsEnabled.value = enabled
    }

    // ─── Language ─────────────────────────────────────────────────────────────
    private val _currentLanguage =
        MutableStateFlow(prefs.getString(KEY_LANGUAGE, "vi") ?: "vi")
    override val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()

    override fun setLanguage(languageCode: String) {
        prefs.edit().putString(KEY_LANGUAGE, languageCode).apply()
        _currentLanguage.value = languageCode
    }

    // ─── Accent Color ─────────────────────────────────────────────────────────
    private val _accentColorHex =
        MutableStateFlow(prefs.getString(KEY_ACCENT_COLOR, "") ?: "")
    override val accentColorHex: StateFlow<String> = _accentColorHex.asStateFlow()

    override fun setAccentColorHex(hexCode: String) {
        prefs.edit().putString(KEY_ACCENT_COLOR, hexCode).apply()
        _accentColorHex.value = hexCode
    }

    // ─── Dashboard Widget Order ───────────────────────────────────────────────
    private val defaultWidgets = "AiInsight,Overview,RecentTransactions"
    private val _dashboardWidgetsOrder = MutableStateFlow(
        (prefs.getString(KEY_WIDGET_ORDER, defaultWidgets) ?: defaultWidgets)
            .split(",").filter { it.isNotBlank() }
    )
    override val dashboardWidgetsOrder: StateFlow<List<String>> =
        _dashboardWidgetsOrder.asStateFlow()

    override fun setDashboardWidgetsOrder(order: List<String>) {
        prefs.edit().putString(KEY_WIDGET_ORDER, order.joinToString(",")).apply()
        _dashboardWidgetsOrder.value = order
    }

    // ─── Onboarding & Currency ────────────────────────────────────────────────
    private fun getOnboardingKey(userId: String? = null): String {
        val uid = userId ?: try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        } catch (e: Exception) { null }
        return if (!uid.isNullOrBlank()) "${KEY_ONBOARDING_COMPLETED}_$uid" else KEY_ONBOARDING_COMPLETED
    }

    private val _hasCompletedOnboarding =
        MutableStateFlow(prefs.getBoolean(getOnboardingKey(), false))
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    override fun setOnboardingCompleted(completed: Boolean) {
        val key = getOnboardingKey()
        prefs.edit().putBoolean(key, completed).apply()
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
        _hasCompletedOnboarding.value = completed
    }

    override fun checkUserOnboarding(userId: String) {
        if (userId.isBlank()) {
            _hasCompletedOnboarding.value = false
            return
        }
        val isCompleted = prefs.getBoolean("${KEY_ONBOARDING_COMPLETED}_$userId", false)
        _hasCompletedOnboarding.value = isCompleted
    }

    private val _selectedCurrency =
        MutableStateFlow(prefs.getString(KEY_CURRENCY, "VND") ?: "VND")
    override val selectedCurrency: StateFlow<String> = _selectedCurrency.asStateFlow()

    override fun setCurrency(currencyCode: String) {
        prefs.edit().putString(KEY_CURRENCY, currencyCode).apply()
        _selectedCurrency.value = currencyCode
    }

    // ─── Bank Notification Sync & Developer Mode ──────────────────────────────
    private val _isDeveloperModeEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_DEVELOPER_MODE, false))
    override val isDeveloperModeEnabled: StateFlow<Boolean> = _isDeveloperModeEnabled.asStateFlow()

    override fun setDeveloperModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEVELOPER_MODE, enabled).apply()
        _isDeveloperModeEnabled.value = enabled
    }

    private val _isBankNotificationSyncEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_BANK_SYNC_ENABLED, true))
    override val isBankNotificationSyncEnabled: StateFlow<Boolean> =
        _isBankNotificationSyncEnabled.asStateFlow()

    override fun setBankNotificationSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BANK_SYNC_ENABLED, enabled).apply()
        _isBankNotificationSyncEnabled.value = enabled
    }

    private val _monitoredBankPackages = MutableStateFlow(
        prefs.getStringSet(KEY_MONITORED_BANK_PACKAGES, BankAppRegistry.defaultMonitoredPackages)
            ?.toSet() ?: BankAppRegistry.defaultMonitoredPackages
    )
    override val monitoredBankPackages: StateFlow<Set<String>> = _monitoredBankPackages.asStateFlow()

    override fun toggleMonitoredBankPackage(packageName: String, enabled: Boolean) {
        val updated = _monitoredBankPackages.value.toMutableSet().apply {
            if (enabled) add(packageName) else remove(packageName)
        }.toSet()
        prefs.edit().putStringSet(KEY_MONITORED_BANK_PACKAGES, updated).apply()
        _monitoredBankPackages.value = updated
    }

    private val _allowShellTestNotifications =
        MutableStateFlow(prefs.getBoolean(KEY_ALLOW_SHELL_TEST_NOTIFS, false))
    override val allowShellTestNotifications: StateFlow<Boolean> =
        _allowShellTestNotifications.asStateFlow()

    override fun setAllowShellTestNotifications(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_SHELL_TEST_NOTIFS, enabled).apply()
        _allowShellTestNotifications.value = enabled
    }

    private val _recentCapturedNotifications =
        MutableStateFlow<List<CapturedBankNotification>>(emptyList())
    override val recentCapturedNotifications: StateFlow<List<CapturedBankNotification>> =
        _recentCapturedNotifications.asStateFlow()

    override fun recordCapturedNotification(entry: CapturedBankNotification) {
        _recentCapturedNotifications.value =
            (listOf(entry) + _recentCapturedNotifications.value).take(15)
    }

    companion object {
        private const val KEY_ALERTED_BUDGETS = "alerted_budgets"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_LANGUAGE      = "app_language"
        private const val KEY_ACCENT_COLOR  = "app_accent_color"
        private const val KEY_WIDGET_ORDER  = "dashboard_widget_order"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_CURRENCY      = "selected_currency"
        private const val KEY_DEVELOPER_MODE = "developer_mode_enabled"
        private const val KEY_BANK_SYNC_ENABLED = "bank_notification_sync_enabled"
        private const val KEY_MONITORED_BANK_PACKAGES = "monitored_bank_packages"
        private const val KEY_ALLOW_SHELL_TEST_NOTIFS = "allow_shell_test_notifications"
    }
}
