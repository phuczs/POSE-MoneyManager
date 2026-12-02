package com.example.moneymanager

import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.parser.AccountNumberMasker
import com.example.moneymanager.domain.repository.BankAccountRepository
import com.example.moneymanager.domain.usecase.bank.SaveBankAccountInput
import com.example.moneymanager.domain.usecase.bank.SaveBankAccountUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SaveBankAccountUseCaseTest {

    private class FakeBankAccountRepository : BankAccountRepository {
        val store = MutableStateFlow<List<BankAccount>>(emptyList())

        override fun observeAccounts(): Flow<List<BankAccount>> = store

        override suspend fun getAccountById(id: String): BankAccount? =
            store.value.firstOrNull { it.id == id }

        override suspend fun saveAccount(account: BankAccount): Result<BankAccount> {
            val current = store.value.toMutableList()
            val idx = current.indexOfFirst { it.id == account.id }
            if (idx >= 0) current[idx] = account else current.add(account)
            store.value = current
            return Result.success(account)
        }

        override suspend fun updateRecordingMode(accountId: String, mode: RecordingMode): Result<Unit> =
            Result.success(Unit)

        override suspend fun toggleActive(accountId: String, isActive: Boolean): Result<Unit> =
            Result.success(Unit)

        override suspend fun deleteAccount(accountId: String): Result<Unit> {
            store.value = store.value.filterNot { it.id == accountId }
            return Result.success(Unit)
        }

        override suspend fun clearLocalCacheForUser(userId: String) {
            store.value = emptyList()
        }
    }

    private lateinit var repository: FakeBankAccountRepository
    private lateinit var useCase: SaveBankAccountUseCase

    @Before
    fun setUp() {
        repository = FakeBankAccountRepository()
        useCase = SaveBankAccountUseCase(repository)
    }

    @Test
    fun masker_normalizesFullAndShortNumbersCorrectly() {
        val full = AccountNumberMasker.normalizeAndMask("1029 8844 5512 34")
        assertEquals("1234", full?.last4Digits)
        assertEquals("****1234", full?.masked)

        val short = AccountNumberMasker.normalizeAndMask("5678")
        assertEquals("5678", short?.last4Digits)
        assertEquals("****5678", short?.masked)

        val preMasked = AccountNumberMasker.normalizeAndMask("****9012")
        assertEquals("9012", preMasked?.last4Digits)
        assertEquals("****9012", preMasked?.masked)

        assertNull(AccountNumberMasker.normalizeAndMask("123"))
        assertNull(AccountNumberMasker.normalizeAndMask("12345"))
        assertNull(AccountNumberMasker.normalizeAndMask("ABC1234"))
    }

    @Test
    fun saveBankAccount_masksAccountNumberAndPersists() = runTest {
        val result = useCase(
            SaveBankAccountInput(
                bankCode = "VCB",
                bankName = "Vietcombank",
                nickname = "TK Luong",
                accountType = BankAccountType.CHECKING,
                rawAccountNumber = "1029-4455-8899-1234",
                accountHolder = "NGUYEN VAN A",
                branchName = "CN Sai Gon",
                balance = 15_000_000.0,
                currency = "VND",
                accentColorHex = "#006A4E",
                recordingMode = RecordingMode.AUTO_RECORD
            )
        )

        assertTrue(result.isSuccess)
        val saved = result.getOrThrow()
        assertEquals("****1234", saved.accountNumberMasked)
        assertEquals("1234", saved.last4Digits)
        assertEquals("TK Luong", saved.displayTitle)
        assertEquals(15_000_000.0, saved.currentBalance, 0.01)
    }

    @Test
    fun saveBankAccount_rejectsNegativeBalanceOrEmptyBankName() = runTest {
        val badBalance = useCase(
            SaveBankAccountInput(
                bankCode = "VCB",
                bankName = "Vietcombank",
                nickname = "",
                accountType = BankAccountType.CHECKING,
                rawAccountNumber = "1234",
                accountHolder = "NGUYEN VAN A",
                branchName = "",
                balance = -500.0,
                currency = "VND",
                accentColorHex = "#006A4E",
                recordingMode = RecordingMode.AUTO_RECORD
            )
        )
        assertTrue(badBalance.isFailure)

        val emptyBank = useCase(
            SaveBankAccountInput(
                bankCode = "VCB",
                bankName = "   ",
                nickname = "",
                accountType = BankAccountType.CHECKING,
                rawAccountNumber = "1234",
                accountHolder = "NGUYEN VAN A",
                branchName = "",
                balance = 100_000.0,
                currency = "VND",
                accentColorHex = "#006A4E",
                recordingMode = RecordingMode.AUTO_RECORD
            )
        )
        assertTrue(emptyBank.isFailure)
    }
}
