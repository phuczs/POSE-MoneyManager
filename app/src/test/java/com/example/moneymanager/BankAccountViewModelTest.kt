package com.example.moneymanager

import android.content.Context
import androidx.paging.PagingData
import com.example.moneymanager.data.sandbox.SandboxBankSimulator
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.model.User
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.AiServiceRepository
import com.example.moneymanager.domain.repository.AuthRepository
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.repository.BankAccountRepository
import com.example.moneymanager.domain.repository.CategoryRepository
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.repository.TransactionRepository
import com.example.moneymanager.domain.usecase.ai.PredictCategoryUseCase
import com.example.moneymanager.domain.usecase.bank.CreateTransactionFromBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.DeleteBankAccountUseCase
import com.example.moneymanager.domain.usecase.bank.IgnoreBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.ObserveBalanceChangesUseCase
import com.example.moneymanager.domain.usecase.bank.ObserveBankAccountsUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.SaveBankAccountUseCase
import com.example.moneymanager.domain.usecase.bank.SimulateBankAlertUseCase
import com.example.moneymanager.domain.usecase.bank.SuggestCategoryForBankAlertUseCase
import com.example.moneymanager.domain.usecase.bank.UpdateBankAccountModeUseCase
import com.example.moneymanager.domain.usecase.transaction.AddTransactionUseCase
import com.example.moneymanager.ui.viewmodel.BankAccountViewModel
import com.example.moneymanager.ui.viewmodel.BankOneShotEvent
import com.example.moneymanager.ui.viewmodel.BankUiState
import com.example.moneymanager.util.NotificationHelper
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class BankAccountViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeBankAccountRepository : BankAccountRepository {
        val store = MutableStateFlow<List<BankAccount>>(emptyList())
        override fun observeAccounts(): Flow<List<BankAccount>> = store
        override suspend fun getAccountById(id: String): BankAccount? = store.value.firstOrNull { it.id == id }
        override suspend fun saveAccount(account: BankAccount): Result<BankAccount> {
            store.value = store.value.filterNot { it.id == account.id } + account
            return Result.success(account)
        }
        override suspend fun updateRecordingMode(accountId: String, mode: RecordingMode): Result<Unit> {
            store.value = store.value.map { if (it.id == accountId) it.copy(recordingMode = mode) else it }
            return Result.success(Unit)
        }
        override suspend fun toggleActive(accountId: String, isActive: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(accountId: String): Result<Unit> {
            store.value = store.value.filterNot { it.id == accountId }
            return Result.success(Unit)
        }
        override suspend fun clearLocalCacheForUser(userId: String) { store.value = emptyList() }
    }

    private class FakeBalanceChangeRepository(private val bankRepo: FakeBankAccountRepository) : BalanceChangeRepository {
        val store = MutableStateFlow<List<BalanceChange>>(emptyList())
        override fun observeChangesByAccount(bankAccountId: String): Flow<List<BalanceChange>> =
            store.map { list -> list.filter { it.bankAccountId == bankAccountId } }
        override fun observeRecentChanges(limit: Int): Flow<List<BalanceChange>> = store
        override fun observePendingReviewCount(): Flow<Int> =
            store.map { list -> list.count { it.status == BalanceChangeStatus.PENDING_REVIEW } }
        override suspend fun getChangeById(changeId: String): BalanceChange? =
            store.value.firstOrNull { it.id == changeId }
        override suspend fun existsByDedupKey(bankAccountId: String, dedupKey: String): Boolean =
            store.value.any { it.bankAccountId == bankAccountId && it.dedupKey == dedupKey }
        override suspend fun recordChangeAndUpdateBalance(
            change: BalanceChange,
            updatedBalance: Double,
            updatedAt: Long
        ): Result<BalanceChange> {
            store.value = store.value + change
            val acct = bankRepo.getAccountById(change.bankAccountId)!!
            bankRepo.saveAccount(acct.copy(currentBalance = updatedBalance, lastUpdatedAt = updatedAt))
            return Result.success(change)
        }
        override suspend fun recordHistoricalChangesWithoutChangingBalance(changes: List<BalanceChange>): Result<Unit> {
            store.value = store.value + changes
            return Result.success(Unit)
        }
        override suspend fun updateChangeStatus(
            changeId: String,
            status: BalanceChangeStatus,
            linkedTransactionId: String?
        ): Result<Unit> {
            store.value = store.value.map {
                if (it.id == changeId) it.copy(status = status, linkedTransactionId = linkedTransactionId) else it
            }
            return Result.success(Unit)
        }
    }

    private class FakeTxRepo : TransactionRepository {
        val txs = mutableListOf<Transaction>()
        override fun getAllTransactions(): Flow<List<Transaction>> = flowOf(txs)
        override fun getTransactionsByType(type: String): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getTransactionsByMonth(month: Int, year: Int): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> = flowOf(txs)
        override fun getTransactionsByTypeAndMonth(type: String, yearMonth: YearMonth): Flow<List<Transaction>> = flowOf(emptyList())
        override fun searchTransactions(query: String, type: String, category: String, minAmount: Double?, maxAmount: Double?, startDate: Long?, endDate: Long?): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getPagedTransactions(type: String?, month: Int?, year: Int?): Flow<PagingData<Transaction>> = flowOf(PagingData.empty())
        override suspend fun addTransaction(transaction: Transaction): Result<Transaction> {
            txs.add(transaction)
            return Result.success(transaction)
        }
        override suspend fun updateTransaction(transaction: Transaction): Result<Transaction> = Result.success(transaction)
        override suspend fun deleteTransaction(transactionId: String): Result<Unit> = Result.success(Unit)
        override suspend fun getTransactionById(transactionId: String): Result<Transaction> = Result.failure(NoSuchElementException())
        override suspend fun clearLocalCacheForUser(userId: String) {}
    }

    private lateinit var bankRepo: FakeBankAccountRepository
    private lateinit var changeRepo: FakeBalanceChangeRepository
    private lateinit var txRepo: FakeTxRepo
    private lateinit var viewModel: BankAccountViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        bankRepo = FakeBankAccountRepository()
        changeRepo = FakeBalanceChangeRepository(bankRepo)
        txRepo = FakeTxRepo()

        val mockContext = mockk<Context>(relaxed = true)
        every { mockContext.getString(any()) } returns "Error"
        every { mockContext.getString(any(), *anyVararg()) } returns "Alert message"

        val mockAuth = mockk<AuthRepository>(relaxed = true)
        every { mockAuth.currentUser } returns flowOf(User(id = "u1", displayName = "Nguyen Van A"))

        val mockSettings = mockk<SettingsRepository>(relaxed = true)
        every { mockSettings.currentLanguage } returns MutableStateFlow("vi")
        every { mockSettings.selectedCurrency } returns MutableStateFlow("VND")
        every { mockSettings.isNotificationsEnabled } returns MutableStateFlow(false)
        every { mockSettings.isDeveloperModeEnabled } returns MutableStateFlow(false)
        every { mockSettings.isBankNotificationSyncEnabled } returns MutableStateFlow(true)
        every { mockSettings.monitoredBankPackages } returns MutableStateFlow(emptySet())
        every { mockSettings.allowShellTestNotifications } returns MutableStateFlow(false)
        every { mockSettings.recentCapturedNotifications } returns MutableStateFlow(emptyList())

        val mockCategoryRepo = mockk<CategoryRepository>(relaxed = true)
        every { mockCategoryRepo.getAllCategories() } returns flowOf(
            listOf(Category(id = "c1", name = "Shopping", type = "expense"))
        )

        val parser = BankAlertParser()
        val simulator = SandboxBankSimulator(parser)
        val suggestUseCase = SuggestCategoryForBankAlertUseCase(
            predictCategoryUseCase = PredictCategoryUseCase(mockk<AiServiceRepository>(relaxed = true)),
            categoryRepository = mockCategoryRepo,
            transactionRepository = txRepo
        )
        val createTxUseCase = CreateTransactionFromBalanceChangeUseCase(AddTransactionUseCase(txRepo), changeRepo)
        val recordUseCase = RecordBalanceChangeUseCase(bankRepo, changeRepo, suggestUseCase, createTxUseCase, parser)

        viewModel = BankAccountViewModel(
            appContext = mockContext,
            observeBankAccountsUseCase = ObserveBankAccountsUseCase(bankRepo),
            observeBalanceChangesUseCase = ObserveBalanceChangesUseCase(changeRepo),
            saveBankAccountUseCase = SaveBankAccountUseCase(bankRepo),
            updateBankAccountModeUseCase = UpdateBankAccountModeUseCase(bankRepo),
            deleteBankAccountUseCase = DeleteBankAccountUseCase(bankRepo),
            recordBalanceChangeUseCase = recordUseCase,
            createTransactionUseCase = createTxUseCase,
            ignoreBalanceChangeUseCase = IgnoreBalanceChangeUseCase(changeRepo),
            simulateBankAlertUseCase = SimulateBankAlertUseCase(parser, bankRepo, recordUseCase),
            suggestCategoryUseCase = suggestUseCase,
            balanceChangeRepository = changeRepo,
            sandboxBankSimulator = simulator,
            bankAlertParser = parser,
            categoryRepository = mockCategoryRepo,
            authRepository = mockAuth,
            settingsRepository = mockSettings,
            notificationHelper = mockk<NotificationHelper>(relaxed = true)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun prepareAndSaveNewAccountForm_addsAccountWithoutCreatingTransaction() = runTest(testDispatcher) {
        val collectorJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.prepareNewAccountForm()
        assertEquals("NGUYEN VAN A", viewModel.formState.value.accountHolder)
        viewModel.updateForm {
            it.copy(
                rawAccountNumber = "102944551234",
                balanceInput = "12000000",
                accountType = BankAccountType.CHECKING
            )
        }
        viewModel.saveAccountForm()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is BankUiState.Success)
        val success = state as BankUiState.Success
        assertEquals(1, success.accounts.size)
        assertEquals("****1234", success.accounts.first().accountNumberMasked)
        assertEquals(12_000_000.0, success.totalBalance, 0.01)
        assertEquals(0, txRepo.txs.size)

        val event = viewModel.events.first()
        assertEquals(BankOneShotEvent.AccountSaved, event)
        collectorJob.cancel()
    }

    @Test
    fun saveInvalidForm_setsValidationErrorsWithoutSaving() = runTest(testDispatcher) {
        viewModel.prepareNewAccountForm()
        viewModel.updateForm {
            it.copy(rawAccountNumber = "12", balanceInput = "-10", accountHolder = "")
        }
        viewModel.saveAccountForm()
        advanceUntilIdle()

        val form = viewModel.formState.value
        assertNotNull(form.accountNumberError)
        assertNotNull(form.balanceError)
        assertNotNull(form.accountHolderError)
        assertTrue(bankRepo.store.value.isEmpty())
    }

    @Test
    fun triggerRawSmsSimulation_autoRecordsTransactionAndUpdatesAccountBalance() = runTest(testDispatcher) {
        val collectorJob = launch { viewModel.uiState.collect {} }
        val account = BankAccount(
            id = "vcb-1",
            userId = "u1",
            bankCode = "VCB",
            bankName = "Vietcombank",
            accountNumberMasked = "****1234",
            last4Digits = "1234",
            accountHolder = "NGUYEN VAN A",
            currentBalance = 5_000_000.0,
            recordingMode = RecordingMode.AUTO_RECORD
        )
        bankRepo.saveAccount(account)

        val sms = viewModel.buildFormattedSms(account, 250_000.0, isCredit = false, description = "Shopee order")
        viewModel.triggerRawSmsSimulation(account, sms, fireNotification = false)
        advanceUntilIdle()

        assertEquals(1, txRepo.txs.size)
        assertEquals(250_000.0, txRepo.txs.first().amount, 0.01)
        assertEquals("expense", txRepo.txs.first().type)
        assertEquals(4_750_000.0, bankRepo.getAccountById("vcb-1")!!.currentBalance, 0.01)
        assertTrue(viewModel.sandboxLogs.value.isNotEmpty())

        collectorJob.cancel()
    }
}
