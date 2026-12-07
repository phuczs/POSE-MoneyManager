package com.example.moneymanager.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.moneymanager.BuildConfig
import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.domain.model.BankAppRegistry
import com.example.moneymanager.domain.model.CapturedBankNotification
import com.example.moneymanager.domain.repository.SettingsRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
class SettingsRepositoryImpl private constructor(
    private val context: Context,
    private val auth: FirebaseAuth?,
    private val firestore: FirebaseFirestore?,
    private val ioDispatcher: CoroutineDispatcher
) : SettingsRepository {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        auth: FirebaseAuth,
        firestore: FirebaseFirestore
    ) : this(context, auth, firestore, Dispatchers.IO)

    internal constructor(context: Context) : this(context, null, null, Dispatchers.IO)

    private val syncScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private inline fun commitPref(
        touchTimestamp: Boolean = true,
        block: SharedPreferences.Editor.() -> Unit
    ) {
        prefs.edit().apply {
            block()
            if (touchTimestamp) {
                putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            }
        }.commit()
    }

    private fun currentUserId(): String? = auth?.currentUser?.uid

    // ─── Budget Alert Tracking ───────────────────────────────────────────────
    private val _alertedBudgets: MutableSet<String> =
        prefs.getStringSet(KEY_ALERTED_BUDGETS, emptySet())?.toMutableSet() ?: mutableSetOf()

    override fun hasAlerted(budgetId: String): Boolean = _alertedBudgets.contains(budgetId)
    
    override fun setAlerted(budgetId: String) { 
        _alertedBudgets.add(budgetId)
        commitPref(touchTimestamp = false) {
            putStringSet(KEY_ALERTED_BUDGETS, _alertedBudgets.toSet())
        }
    }

    // ─── Notifications ───────────────────────────────────────────────────────
    private val _isNotificationsEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    override val isNotificationsEnabled: StateFlow<Boolean> = _isNotificationsEnabled.asStateFlow()

    override fun setNotificationsEnabled(enabled: Boolean) {
        commitPref { putBoolean(KEY_NOTIFICATIONS, enabled) }
        _isNotificationsEnabled.value = enabled
        scheduleRemotePush()
    }

    // ─── Language ─────────────────────────────────────────────────────────────
    private val _currentLanguage =
        MutableStateFlow(prefs.getString(KEY_LANGUAGE, "vi") ?: "vi")
    override val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()

    override fun setLanguage(languageCode: String) {
        commitPref { putString(KEY_LANGUAGE, languageCode) }
        _currentLanguage.value = languageCode
        scheduleRemotePush()
    }

    // ─── Accent Color ─────────────────────────────────────────────────────────
    private val _accentColorHex =
        MutableStateFlow(prefs.getString(KEY_ACCENT_COLOR, "") ?: "")
    override val accentColorHex: StateFlow<String> = _accentColorHex.asStateFlow()

    override fun setAccentColorHex(hexCode: String) {
        commitPref { putString(KEY_ACCENT_COLOR, hexCode) }
        _accentColorHex.value = hexCode
        scheduleRemotePush()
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
        commitPref { putString(KEY_WIDGET_ORDER, order.joinToString(",")) }
        _dashboardWidgetsOrder.value = order
        scheduleRemotePush()
    }

    // ─── Onboarding & Currency ────────────────────────────────────────────────
    private fun getOnboardingKey(userId: String? = null): String {
        val uid = userId ?: currentUserId()
        return if (!uid.isNullOrBlank()) "${KEY_ONBOARDING_COMPLETED}_$uid" else KEY_ONBOARDING_COMPLETED
    }

    private fun resolveUserOnboarding(userId: String?): Boolean {
        if (userId.isNullOrBlank()) {
            return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        }
        val userKey = "${KEY_ONBOARDING_COMPLETED}_$userId"
        if (prefs.contains(userKey)) {
            return prefs.getBoolean(userKey, false)
        }
        if (prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)) {
            commitPref(touchTimestamp = false) { putBoolean(userKey, true) }
            return true
        }
        return false
    }

    private val _hasCompletedOnboarding =
        MutableStateFlow(resolveUserOnboarding(currentUserId()))
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    override fun setOnboardingCompleted(completed: Boolean) {
        val key = getOnboardingKey()
        commitPref {
            putBoolean(key, completed)
            putBoolean(KEY_ONBOARDING_COMPLETED, completed)
        }
        _hasCompletedOnboarding.value = completed
        scheduleRemotePush()
    }

    override fun checkUserOnboarding(userId: String) {
        if (userId.isBlank()) {
            commitPref(touchTimestamp = false) {
                putBoolean(KEY_ONBOARDING_COMPLETED, false)
            }
            _hasCompletedOnboarding.value = false
            return
        }
        _hasCompletedOnboarding.value = resolveUserOnboarding(userId)
    }

    override suspend fun syncFromRemote(userId: String) {
        if (userId.isBlank()) return
        val db = firestore ?: return
        try {
            val snapshot = withTimeoutOrNull(5_000L) {
                withContext(ioDispatcher) {
                    db.collection(COLLECTION_USERS).document(userId).get().await()
                }
            } ?: return

            if (!snapshot.exists()) {
                if (_hasCompletedOnboarding.value || prefs.getLong(KEY_SETTINGS_UPDATED_AT, 0L) > 0L) {
                    pushSettingsToRemote(userId)
                }
                return
            }

            val remoteUpdatedAt = snapshot.getLong(FIELD_SETTINGS_UPDATED_AT) ?: 0L
            val localUpdatedAt = prefs.getLong(KEY_SETTINGS_UPDATED_AT, 0L)
            val remoteOnboarded = snapshot.getBoolean(FIELD_ONBOARDING_COMPLETED) == true

            if (remoteOnboarded && !_hasCompletedOnboarding.value) {
                commitPref(touchTimestamp = false) {
                    putBoolean("${KEY_ONBOARDING_COMPLETED}_$userId", true)
                    putBoolean(KEY_ONBOARDING_COMPLETED, true)
                }
                _hasCompletedOnboarding.value = true
            }

            if (localUpdatedAt == 0L || remoteUpdatedAt > localUpdatedAt) {
                val remoteLanguage = snapshot.getString(FIELD_LANGUAGE)?.takeIf { it.isNotBlank() }
                val remoteCurrency = snapshot.getString(FIELD_CURRENCY)?.takeIf { it.isNotBlank() }
                val remoteTheme = snapshot.getString(FIELD_THEME_MODE)
                val remoteAccent = snapshot.getString(FIELD_ACCENT_COLOR)
                val remoteNotifs = snapshot.getBoolean(FIELD_NOTIFICATIONS_ENABLED)
                val remoteWidgets = (snapshot.get(FIELD_WIDGET_ORDER) as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filter { it.isNotBlank() }
                val remoteOllama = snapshot.getString(FIELD_OLLAMA_BASE_URL)
                val remoteDevMode = snapshot.getBoolean(FIELD_DEVELOPER_MODE)
                val remoteBankSync = snapshot.getBoolean(FIELD_BANK_SYNC_ENABLED)

                commitPref(touchTimestamp = false) {
                    if (remoteOnboarded) {
                        putBoolean("${KEY_ONBOARDING_COMPLETED}_$userId", true)
                        putBoolean(KEY_ONBOARDING_COMPLETED, true)
                    }
                    remoteLanguage?.let { putString(KEY_LANGUAGE, it) }
                    remoteCurrency?.let { putString(KEY_CURRENCY, it) }
                    remoteTheme?.let {
                        putString(KEY_THEME_MODE, AppThemeMode.fromStorageKey(it).storageKey)
                    }
                    remoteAccent?.let { putString(KEY_ACCENT_COLOR, it) }
                    remoteNotifs?.let { putBoolean(KEY_NOTIFICATIONS, it) }
                    if (!remoteWidgets.isNullOrEmpty()) {
                        putString(KEY_WIDGET_ORDER, remoteWidgets.joinToString(","))
                    }
                    remoteOllama?.takeIf { it.isNotBlank() }?.let {
                        putString(KEY_OLLAMA_BASE_URL, normalizeOllamaUrl(it))
                    }
                    remoteDevMode?.let { putBoolean(KEY_DEVELOPER_MODE, it) }
                    remoteBankSync?.let { putBoolean(KEY_BANK_SYNC_ENABLED, it) }
                    if (remoteUpdatedAt > 0L) {
                        putLong(KEY_SETTINGS_UPDATED_AT, remoteUpdatedAt)
                    }
                }

                remoteLanguage?.let { _currentLanguage.value = it }
                remoteCurrency?.let { _selectedCurrency.value = it }
                remoteTheme?.let { _themeMode.value = AppThemeMode.fromStorageKey(it) }
                remoteAccent?.let { _accentColorHex.value = it }
                remoteNotifs?.let { _isNotificationsEnabled.value = it }
                if (!remoteWidgets.isNullOrEmpty()) {
                    _dashboardWidgetsOrder.value = remoteWidgets
                }
                remoteOllama?.takeIf { it.isNotBlank() }?.let {
                    _ollamaBaseUrl.value = normalizeOllamaUrl(it)
                }
                remoteDevMode?.let { _isDeveloperModeEnabled.value = it }
                remoteBankSync?.let { _isBankNotificationSyncEnabled.value = it }
            } else if (localUpdatedAt > remoteUpdatedAt) {
                pushSettingsToRemote(userId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep local SharedPreferences intact when offline or Firestore is unavailable.
        }
    }

    private fun scheduleRemotePush() {
        val uid = currentUserId() ?: return
        syncScope.launch {
            pushSettingsToRemote(uid)
        }
    }

    private suspend fun pushSettingsToRemote(userId: String) {
        val db = firestore ?: return
        try {
            val payload = hashMapOf<String, Any>(
                "userId" to userId,
                FIELD_ONBOARDING_COMPLETED to _hasCompletedOnboarding.value,
                FIELD_LANGUAGE to _currentLanguage.value,
                FIELD_CURRENCY to _selectedCurrency.value,
                FIELD_THEME_MODE to _themeMode.value.storageKey,
                FIELD_ACCENT_COLOR to _accentColorHex.value,
                FIELD_NOTIFICATIONS_ENABLED to _isNotificationsEnabled.value,
                FIELD_WIDGET_ORDER to _dashboardWidgetsOrder.value,
                FIELD_OLLAMA_BASE_URL to _ollamaBaseUrl.value,
                FIELD_DEVELOPER_MODE to _isDeveloperModeEnabled.value,
                FIELD_BANK_SYNC_ENABLED to _isBankNotificationSyncEnabled.value,
                FIELD_SETTINGS_UPDATED_AT to prefs.getLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            )
            withTimeoutOrNull(5_000L) {
                withContext(ioDispatcher) {
                    db.collection(COLLECTION_USERS)
                        .document(userId)
                        .set(payload, SetOptions.merge())
                        .await()
                }
            }
        } catch (_: Exception) {
            // Best-effort remote sync; local preferences are already committed.
        }
    }

    private val _selectedCurrency =
        MutableStateFlow(prefs.getString(KEY_CURRENCY, "VND") ?: "VND")
    override val selectedCurrency: StateFlow<String> = _selectedCurrency.asStateFlow()

    override fun setCurrency(currencyCode: String) {
        commitPref { putString(KEY_CURRENCY, currencyCode) }
        _selectedCurrency.value = currencyCode
        scheduleRemotePush()
    }

    // ─── Bank Notification Sync & Developer Mode ──────────────────────────────
    private val _isDeveloperModeEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_DEVELOPER_MODE, false))
    override val isDeveloperModeEnabled: StateFlow<Boolean> = _isDeveloperModeEnabled.asStateFlow()

    override fun setDeveloperModeEnabled(enabled: Boolean) {
        commitPref { putBoolean(KEY_DEVELOPER_MODE, enabled) }
        _isDeveloperModeEnabled.value = enabled
        scheduleRemotePush()
    }

    private val _isBankNotificationSyncEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_BANK_SYNC_ENABLED, true))
    override val isBankNotificationSyncEnabled: StateFlow<Boolean> =
        _isBankNotificationSyncEnabled.asStateFlow()

    override fun setBankNotificationSyncEnabled(enabled: Boolean) {
        commitPref { putBoolean(KEY_BANK_SYNC_ENABLED, enabled) }
        _isBankNotificationSyncEnabled.value = enabled
        scheduleRemotePush()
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
        commitPref(touchTimestamp = false) {
            putStringSet(KEY_MONITORED_BANK_PACKAGES, updated)
        }
        _monitoredBankPackages.value = updated
    }

    private val _allowShellTestNotifications =
        MutableStateFlow(prefs.getBoolean(KEY_ALLOW_SHELL_TEST_NOTIFS, false))
    override val allowShellTestNotifications: StateFlow<Boolean> =
        _allowShellTestNotifications.asStateFlow()

    override fun setAllowShellTestNotifications(enabled: Boolean) {
        commitPref(touchTimestamp = false) {
            putBoolean(KEY_ALLOW_SHELL_TEST_NOTIFS, enabled)
        }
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

    private val _ollamaBaseUrl = MutableStateFlow(
        normalizeOllamaUrl(prefs.getString(KEY_OLLAMA_BASE_URL, null))
    )
    override val ollamaBaseUrl: StateFlow<String> = _ollamaBaseUrl.asStateFlow()

    override fun setOllamaBaseUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            commitPref { remove(KEY_OLLAMA_BASE_URL) }
            _ollamaBaseUrl.value = normalizeOllamaUrl(null)
            scheduleRemotePush()
            return
        }
        val normalized = normalizeOllamaUrl(trimmed)
        commitPref { putString(KEY_OLLAMA_BASE_URL, normalized) }
        _ollamaBaseUrl.value = normalized
        scheduleRemotePush()
    }

    private val _themeMode = MutableStateFlow(
        AppThemeMode.fromStorageKey(prefs.getString(KEY_THEME_MODE, null))
    )
    override val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    override fun setThemeMode(mode: AppThemeMode) {
        commitPref { putString(KEY_THEME_MODE, mode.storageKey) }
        _themeMode.value = mode
        scheduleRemotePush()
    }

    companion object {
        internal fun createForTest(
            context: Context,
            auth: FirebaseAuth? = null,
            firestore: FirebaseFirestore? = null,
            ioDispatcher: CoroutineDispatcher = Dispatchers.Unconfined
        ): SettingsRepositoryImpl = SettingsRepositoryImpl(context, auth, firestore, ioDispatcher)

        private const val COLLECTION_USERS = "users"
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
        private const val KEY_OLLAMA_BASE_URL = "ollama_base_url"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_SETTINGS_UPDATED_AT = "settings_updated_at"

        private const val FIELD_ONBOARDING_COMPLETED = "onboardingCompleted"
        private const val FIELD_LANGUAGE = "language"
        private const val FIELD_CURRENCY = "currency"
        private const val FIELD_THEME_MODE = "themeMode"
        private const val FIELD_ACCENT_COLOR = "accentColorHex"
        private const val FIELD_NOTIFICATIONS_ENABLED = "notificationsEnabled"
        private const val FIELD_WIDGET_ORDER = "dashboardWidgetsOrder"
        private const val FIELD_OLLAMA_BASE_URL = "ollamaBaseUrl"
        private const val FIELD_DEVELOPER_MODE = "developerModeEnabled"
        private const val FIELD_BANK_SYNC_ENABLED = "bankNotificationSyncEnabled"
        private const val FIELD_SETTINGS_UPDATED_AT = "settingsUpdatedAt"

        fun normalizeOllamaUrl(raw: String?, fallback: String = BuildConfig.OLLAMA_BASE_URL): String {
            val value = raw?.trim().orEmpty().ifBlank { fallback.trim() }
            if (value.isBlank()) return "http://10.0.2.2:11434/"
            val withScheme = if (value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true)
            ) {
                value
            } else {
                "https://$value"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}
