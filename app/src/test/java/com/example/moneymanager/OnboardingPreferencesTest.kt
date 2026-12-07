package com.example.moneymanager

import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.domain.model.BankAppRegistry
import com.example.moneymanager.domain.model.CapturedBankNotification
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.ui.navigation.Screen
import com.example.moneymanager.ui.viewmodel.OnboardingViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Fake implementation of [SettingsRepository] for unit testing onboarding logic.
 */
class FakeSettingsRepository : SettingsRepository {
    private val _isNotificationsEnabled = MutableStateFlow(true)
    override val isNotificationsEnabled: StateFlow<Boolean> = _isNotificationsEnabled.asStateFlow()
    override fun setNotificationsEnabled(enabled: Boolean) { _isNotificationsEnabled.value = enabled }

    private val alerted = mutableSetOf<String>()
    override fun hasAlerted(budgetId: String): Boolean = alerted.contains(budgetId)
    override fun setAlerted(budgetId: String) { alerted.add(budgetId) }

    private val _currentLanguage = MutableStateFlow("vi")
    override val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()
    override fun setLanguage(languageCode: String) { _currentLanguage.value = languageCode }

    private val _accentColorHex = MutableStateFlow("")
    override val accentColorHex: StateFlow<String> = _accentColorHex.asStateFlow()
    override fun setAccentColorHex(hexCode: String) { _accentColorHex.value = hexCode }

    private val _dashboardWidgetsOrder = MutableStateFlow(listOf("AiInsight", "Overview"))
    override val dashboardWidgetsOrder: StateFlow<List<String>> = _dashboardWidgetsOrder.asStateFlow()
    override fun setDashboardWidgetsOrder(order: List<String>) { _dashboardWidgetsOrder.value = order }

    private val _hasCompletedOnboarding = MutableStateFlow(false)
    override val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()
    override fun setOnboardingCompleted(completed: Boolean) { _hasCompletedOnboarding.value = completed }

    private val userOnboardedMap = mutableMapOf<String, Boolean>()
    override fun checkUserOnboarding(userId: String) {
        if (userId.isBlank()) {
            _hasCompletedOnboarding.value = false
            return
        }
        _hasCompletedOnboarding.value = userOnboardedMap[userId] ?: false
    }

    override suspend fun syncFromRemote(userId: String) {
        // No-op in lightweight unit test fake
    }

    private val _selectedCurrency = MutableStateFlow("VND")
    override val selectedCurrency: StateFlow<String> = _selectedCurrency.asStateFlow()
    override fun setCurrency(currencyCode: String) { _selectedCurrency.value = currencyCode }

    private val _isDeveloperModeEnabled = MutableStateFlow(false)
    override val isDeveloperModeEnabled: StateFlow<Boolean> = _isDeveloperModeEnabled.asStateFlow()
    override fun setDeveloperModeEnabled(enabled: Boolean) { _isDeveloperModeEnabled.value = enabled }

    private val _isBankNotificationSyncEnabled = MutableStateFlow(true)
    override val isBankNotificationSyncEnabled: StateFlow<Boolean> = _isBankNotificationSyncEnabled.asStateFlow()
    override fun setBankNotificationSyncEnabled(enabled: Boolean) { _isBankNotificationSyncEnabled.value = enabled }

    private val _monitoredBankPackages = MutableStateFlow(BankAppRegistry.defaultMonitoredPackages)
    override val monitoredBankPackages: StateFlow<Set<String>> = _monitoredBankPackages.asStateFlow()
    override fun toggleMonitoredBankPackage(packageName: String, enabled: Boolean) {
        _monitoredBankPackages.value = if (enabled) _monitoredBankPackages.value + packageName else _monitoredBankPackages.value - packageName
    }

    private val _allowShellTestNotifications = MutableStateFlow(false)
    override val allowShellTestNotifications: StateFlow<Boolean> = _allowShellTestNotifications.asStateFlow()
    override fun setAllowShellTestNotifications(enabled: Boolean) { _allowShellTestNotifications.value = enabled }

