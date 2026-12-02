package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.repository.BankAccountRepository
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs

sealed interface RecordBalanceResult {
    data class Recorded(
        val change: BalanceChange,
        val autoCreatedTransaction: Transaction?
    ) : RecordBalanceResult

    data object DuplicateSkipped : RecordBalanceResult
    data object NoBalanceChange : RecordBalanceResult
    data class AccountInactive(val bankAccountId: String) : RecordBalanceResult
}

/**
 * Core engine that detects balance fluctuations, enforces idempotency,
 * atomically persists the [BalanceChange] and updated account balance,
 * and auto-records a [Transaction] when the account uses [RecordingMode.AUTO_RECORD].
 */
class RecordBalanceChangeUseCase @Inject constructor(
    private val bankAccountRepository: BankAccountRepository,
    private val balanceChangeRepository: BalanceChangeRepository,
    private val suggestCategoryUseCase: SuggestCategoryForBankAlertUseCase,
    private val createTransactionUseCase: CreateTransactionFromBalanceChangeUseCase,
    private val bankAlertParser: BankAlertParser
) {
    suspend fun recordFromNewBalance(
        bankAccountId: String,
        newBalance: Double,
        description: String = "",
        source: BalanceChangeSource = BalanceChangeSource.MANUAL_BALANCE,
        rawMessage: String = "",
        timestamp: Long = System.currentTimeMillis(),
        useAiPrediction: Boolean = false
    ): Result<RecordBalanceResult> {
        val account = bankAccountRepository.getAccountById(bankAccountId)
            ?: return Result.failure(IllegalArgumentException("Bank account not found"))

        if (!account.isActive) {
            return Result.success(RecordBalanceResult.AccountInactive(account.id))
        }

        val delta = newBalance - account.currentBalance
        if (abs(delta) < 0.01) {
            return Result.success(RecordBalanceResult.NoBalanceChange)
        }

        val changeType = if (delta > 0.0) BalanceChangeType.CREDIT else BalanceChangeType.DEBIT
        val amount = abs(delta)

        return persistAndProcess(
            bankAccountId = account.id,
            userId = account.userId,
            recordingMode = account.recordingMode,
            previousBalance = account.currentBalance,
            newBalance = newBalance,
            changeAmount = amount,
            changeType = changeType,
            source = source,
            rawMessage = rawMessage,
            parsedDescription = description.ifBlank {
                if (changeType == BalanceChangeType.CREDIT) "Manual balance increase" else "Manual balance decrease"
            },
            counterparty = "",
            referenceCode = "",
            timestamp = timestamp,
            useAiPrediction = useAiPrediction
        )
    }

    suspend fun recordFromSignedDelta(
        bankAccountId: String,
        amount: Double,
        changeType: BalanceChangeType,
        source: BalanceChangeSource = BalanceChangeSource.SANDBOX_SMS,
        rawMessage: String = "",
        parsedDescription: String = "",
        counterparty: String = "",
        referenceCode: String = "",
        timestamp: Long = System.currentTimeMillis(),
        useAiPrediction: Boolean = true
    ): Result<RecordBalanceResult> {
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return Result.success(RecordBalanceResult.NoBalanceChange)
        }

        val account = bankAccountRepository.getAccountById(bankAccountId)
            ?: return Result.failure(IllegalArgumentException("Bank account not found"))

        if (!account.isActive) {
            return Result.success(RecordBalanceResult.AccountInactive(account.id))
        }

        val signedDelta = if (changeType == BalanceChangeType.CREDIT) amount else -amount
        val previousBalance = account.currentBalance
        val computedNewBalance = previousBalance + signedDelta

        return persistAndProcess(
            bankAccountId = account.id,
            userId = account.userId,
            recordingMode = account.recordingMode,
            previousBalance = previousBalance,
            newBalance = computedNewBalance,
            changeAmount = amount,
            changeType = changeType,
            source = source,
            rawMessage = rawMessage,
            parsedDescription = parsedDescription.ifBlank {
                if (changeType == BalanceChangeType.CREDIT) "Bank credit" else "Bank debit"
            },
            counterparty = counterparty,
            referenceCode = referenceCode,
            timestamp = timestamp,
            useAiPrediction = useAiPrediction
        )
    }

    private suspend fun persistAndProcess(
        bankAccountId: String,
        userId: String,
        recordingMode: RecordingMode,
        previousBalance: Double,
        newBalance: Double,
        changeAmount: Double,
        changeType: BalanceChangeType,
        source: BalanceChangeSource,
        rawMessage: String,
        parsedDescription: String,
        counterparty: String,
        referenceCode: String,
        timestamp: Long,
        useAiPrediction: Boolean
    ): Result<RecordBalanceResult> {
        val dedupKey = bankAlertParser.buildDedupKey(
            bankAccountId = bankAccountId,
            referenceCode = referenceCode,
            changeType = changeType,
            changeAmount = changeAmount,
            newBalance = newBalance,
            timestamp = timestamp
        )

        if (balanceChangeRepository.existsByDedupKey(bankAccountId, dedupKey)) {
            return Result.success(RecordBalanceResult.DuplicateSkipped)
        }

        val suggestedCategory = suggestCategoryUseCase(
            description = parsedDescription,
            amount = changeAmount,
            changeType = changeType,
            useAiPrediction = useAiPrediction
        )

        val change = BalanceChange(
            id = UUID.randomUUID().toString(),
            userId = userId,
            bankAccountId = bankAccountId,
            previousBalance = previousBalance,
            newBalance = newBalance,
            changeAmount = changeAmount,
            changeType = changeType,
            source = source,
            rawMessage = rawMessage,
            parsedDescription = parsedDescription,
            counterparty = counterparty,
            referenceCode = referenceCode,
            dedupKey = dedupKey,
            suggestedCategory = suggestedCategory,
            timestamp = timestamp,
            status = BalanceChangeStatus.PENDING_REVIEW,
            linkedTransactionId = null
        )

        val savedResult = balanceChangeRepository.recordChangeAndUpdateBalance(
            change = change,
            updatedBalance = newBalance,
            updatedAt = timestamp
        )
        val savedChange = savedResult.getOrElse { return Result.failure(it) }

        if (recordingMode == RecordingMode.AUTO_RECORD) {
            val txResult = createTransactionUseCase(
                changeId = savedChange.id,
                overrideCategory = suggestedCategory,
                overrideDescription = parsedDescription,
                targetStatus = BalanceChangeStatus.AUTO_RECORDED
            )
            val createdTx = txResult.getOrNull()
            if (createdTx != null) {
                val updated = savedChange.copy(
                    status = BalanceChangeStatus.AUTO_RECORDED,
                    linkedTransactionId = createdTx.id
                )
                return Result.success(RecordBalanceResult.Recorded(updated, createdTx))
            }
        }

        return Result.success(RecordBalanceResult.Recorded(savedChange, null))
    }
}
