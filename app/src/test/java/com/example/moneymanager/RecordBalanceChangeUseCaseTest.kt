package com.example.moneymanager

import androidx.paging.PagingData
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.BankAccount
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
import com.example.moneymanager.domain.usecase.bank.IgnoreBalanceChangeUseCase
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth
import java.util.Calendar

class RecordBalanceChangeUseCaseTest {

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
        override fun observePendingReviewCount(): Flow<Int> =
            changes.map { list -> list.count { it.status == BalanceChangeStatus.PENDING_REVIEW } }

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

        override suspend fun updateChangeStatus(
            changeId: String,
            status: BalanceChangeStatus,
            linkedTransactionId: String?
        ): Result<Unit> {
            changes.value = changes.value.map {
                if (it.id == changeId) it.copy(status = status, linkedTransactionId = linkedTransactionId) else it
            }
            return Result.success(Unit)
        }
    }

    private class FakeTxRepo : TransactionRepository {
        val saved = mutableListOf<Transaction>()
        override fun getAllTransactions(): Flow<List<Transaction>> = flowOf(saved)
        override fun getTransactionsByType(type: String): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getTransactionsByMonth(month: Int, year: Int): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> = flowOf(saved.takeLast(limit))
        override fun getTransactionsByTypeAndMonth(type: String, yearMonth: YearMonth): Flow<List<Transaction>> = flowOf(emptyList())
        override fun searchTransactions(query: String, type: String, category: String, minAmount: Double?, maxAmount: Double?, startDate: Long?, endDate: Long?): Flow<List<Transaction>> = flowOf(emptyList())
        override fun getPagedTransactions(type: String?, month: Int?, year: Int?): Flow<PagingData<Transaction>> = flowOf(PagingData.empty())
        override suspend fun addTransaction(transaction: Transaction): Result<Transaction> {
            saved.add(transaction)
            return Result.success(transaction)
        }
        override suspend fun updateTransaction(transaction: Transaction): Result<Transaction> = Result.success(transaction)
        override suspend fun deleteTransaction(transactionId: String): Result<Unit> = Result.success(Unit)
        override suspend fun getTransactionById(transactionId: String): Result<Transaction> = Result.failure(NoSuchElementException())
        override suspend fun clearLocalCacheForUser(userId: String) {}
    }

    private class FakeCategoryRepo : CategoryRepository {
        private val cats = listOf(
            Category(id = "1", name = "Mua sắm", type = "expense"),
            Category(id = "2", name = "Di chuyển", type = "expense"),
            Category(id = "3", name = "Lương", type = "income")
        )
        override fun getAllCategories(): Flow<List<Category>> = flowOf(cats)
        override fun getCategoriesByType(type: String): Flow<List<Category>> = flowOf(cats.filter { it.type == type })
        override fun getTopLevelCategories(): Flow<List<Category>> = flowOf(cats)
        override fun getTopLevelCategoriesByType(type: String): Flow<List<Category>> = flowOf(cats)
        override fun getSubcategories(parentId: String): Flow<List<Category>> = flowOf(emptyList())
        override suspend fun addCategory(category: Category): Result<Category> = Result.success(category)
        override suspend fun deleteCategory(categoryId: String): Result<Unit> = Result.success(Unit)
        override suspend fun getCategoryById(categoryId: String): Result<Category> = Result.failure(NoSuchElementException())
    }

    private lateinit var bankRepo: FakeBankAccountRepo
    private lateinit var changeRepo: FakeBalanceChangeRepo
    private lateinit var txRepo: FakeTxRepo
    private lateinit var recordUseCase: RecordBalanceChangeUseCase
    private lateinit var createTxUseCase: CreateTransactionFromBalanceChangeUseCase
    private lateinit var ignoreUseCase: IgnoreBalanceChangeUseCase

    @Before
    fun setUp() {
        val autoAccount = BankAccount(
            id = "acc-auto",
            userId = "u1",
            bankCode = "VCB",
            bankName = "Vietcombank",
            accountNumberMasked = "****1234",
            last4Digits = "1234",
            accountHolder = "NGUYEN VAN A",
            currentBalance = 10_000_000.0,
            recordingMode = RecordingMode.AUTO_RECORD
        )
        val reviewAccount = autoAccount.copy(
            id = "acc-review",
            recordingMode = RecordingMode.REVIEW_BEFORE_SAVE
        )
        bankRepo = FakeBankAccountRepo(listOf(autoAccount, reviewAccount))
        changeRepo = FakeBalanceChangeRepo(bankRepo)
        txRepo = FakeTxRepo()
        val suggestCategory = SuggestCategoryForBankAlertUseCase(
            predictCategoryUseCase = PredictCategoryUseCase(mockk<AiServiceRepository>(relaxed = true)),
            categoryRepository = FakeCategoryRepo(),
            transactionRepository = txRepo
        )
        createTxUseCase = CreateTransactionFromBalanceChangeUseCase(
            addTransactionUseCase = AddTransactionUseCase(txRepo),
            balanceChangeRepository = changeRepo
        )
        ignoreUseCase = IgnoreBalanceChangeUseCase(changeRepo)
        recordUseCase = RecordBalanceChangeUseCase(
            bankAccountRepository = bankRepo,
            balanceChangeRepository = changeRepo,
            suggestCategoryUseCase = suggestCategory,
            createTransactionUseCase = createTxUseCase,
            bankAlertParser = BankAlertParser()
        )
    }

    @Test
    fun autoRecordMode_createsLinkedTransactionAndUpdatesBalance() = runTest {
        val oct15 = Calendar.getInstance().apply {
            set(2025, Calendar.OCTOBER, 15, 10, 0, 0)
        }.timeInMillis

        val result = recordUseCase.recordFromSignedDelta(
            bankAccountId = "acc-auto",
            amount = 350_000.0,
            changeType = BalanceChangeType.DEBIT,
            source = BalanceChangeSource.SANDBOX_SMS,
            parsedDescription = "Thanh toan don hang Shopee",
            referenceCode = "FT251015001",
            timestamp = oct15,
            useAiPrediction = false
        ).getOrThrow()

        assertTrue(result is RecordBalanceResult.Recorded)
        val recorded = result as RecordBalanceResult.Recorded
        assertEquals(BalanceChangeStatus.AUTO_RECORDED, recorded.change.status)
        assertNotNull(recorded.autoCreatedTransaction)
        assertEquals("expense", recorded.autoCreatedTransaction!!.type)
        assertEquals(350_000.0, recorded.autoCreatedTransaction.amount, 0.01)
        assertEquals("Mua sắm", recorded.autoCreatedTransaction.category)
        assertEquals(10, recorded.autoCreatedTransaction.month)
        assertEquals(2025, recorded.autoCreatedTransaction.year)
        assertEquals(9_650_000.0, bankRepo.getAccountById("acc-auto")!!.currentBalance, 0.01)
    }

    @Test
    fun duplicateReferenceCode_isSkippedWithoutDoubleTransaction() = runTest {
        recordUseCase.recordFromSignedDelta(
            bankAccountId = "acc-auto",
            amount = 100_000.0,
            changeType = BalanceChangeType.DEBIT,
            parsedDescription = "GrabCar",
            referenceCode = "FT_DUP_999",
            useAiPrediction = false
        )

        val second = recordUseCase.recordFromSignedDelta(
            bankAccountId = "acc-auto",
            amount = 100_000.0,
            changeType = BalanceChangeType.DEBIT,
            parsedDescription = "GrabCar",
            referenceCode = "FT_DUP_999",
            useAiPrediction = false
        ).getOrThrow()

        assertTrue(second is RecordBalanceResult.DuplicateSkipped)
        assertEquals(1, txRepo.saved.size)
        assertEquals(9_900_000.0, bankRepo.getAccountById("acc-auto")!!.currentBalance, 0.01)
    }

    @Test
    fun manualNewBalance_zeroDelta_returnsNoBalanceChange() = runTest {
        val result = recordUseCase.recordFromNewBalance(
            bankAccountId = "acc-auto",
            newBalance = 10_000_000.0
        ).getOrThrow()

        assertTrue(result is RecordBalanceResult.NoBalanceChange)
        assertEquals(0, txRepo.saved.size)
    }

    @Test
    fun reviewMode_holdsPendingUntilConfirmedOrIgnored() = runTest {
        val first = recordUseCase.recordFromNewBalance(
            bankAccountId = "acc-review",
            newBalance = 12_000_000.0,
            description = "Nhan luong thang",
            useAiPrediction = false
        ).getOrThrow() as RecordBalanceResult.Recorded

        assertEquals(BalanceChangeStatus.PENDING_REVIEW, first.change.status)
        assertNull(first.autoCreatedTransaction)
        assertEquals(0, txRepo.saved.size)

        val tx = createTxUseCase(first.change.id).getOrThrow()
        assertEquals("income", tx.type)
        assertEquals(2_000_000.0, tx.amount, 0.01)
        assertEquals(BalanceChangeStatus.CONFIRMED, changeRepo.getChangeById(first.change.id)!!.status)

        val second = recordUseCase.recordFromSignedDelta(
            bankAccountId = "acc-review",
            amount = 50_000.0,
            changeType = BalanceChangeType.DEBIT,
            parsedDescription = "Chuyen khoan noi bo",
            referenceCode = "FT_IGN_1",
            useAiPrediction = false
        ).getOrThrow() as RecordBalanceResult.Recorded

        ignoreUseCase(second.change.id)
        assertEquals(BalanceChangeStatus.IGNORED, changeRepo.getChangeById(second.change.id)!!.status)
        assertEquals(1, txRepo.saved.size)
    }
}