    private val _recentCapturedNotifications = MutableStateFlow<List<CapturedBankNotification>>(emptyList())
    override val recentCapturedNotifications: StateFlow<List<CapturedBankNotification>> = _recentCapturedNotifications.asStateFlow()
    override fun recordCapturedNotification(entry: CapturedBankNotification) {
        _recentCapturedNotifications.value = (listOf(entry) + _recentCapturedNotifications.value).take(15)
    }

    private val _ollamaBaseUrl = MutableStateFlow("http://10.0.2.2:11434/")
    override val ollamaBaseUrl: StateFlow<String> = _ollamaBaseUrl.asStateFlow()
    override fun setOllamaBaseUrl(url: String) {
        _ollamaBaseUrl.value = url.ifBlank { "http://10.0.2.2:11434/" }
    }

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    override val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()
    override fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
    }
}

class OnboardingPreferencesTest {

    private lateinit var fakeRepository: FakeSettingsRepository
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setup() {
        fakeRepository = FakeSettingsRepository()
        viewModel = OnboardingViewModel(fakeRepository)
    }

    @Test
    fun testScreenOnboardingRoute() {
        assertEquals("onboarding_screen", Screen.Onboarding.route)
    }

    @Test
    fun testOnboardingDefaultStateIsNotCompleted() {
        assertFalse(fakeRepository.hasCompletedOnboarding.value)
    }

    @Test
    fun testDefaultCurrencyIsVND() {
        assertEquals("VND", viewModel.selectedCurrency.value)
    }

    @Test
    fun testSetCurrencyPersists() {
        viewModel.setCurrency("USD")
        assertEquals("USD", viewModel.selectedCurrency.value)
        assertEquals("USD", fakeRepository.selectedCurrency.value)

        viewModel.setCurrency("EUR")
        assertEquals("EUR", viewModel.selectedCurrency.value)
    }

    @Test
    fun testSetLanguagePersists() {
        assertEquals("vi", viewModel.currentLanguage.value)
        viewModel.setLanguage("en")
        assertEquals("en", viewModel.currentLanguage.value)
        assertEquals("en", fakeRepository.currentLanguage.value)
    }

    @Test
    fun testCompleteOnboardingUpdatesFlag() {
        assertFalse(fakeRepository.hasCompletedOnboarding.value)
        viewModel.completeOnboarding()
        assertTrue(fakeRepository.hasCompletedOnboarding.value)
    }

    @Test
    fun testNewUserHasOnboardingNotCompleted() {
        // User A completes onboarding
        fakeRepository.setOnboardingCompleted(true)
        assertTrue(fakeRepository.hasCompletedOnboarding.value)

        // New User B signs in -> checkUserOnboarding resets flag to false
        fakeRepository.checkUserOnboarding("user_B")
        assertFalse(fakeRepository.hasCompletedOnboarding.value)
    }

    @Test
    fun testNavigationDecisionLogic() {
        // First-time authenticated user -> Onboarding
        var isAuthenticated = true
        var hasCompletedOnboarding = false

        var destination = when {
            !isAuthenticated -> Screen.Login.route
            !hasCompletedOnboarding -> Screen.Onboarding.route
            else -> Screen.Dashboard.route
        }
        assertEquals(Screen.Onboarding.route, destination)

        // After completing onboarding -> Dashboard
        hasCompletedOnboarding = true
        destination = when {
            !isAuthenticated -> Screen.Login.route
            !hasCompletedOnboarding -> Screen.Onboarding.route
            else -> Screen.Dashboard.route
        }
        assertEquals(Screen.Dashboard.route, destination)

        // Unauthenticated user -> Login
        isAuthenticated = false
        destination = when {
            !isAuthenticated -> Screen.Login.route
            !hasCompletedOnboarding -> Screen.Onboarding.route
            else -> Screen.Dashboard.route
        }
        assertEquals(Screen.Login.route, destination)
    }

    @Test
    fun `themeMode defaults to SYSTEM and updates cleanly`() {
        assertEquals(AppThemeMode.SYSTEM, fakeRepository.themeMode.value)
        fakeRepository.setThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, fakeRepository.themeMode.value)
        fakeRepository.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, fakeRepository.themeMode.value)
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStorageKey("dark"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorageKey("LIGHT"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageKey("unknown"))
    }
}
