package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.parser.AccountNumberMasker
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.repository.BankAccountRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class ObserveBankAccountsUseCase @Inject constructor(
    private val repository: BankAccountRepository
) {
    operator fun invoke(): Flow<List<BankAccount>> = repository.observeAccounts()
}

class ObserveBalanceChangesUseCase @Inject constructor(
    private val repository: BalanceChangeRepository
) {
    fun byAccount(bankAccountId: String): Flow<List<BalanceChange>> =
        repository.observeChangesByAccount(bankAccountId)

    fun recent(limit: Int = 50): Flow<List<BalanceChange>> =
        repository.observeRecentChanges(limit)

    fun pendingReviewCount(): Flow<Int> =
        repository.observePendingReviewCount()
}

data class SaveBankAccountInput(
    val existingId: String? = null,
    val bankCode: String,
    val bankName: String,
    val nickname: String,
    val accountType: BankAccountType,
    val rawAccountNumber: String,
    val accountHolder: String,
    val branchName: String,
    val balance: Double,
    val currency: String,
    val accentColorHex: String,
    val recordingMode: RecordingMode,
    val isActive: Boolean = true
)

/**
 * Validates, masks account numbers via [AccountNumberMasker], and persists a [BankAccount].
 * Creating a new account sets only the opening balance and NEVER creates a fake income transaction.
 */
class SaveBankAccountUseCase @Inject constructor(
    private val repository: BankAccountRepository
) {
    suspend operator fun invoke(input: SaveBankAccountInput): Result<BankAccount> {
        val bankName = input.bankName.trim()
        if (bankName.isBlank()) {
            return Result.failure(IllegalArgumentException("Bank name is required"))
        }
        if (input.balance < 0.0 || input.balance.isNaN() || input.balance.isInfinite()) {
            return Result.failure(IllegalArgumentException("Balance cannot be negative"))
        }

        val masked = AccountNumberMasker.normalizeAndMask(input.rawAccountNumber)
            ?: return Result.failure(
                IllegalArgumentException("Account number must be 4 digits or 6-19 digits")
            )

        val holder = input.accountHolder.trim()
        if (holder.isBlank()) {
            return Result.failure(IllegalArgumentException("Account holder name is required"))
        }

        val existing = input.existingId?.takeIf { it.isNotBlank() }?.let { repository.getAccountById(it) }
        val now = System.currentTimeMillis()

        val account = BankAccount(
            id = existing?.id ?: UUID.randomUUID().toString(),
            userId = existing?.userId.orEmpty(),
            bankCode = input.bankCode.trim().ifBlank { "BANK" },
            bankName = bankName.take(50),
            nickname = input.nickname.trim().take(40),
            accountType = input.accountType,
            accountNumberMasked = masked.masked,
            last4Digits = masked.last4Digits,
            accountHolder = holder.take(60),
            branchName = input.branchName.trim().take(60),
            currentBalance = input.balance,
            currency = input.currency.trim().ifBlank { "VND" },
            accentColorHex = input.accentColorHex.trim().ifBlank { "#006A4E" },
            recordingMode = input.recordingMode,
            isActive = input.isActive,
            createdAt = existing?.createdAt ?: now,
            lastUpdatedAt = now
        )

        return repository.saveAccount(account)
    }
}

class UpdateBankAccountModeUseCase @Inject constructor(
    private val repository: BankAccountRepository
) {
    suspend fun setRecordingMode(accountId: String, mode: RecordingMode): Result<Unit> =
        repository.updateRecordingMode(accountId, mode)

    suspend fun setActive(accountId: String, isActive: Boolean): Result<Unit> =
        repository.toggleActive(accountId, isActive)
}

class DeleteBankAccountUseCase @Inject constructor(
    private val repository: BankAccountRepository
) {
    suspend operator fun invoke(accountId: String): Result<Unit> =
        repository.deleteAccount(accountId)
}
