package com.example.moneymanager.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.R
import com.example.moneymanager.data.sandbox.BankSmsTemplates
import com.example.moneymanager.data.sandbox.SandboxBankSimulator
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.CapturedBankNotification
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.ParsedBankAlert
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.parser.AccountNumberMasker
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.AuthRepository
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.repository.CategoryRepository
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.usecase.bank.CreateTransactionFromBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.DeleteBankAccountUseCase
import com.example.moneymanager.domain.usecase.bank.IgnoreBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.ObserveBalanceChangesUseCase
import com.example.moneymanager.domain.usecase.bank.ObserveBankAccountsUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceResult
import com.example.moneymanager.domain.usecase.bank.SaveBankAccountInput
import com.example.moneymanager.domain.usecase.bank.SaveBankAccountUseCase
import com.example.moneymanager.domain.usecase.bank.SimulateBankAlertUseCase
import com.example.moneymanager.domain.usecase.bank.SuggestCategoryForBankAlertUseCase
import com.example.moneymanager.domain.usecase.bank.UpdateBankAccountModeUseCase
import com.example.moneymanager.util.NotificationHelper
import com.example.moneymanager.util.toCurrencyString
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BankUiState {
    data object Loading : BankUiState
    data class Success(
        val accounts: List<BankAccount>,
        val recentChanges: List<BalanceChange>,
        val pendingReviewCount: Int,
        val totalBalance: Double,
        val currencyCode: String
    ) : BankUiState

    data class Error(val message: String) : BankUiState
}

data class BankAccountFormState(
    val editingAccountId: String? = null,
    val bankCode: String = "VCB",
    val bankName: String = "Vietcombank",
    val isCustomBank: Boolean = false,
    val nickname: String = "",
    val accountType: BankAccountType = BankAccountType.CHECKING,
    val rawAccountNumber: String = "",
    val accountHolder: String = "",
    val branchName: String = "",
    val balanceInput: String = "",
    val originalBalance: Double = 0.0,
    val recordBalanceDiffAsChange: Boolean = false,
    val currency: String = "VND",
    val accentColorHex: String = "#006A4E",
    val recordingMode: RecordingMode = RecordingMode.AUTO_RECORD,
    val isActive: Boolean = true,
    val seedDemoHistory: Boolean = false,
    val bankNameError: String? = null,
    val accountNumberError: String? = null,
    val accountHolderError: String? = null,
    val balanceError: String? = null
)

data class SandboxLogEntry(
    val id: String,
    val timestamp: Long,
    val message: String,
    val isSuccess: Boolean
)

sealed interface BankOneShotEvent {
    data class ShowMessage(val message: String) : BankOneShotEvent
    data object AccountSaved : BankOneShotEvent
    data object AccountDeleted : BankOneShotEvent
}

