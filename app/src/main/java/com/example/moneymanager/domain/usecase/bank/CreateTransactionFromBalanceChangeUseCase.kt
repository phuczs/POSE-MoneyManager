package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.example.moneymanager.domain.usecase.transaction.AddTransactionUseCase
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject

/**
 * Converts a [BalanceChange] into a [Transaction] in the main ledger (Room + Firestore sync)
 * and links the created [Transaction.id] back to the [BalanceChange].
 *
 * Derives `month` and `year` directly from [BalanceChange.timestamp] so backdated demo or
 * bank entries are filed into the correct monthly period.
 */
class CreateTransactionFromBalanceChangeUseCase @Inject constructor(
    private val addTransactionUseCase: AddTransactionUseCase,
    private val balanceChangeRepository: BalanceChangeRepository
) {
    suspend operator fun invoke(
        changeId: String,
        overrideCategory: String? = null,
        overrideDescription: String? = null,
        targetStatus: BalanceChangeStatus = BalanceChangeStatus.CONFIRMED
    ): Result<Transaction> {
        val change = balanceChangeRepository.getChangeById(changeId)
            ?: return Result.failure(IllegalArgumentException("Balance change not found"))

        if (!change.linkedTransactionId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("A transaction is already linked to this balance change"))
        }
        if (change.changeAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Change amount must be positive"))
        }

        val cal = Calendar.getInstance().apply { timeInMillis = change.timestamp }
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)

        val txType = if (change.changeType == BalanceChangeType.CREDIT) "income" else "expense"
        val resolvedCategory = overrideCategory?.trim()?.takeIf { it.isNotBlank() }
            ?: change.suggestedCategory.ifBlank { if (txType == "income") "Salary" else "General" }
        val resolvedDescription = overrideDescription?.trim()?.takeIf { it.isNotBlank() }
            ?: change.parsedDescription.ifBlank {
                change.counterparty.ifBlank { "Bank balance change" }
            }

        val newTx = Transaction(
            id = UUID.randomUUID().toString(),
            userId = change.userId,
            amount = change.changeAmount,
            type = txType,
            category = resolvedCategory,
            description = resolvedDescription,
            date = change.timestamp,
            month = month,
            year = year
        )

        val addResult = addTransactionUseCase(newTx)
        val created = addResult.getOrElse { return Result.failure(it) }

        val statusResult = balanceChangeRepository.updateChangeStatus(
            changeId = change.id,
            status = targetStatus,
            linkedTransactionId = created.id
        )
        return statusResult.fold(
            onSuccess = { Result.success(created) },
            onFailure = { Result.failure(it) }
        )
    }
}

class IgnoreBalanceChangeUseCase @Inject constructor(
    private val balanceChangeRepository: BalanceChangeRepository
) {
    suspend operator fun invoke(changeId: String): Result<Unit> =
        balanceChangeRepository.updateChangeStatus(
            changeId = changeId,
            status = BalanceChangeStatus.IGNORED,
            linkedTransactionId = null
        )
}
