package com.example.moneymanager.domain.repository

import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.domain.model.CapturedBankNotification
import kotlinx.coroutines.flow.StateFlow

/**
 * Domain contract for persistent application settings.
 *
 * Clean Architecture note:
 * - Previously [SettingsRepository] was a concrete class injected directly
 *   into ViewModels. Extracting this interface allows the domain layer to
 *   depend on the contract, not the SharedPreferences implementation.
 * - All settings are exposed as [StateFlow] for reactive UI binding.
 */
interface SettingsRepository {

    // ─── Notifications ───────────────────────────────────────────────────────
    val isNotificationsEnabled: StateFlow<Boolean>
    fun setNotificationsEnabled(enabled: Boolean)

    /** Session-scoped budget alert tracking (prevents notification spam). */
    fun hasAlerted(budgetId: String): Boolean
    fun setAlerted(budgetId: String)

    // ─── Language ─────────────────────────────────────────────────────────────
    /** BCP-47 language code, e.g. "vi" or "en". */
    val currentLanguage: StateFlow<String>
    fun setLanguage(languageCode: String)

    // ─── Customization ────────────────────────────────────────────────────────
    /** Accent color as a hex string, e.g. "#FF6B35". Empty means use theme default. */
    val accentColorHex: StateFlow<String>
    fun setAccentColorHex(hexCode: String)

    /** Ordered list of widget identifiers for the dashboard. */
    val dashboardWidgetsOrder: StateFlow<List<String>>
    fun setDashboardWidgetsOrder(order: List<String>)

    // ─── Onboarding & Currency ────────────────────────────────────────────────
    val hasCompletedOnboarding: StateFlow<Boolean>
    fun setOnboardingCompleted(completed: Boolean = true)
    fun checkUserOnboarding(userId: String)
    suspend fun syncFromRemote(userId: String)

    val selectedCurrency: StateFlow<String>
    fun setCurrency(currencyCode: String)

    // ─── Bank Notification Sync & Developer Mode ──────────────────────────────
    val isDeveloperModeEnabled: StateFlow<Boolean>
    fun setDeveloperModeEnabled(enabled: Boolean)

    val isBankNotificationSyncEnabled: StateFlow<Boolean>
    fun setBankNotificationSyncEnabled(enabled: Boolean)

    val monitoredBankPackages: StateFlow<Set<String>>
    fun toggleMonitoredBankPackage(packageName: String, enabled: Boolean)

    val allowShellTestNotifications: StateFlow<Boolean>
    fun setAllowShellTestNotifications(enabled: Boolean)

    val recentCapturedNotifications: StateFlow<List<CapturedBankNotification>>
    fun recordCapturedNotification(entry: CapturedBankNotification)

    // ─── AI / Ollama Endpoint ─────────────────────────────────────────────────
    val ollamaBaseUrl: StateFlow<String>
    fun setOllamaBaseUrl(url: String)

    // ─── Appearance / Theme Mode ──────────────────────────────────────────────
    val themeMode: StateFlow<AppThemeMode>
    fun setThemeMode(mode: AppThemeMode)
}