@HiltViewModel
class BankAccountViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    observeBankAccountsUseCase: ObserveBankAccountsUseCase,
    private val observeBalanceChangesUseCase: ObserveBalanceChangesUseCase,
    private val saveBankAccountUseCase: SaveBankAccountUseCase,
    private val updateBankAccountModeUseCase: UpdateBankAccountModeUseCase,
    private val deleteBankAccountUseCase: DeleteBankAccountUseCase,
    private val recordBalanceChangeUseCase: RecordBalanceChangeUseCase,
    private val createTransactionUseCase: CreateTransactionFromBalanceChangeUseCase,
    private val ignoreBalanceChangeUseCase: IgnoreBalanceChangeUseCase,
    private val simulateBankAlertUseCase: SimulateBankAlertUseCase,
    private val suggestCategoryUseCase: SuggestCategoryForBankAlertUseCase,
    private val balanceChangeRepository: BalanceChangeRepository,
    private val sandboxBankSimulator: SandboxBankSimulator,
    private val bankAlertParser: BankAlertParser,
    private val categoryRepository: CategoryRepository,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val _selectedAccountId = MutableStateFlow<String?>(null)
    val selectedAccountId: StateFlow<String?> = _selectedAccountId.asStateFlow()

    private val _formState = MutableStateFlow(BankAccountFormState())
    val formState: StateFlow<BankAccountFormState> = _formState.asStateFlow()

    private val _sandboxLogs = MutableStateFlow<List<SandboxLogEntry>>(emptyList())
    val sandboxLogs: StateFlow<List<SandboxLogEntry>> = _sandboxLogs.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = Channel<BankOneShotEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val currentLanguage: StateFlow<String> = settingsRepository.currentLanguage
    val selectedCurrency: StateFlow<String> = settingsRepository.selectedCurrency
    val isDeveloperModeEnabled: StateFlow<Boolean> = settingsRepository.isDeveloperModeEnabled
    val isBankNotificationSyncEnabled: StateFlow<Boolean> = settingsRepository.isBankNotificationSyncEnabled
    val monitoredBankPackages: StateFlow<Set<String>> = settingsRepository.monitoredBankPackages
    val allowShellTestNotifications: StateFlow<Boolean> = settingsRepository.allowShellTestNotifications
    val recentCapturedNotifications: StateFlow<List<CapturedBankNotification>> =
        settingsRepository.recentCapturedNotifications

    fun setBankNotificationSyncEnabled(enabled: Boolean) =
        settingsRepository.setBankNotificationSyncEnabled(enabled)

    fun toggleMonitoredBankPackage(packageName: String, enabled: Boolean) =
        settingsRepository.toggleMonitoredBankPackage(packageName, enabled)

    fun setAllowShellTestNotifications(enabled: Boolean) =
        settingsRepository.setAllowShellTestNotifications(enabled)

    fun setDeveloperModeEnabled(enabled: Boolean) =
        settingsRepository.setDeveloperModeEnabled(enabled)

    private val currentUser = authRepository.currentUser
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val uiState: StateFlow<BankUiState> = combine(
        observeBankAccountsUseCase(),
        observeBalanceChangesUseCase.recent(40),
        observeBalanceChangesUseCase.pendingReviewCount(),
        settingsRepository.selectedCurrency
    ) { accounts, recent, pendingCount, currency ->
        BankUiState.Success(
            accounts = accounts,
            recentChanges = recent,
            pendingReviewCount = pendingCount,
            totalBalance = accounts.filter { it.isActive }.sumOf { it.currentBalance },
            currencyCode = currency
        ) as BankUiState
    }
        .catch { e -> emit(BankUiState.Error(e.message ?: "Failed to load bank accounts")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BankUiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedAccountChanges: StateFlow<List<BalanceChange>> = _selectedAccountId
        .flatMapLatest { accountId ->
            if (accountId.isNullOrBlank()) flowOf(emptyList())
            else observeBalanceChangesUseCase.byAccount(accountId)
        }
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val categories: StateFlow<List<Category>> = categoryRepository.getAllCategories()
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun selectAccount(accountId: String) {
        _selectedAccountId.value = accountId
    }

    fun prepareNewAccountForm() {
        val defaultHolder = currentUser.value?.displayName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: ""
        val defaultPreset = BankSmsTemplates.presets.first()
        _formState.value = BankAccountFormState(
            bankCode = defaultPreset.code,
            bankName = defaultPreset.name,
            accentColorHex = defaultPreset.accentColorHex,
            accountHolder = defaultHolder,
            currency = settingsRepository.selectedCurrency.value
        )
    }

    fun prepareEditAccountForm(account: BankAccount) {
        val isPreset = BankSmsTemplates.findPreset(account.bankCode) != null
        val balanceText = if (account.currentBalance % 1.0 == 0.0) {
            account.currentBalance.toLong().toString()
        } else {
            account.currentBalance.toString()
        }
        _formState.value = BankAccountFormState(
            editingAccountId = account.id,
            bankCode = account.bankCode,
            bankName = account.bankName,
            isCustomBank = !isPreset,
            nickname = account.nickname,
            accountType = account.accountType,
            rawAccountNumber = account.accountNumberMasked,
            accountHolder = account.accountHolder,
            branchName = account.branchName,
            balanceInput = balanceText,
            originalBalance = account.currentBalance,
            recordBalanceDiffAsChange = false,
            currency = account.currency,
            accentColorHex = account.accentColorHex,
            recordingMode = account.recordingMode,
            isActive = account.isActive,
            seedDemoHistory = false
        )
    }

    fun updateForm(transform: (BankAccountFormState) -> BankAccountFormState) {
        _formState.value = transform(_formState.value)
    }

    fun selectBankPreset(code: String) {
        val preset = BankSmsTemplates.findPreset(code)
        if (preset != null) {
            _formState.value = _formState.value.copy(
                bankCode = preset.code,
                bankName = preset.name,
                accentColorHex = preset.accentColorHex,
                isCustomBank = false,
                bankNameError = null
            )
        } else {
            _formState.value = _formState.value.copy(
                bankCode = "CUSTOM",
                bankName = "",
                isCustomBank = true,
                bankNameError = null
            )
        }
    }

    fun saveAccountForm() {
        val form = _formState.value
        val bankName = form.bankName.trim()
        val bankNameError = if (bankName.isBlank()) appContext.getString(R.string.bank_error_empty_bank) else null
        val masked = AccountNumberMasker.normalizeAndMask(form.rawAccountNumber)
        val accountNumberError = if (masked == null) appContext.getString(R.string.bank_error_account_number) else null
        val holderError = if (form.accountHolder.isBlank()) appContext.getString(R.string.bank_error_holder) else null
        val parsedBalance = form.balanceInput.replace(",", "").replace(" ", "").toDoubleOrNull()
        val balanceError = if (parsedBalance == null || parsedBalance < 0.0) {
            appContext.getString(R.string.bank_error_balance)
        } else null

        if (bankNameError != null || accountNumberError != null || holderError != null || balanceError != null) {
            _formState.value = form.copy(
                bankNameError = bankNameError,
                accountNumberError = accountNumberError,
                accountHolderError = holderError,
                balanceError = balanceError
            )
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val isEditing = !form.editingAccountId.isNullOrBlank()
            val targetSaveBalance = if (isEditing && form.recordBalanceDiffAsChange) {
                form.originalBalance
            } else {
                parsedBalance!!
            }

            val result = saveBankAccountUseCase(
                SaveBankAccountInput(
                    existingId = form.editingAccountId,
                    bankCode = form.bankCode,
                    bankName = bankName,
                    nickname = form.nickname,
                    accountType = form.accountType,
                    rawAccountNumber = form.rawAccountNumber,
                    accountHolder = form.accountHolder,
                    branchName = form.branchName,
                    balance = targetSaveBalance,
                    currency = form.currency,
                    accentColorHex = form.accentColorHex,
                    recordingMode = form.recordingMode,
                    isActive = form.isActive
                )
            )

            result.fold(
                onSuccess = { saved ->
                    if (!isEditing && form.seedDemoHistory) {
                        val timeline = sandboxBankSimulator.generateHistoricalTimeline(saved)
                        balanceChangeRepository.recordHistoricalChangesWithoutChangingBalance(timeline)
                    } else if (isEditing && form.recordBalanceDiffAsChange && parsedBalance != null) {
                        val diffResult = recordBalanceChangeUseCase.recordFromNewBalance(
                            bankAccountId = saved.id,
                            newBalance = parsedBalance,
                            source = BalanceChangeSource.MANUAL_BALANCE,
                            useAiPrediction = false
                        )
                        val recorded = diffResult.getOrNull() as? RecordBalanceResult.Recorded
                        if (recorded != null && settingsRepository.isNotificationsEnabled.value) {
                            notificationHelper.showBankBalanceAlert(
                                bankAccountId = saved.id,
                                bankLabel = saved.bankCode,
                                accountMasked = saved.accountNumberMasked,
                                amountFormatted = recorded.change.changeAmount.toCurrencyString(saved.currency),
                                isCredit = recorded.change.changeType == BalanceChangeType.CREDIT,
                                autoRecorded = recorded.autoCreatedTransaction != null,
                                categoryName = recorded.autoCreatedTransaction?.category
                                    ?: recorded.change.suggestedCategory,
                                description = recorded.change.parsedDescription,
                                languageCode = settingsRepository.currentLanguage.value,
                                changeId = recorded.change.id,
                                transactionId = recorded.autoCreatedTransaction?.id
                            )
                        }
                    }
                    _events.send(BankOneShotEvent.AccountSaved)
                },
                onFailure = { e ->
                    _events.send(BankOneShotEvent.ShowMessage(e.message ?: "Failed to save account"))
                }
            )
            _isBusy.value = false
        }
    }

    fun toggleRecordingMode(account: BankAccount) {
        val next = if (account.recordingMode == RecordingMode.AUTO_RECORD) {
            RecordingMode.REVIEW_BEFORE_SAVE
        } else {
            RecordingMode.AUTO_RECORD
        }
        viewModelScope.launch {
            updateBankAccountModeUseCase.setRecordingMode(account.id, next)
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            deleteBankAccountUseCase(accountId).fold(
                onSuccess = { _events.send(BankOneShotEvent.AccountDeleted) },
                onFailure = { _events.send(BankOneShotEvent.ShowMessage(it.message ?: "Delete failed")) }
            )
        }
    }

    fun createTransactionFromChange(changeId: String, category: String, description: String) {
        viewModelScope.launch {
            createTransactionUseCase(
                changeId = changeId,
                overrideCategory = category,
                overrideDescription = description
            ).fold(
                onSuccess = {
                    _events.send(BankOneShotEvent.ShowMessage(appContext.getString(R.string.bank_tx_created_toast)))
                },
                onFailure = {
                    _events.send(BankOneShotEvent.ShowMessage(it.message ?: "Failed to create transaction"))
                }
            )
        }
    }

    fun ignoreChange(changeId: String) {
        viewModelScope.launch {
            ignoreBalanceChangeUseCase(changeId).fold(
                onSuccess = {
                    _events.send(BankOneShotEvent.ShowMessage(appContext.getString(R.string.bank_change_ignored_toast)))
                },
                onFailure = {
                    _events.send(BankOneShotEvent.ShowMessage(it.message ?: "Action failed"))
                }
            )
        }
    }

    // ─── Sandbox Actions ────────────────────────────────────────────────────────

    fun previewSmsParse(rawSms: String, senderHint: String = ""): ParsedBankAlert? =
        simulateBankAlertUseCase.previewParse(rawSms, senderHint)

    fun buildFormattedSms(
        account: BankAccount,
        amount: Double,
        isCredit: Boolean,
        description: String
    ): String = sandboxBankSimulator.generateFormattedSms(
        account = account,
        amount = amount,
        isCredit = isCredit,
        description = description
    ).body

    suspend fun previewSuggestedCategory(alert: ParsedBankAlert): String =
        suggestCategoryUseCase(
            description = alert.description,
            amount = alert.amount,
            changeType = alert.changeType,
            useAiPrediction = false
        )

    fun triggerRawSmsSimulation(
        account: BankAccount,
        rawSms: String,
        fireNotification: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = simulateBankAlertUseCase.processRawAlert(
                rawMessage = rawSms,
                senderHint = account.bankName,
                explicitAccountId = account.id,
                source = BalanceChangeSource.SANDBOX_SMS,
                useAiPrediction = true
            )
            handleSandboxResult(account, result, fireNotification)
            _isBusy.value = false
        }
    }

    fun triggerRandomRealisticAlert(account: BankAccount, fireNotification: Boolean) {
        val scenario = sandboxBankSimulator.generateRealisticScenario()
        val sms = sandboxBankSimulator.generateFormattedSms(
            account = account,
            amount = scenario.amount,
            isCredit = scenario.isCredit,
            description = scenario.description
        )
        triggerRawSmsSimulation(account, sms.body, fireNotification)
    }

    fun applyDirectNewBalance(
        account: BankAccount,
        newBalance: Double,
        description: String,
        fireNotification: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = recordBalanceChangeUseCase.recordFromNewBalance(
                bankAccountId = account.id,
                newBalance = newBalance,
                description = description,
                source = BalanceChangeSource.MANUAL_BALANCE,
                useAiPrediction = true
            )
            handleSandboxResult(account, result, fireNotification)
            _isBusy.value = false
        }
    }

    fun seedDemoWeekForAccount(account: BankAccount) {
        viewModelScope.launch {
            _isBusy.value = true
            val events = sandboxBankSimulator.generateHistoricalTimeline(account, count = 6)
            balanceChangeRepository.recordHistoricalChangesWithoutChangingBalance(events).fold(
                onSuccess = {
                    val msg = "Seeded ${events.size} historical sandbox alerts for ${account.displayTitle}"
                    appendLog(msg, isSuccess = true)
                    _events.send(BankOneShotEvent.ShowMessage(msg))
                },
                onFailure = { e ->
                    val msg = e.message ?: "Failed to seed demo data"
                    appendLog(msg, isSuccess = false)
                    _events.send(BankOneShotEvent.ShowMessage(msg))
                }
            )
            _isBusy.value = false
        }
    }

    private suspend fun handleSandboxResult(
        account: BankAccount,
        result: Result<RecordBalanceResult>,
        fireNotification: Boolean
    ) {
        result.fold(
            onSuccess = { outcome ->
                val msg = when (outcome) {
                    is RecordBalanceResult.Recorded -> {
                        val amtText = outcome.change.changeAmount.toCurrencyString(account.currency)
                        if (fireNotification && settingsRepository.isNotificationsEnabled.value) {
                            notificationHelper.showBankBalanceAlert(
                                bankAccountId = account.id,
                                bankLabel = account.bankCode,
                                accountMasked = account.accountNumberMasked,
                                amountFormatted = amtText,
                                isCredit = outcome.change.changeType == BalanceChangeType.CREDIT,
                                autoRecorded = outcome.autoCreatedTransaction != null,
                                categoryName = outcome.autoCreatedTransaction?.category ?: outcome.change.suggestedCategory,
                                description = outcome.change.parsedDescription,
                                languageCode = settingsRepository.currentLanguage.value,
                                changeId = outcome.change.id,
                                transactionId = outcome.autoCreatedTransaction?.id
                            )
                        }
                        if (outcome.autoCreatedTransaction != null) {
                            appContext.getString(
                                R.string.sandbox_result_auto_recorded,
                                amtText,
                                outcome.autoCreatedTransaction.category
                            )
                        } else {
                            appContext.getString(R.string.sandbox_result_pending, amtText)
                        }
                    }
                    RecordBalanceResult.DuplicateSkipped ->
                        appContext.getString(R.string.sandbox_result_duplicate)
                    RecordBalanceResult.NoBalanceChange ->
                        appContext.getString(R.string.sandbox_result_no_change)
                    is RecordBalanceResult.AccountInactive ->
                        appContext.getString(R.string.sandbox_result_inactive)
                }
                appendLog(msg, isSuccess = outcome is RecordBalanceResult.Recorded)
                _events.send(BankOneShotEvent.ShowMessage(msg))
            },
            onFailure = { e ->
                val msg = e.message ?: "Simulation failed"
                appendLog(msg, isSuccess = false)
                _events.send(BankOneShotEvent.ShowMessage(msg))
            }
        )
    }

    private fun appendLog(message: String, isSuccess: Boolean) {
        val entry = SandboxLogEntry(
            id = "${System.currentTimeMillis()}-${_sandboxLogs.value.size}",
            timestamp = System.currentTimeMillis(),
            message = message,
            isSuccess = isSuccess
        )
        _sandboxLogs.value = (listOf(entry) + _sandboxLogs.value).take(20)
    }
}
