package com.example.moneymanager

import androidx.paging.PagingData
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAppRegistry
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.AiServiceRepository
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.repository.BankAccountRepository
import com.example.moneymanager.domain.repository.CategoryRepository
import com.example.moneymanager.domain.repository.TransactionRepository
import com.example.moneymanager.domain.usecase.ai.PredictCategoryUseCase
import com.example.moneymanager.domain.usecase.bank.CreateTransactionFromBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.NotificationProcessOutcome
import com.example.moneymanager.domain.usecase.bank.ProcessIncomingBankNotificationUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceResult
import com.example.moneymanager.domain.usecase.bank.SuggestCategoryForBankAlertUseCase
import com.example.moneymanager.domain.usecase.transaction.AddTransactionUseCase
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

class ProcessIncomingBankNotificationUseCaseTest {

    private class FakeBankAccountRepo(initial: List<BankAccount>) : BankAccountRepository {
        val accounts = MutableStateFlow(initial)
        override fun observeAccounts(): Flow<List<BankAccount>> = accounts
        override suspend fun getAccountById(id: String): BankAccount? = accounts.value.firstOrNull { it.id == id }
        override suspend fun saveAccount(account: BankAccount): Result<BankAccount> {
            accounts.value = accounts.value.filterNot { it.id == account.id } + account
            return Result.success(account)
        }
        override suspend fun updateRecordingMode(accountId: String, mode: RecordingMode): Result<Unit> = Result.success(Unit)
        override suspend fun toggleActive(accountId: String, isActive: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(accountId: String): Result<Unit> = Result.success(Unit)
        override suspend fun clearLocalCacheForUser(userId: String) { accounts.value = emptyList() }
    }

    private class FakeBalanceChangeRepo(private val bankRepo: FakeBankAccountRepo) : BalanceChangeRepository {
        val changes = MutableStateFlow<List<BalanceChange>>(emptyList())
        override fun observeChangesByAccount(bankAccountId: String): Flow<List<BalanceChange>> =
            changes.map { list -> list.filter { it.bankAccountId == bankAccountId } }
        override fun observeRecentChanges(limit: Int): Flow<List<BalanceChange>> = changes
        override fun observePendingReviewCount(): Flow<Int> = changes.map { it.size }
        override suspend fun getChangeById(changeId: String): BalanceChange? =
            changes.value.firstOrNull { it.id == changeId }
        override suspend fun existsByDedupKey(bankAccountId: String, dedupKey: String): Boolean =
            changes.value.any { it.bankAccountId == bankAccountId && it.dedupKey == dedupKey }
        override suspend fun recordChangeAndUpdateBalance(
            change: BalanceChange,
            updatedBalance: Double,
            updatedAt: Long
        ): Result<BalanceChange> {
            changes.value = changes.value + change
            val acct = bankRepo.getAccountById(change.bankAccountId)!!
            bankRepo.saveAccount(acct.copy(currentBalance = updatedBalance, lastUpdatedAt = updatedAt))
            return Result.success(change)
        }
        override suspend fun recordHistoricalChangesWithoutChangingBalance(changes: List<BalanceChange>): Result<Unit> =
            Result.success(Unit)
        override suspend fun updateChangeStatus(changeId: String, status: BalanceChangeStatus, linkedTransactionId: String?): Result<Unit> {
            changes.value = changes.value.map { if (it.id == changeId) it.copy(status = status, linkedTransactionId = linkedTransactionId) else it }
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

    private lateinit var bankRepo: FakeBankAccountRepo
    private lateinit var changeRepo: FakeBalanceChangeRepo
    private lateinit var txRepo: FakeTxRepo
    private lateinit var settingsRepo: FakeSettingsRepository
    private lateinit var useCase: ProcessIncomingBankNotificationUseCase

    @Before
    fun setUp() {
        val vcb = BankAccount(
            id = "vcb-1",
            userId = "u1",
            bankCode = "VCB",
            bankName = "Vietcombank",
            accountNumberMasked = "****1234",
            last4Digits = "1234",
            currentBalance = 15_000_000.0,
            recordingMode = RecordingMode.AUTO_RECORD
        )
        bankRepo = FakeBankAccountRepo(listOf(vcb))
        changeRepo = FakeBalanceChangeRepo(bankRepo)
        txRepo = FakeTxRepo()
        settingsRepo = FakeSettingsRepository()

        val catRepo = object : CategoryRepository {
            private val list = listOf(Category(id = "c1", name = "Ăn uống", type = "expense"))
            override fun getAllCategories(): Flow<List<Category>> = flowOf(list)
            override fun getCategoriesByType(type: String): Flow<List<Category>> = flowOf(list)
            override fun getTopLevelCategories(): Flow<List<Category>> = flowOf(list)
            override fun getTopLevelCategoriesByType(type: String): Flow<List<Category>> = flowOf(list)
            override fun getSubcategories(parentId: String): Flow<List<Category>> = flowOf(emptyList())
            override suspend fun addCategory(category: Category): Result<Category> = Result.success(category)
            override suspend fun deleteCategory(categoryId: String): Result<Unit> = Result.success(Unit)
            override suspend fun getCategoryById(categoryId: String): Result<Category> = Result.failure(NoSuchElementException())
        }

        val parser = BankAlertParser()
        val suggest = SuggestCategoryForBankAlertUseCase(
            predictCategoryUseCase = PredictCategoryUseCase(mockk<AiServiceRepository>(relaxed = true)),
            categoryRepository = catRepo,
            transactionRepository = txRepo
        )
        val createTx = CreateTransactionFromBalanceChangeUseCase(AddTransactionUseCase(txRepo), changeRepo)
        val record = RecordBalanceChangeUseCase(bankRepo, changeRepo, suggest, createTx, parser)
        useCase = ProcessIncomingBankNotificationUseCase(parser, bankRepo, record, settingsRepo)
    }

    @Test
    fun realVcbNotification_autoRecordsBankNotificationTransaction() = runTest {
        val outcome = useCase(
            packageName = "com.VCB",
            title = "VCB Digibank",
            body = "Tai khoan 1029xxxx1234 vua tru 125,000 VND. So du hien tai 14,875,000 VND. Noi dung: Highlands Coffee"
        ).getOrThrow()

        assertTrue(outcome is NotificationProcessOutcome.Processed)
        val processed = outcome as NotificationProcessOutcome.Processed
        assertTrue(processed.result is RecordBalanceResult.Recorded)
        assertEquals(BalanceChangeSource.BANK_NOTIFICATION, (processed.result as RecordBalanceResult.Recorded).change.source)
        assertEquals(14_875_000.0, bankRepo.getAccountById("vcb-1")!!.currentBalance, 0.01)
        assertEquals(1, txRepo.txs.size)
        assertEquals("Ăn uống", txRepo.txs.first().category)
        assertEquals(1, settingsRepo.recentCapturedNotifications.value.size)
    }

    @Test
    fun shellNotification_blockedUnlessDeveloperModeAndFlagEnabled() = runTest {
        val blocked = useCase(
            packageName = BankAppRegistry.SHELL_TEST_PACKAGE,
            title = "VCB Digibank",
            body = "Tai khoan 1029xxxx1234 vua tru 50,000 VND. Noi dung: Cafe"
        ).getOrThrow()
        assertEquals(NotificationProcessOutcome.PackageIgnored, blocked)

        settingsRepo.setDeveloperModeEnabled(true)
        settingsRepo.setAllowShellTestNotifications(true)

        val allowed = useCase(
            packageName = BankAppRegistry.SHELL_TEST_PACKAGE,
            title = "VCB Digibank",
            body = "Tai khoan 1029xxxx1234 vua tru 50,000 VND. Noi dung: Cafe"
        ).getOrThrow()
        assertTrue(allowed is NotificationProcessOutcome.Processed)
        assertEquals(14_950_000.0, bankRepo.getAccountById("vcb-1")!!.currentBalance, 0.01)
    }

    @Test
    fun disabledBankPackage_isIgnored() = runTest {
        settingsRepo.toggleMonitoredBankPackage("com.VCB", false)

        val outcome = useCase(
            packageName = "com.VCB",
            title = "VCB Digibank",
            body = "Tai khoan 1029xxxx1234 vua tru 50,000 VND. Noi dung: Cafe"
        ).getOrThrow()

        assertEquals(NotificationProcessOutcome.PackageIgnored, outcome)
        assertEquals(0, txRepo.txs.size)
    }
}
