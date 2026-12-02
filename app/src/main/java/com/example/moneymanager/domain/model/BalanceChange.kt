package com.example.moneymanager.domain.model

enum class BalanceChangeType {
    CREDIT,
    DEBIT
}

enum class BalanceChangeSource {
    BANK_NOTIFICATION,
    SANDBOX_SMS,
    MANUAL_BALANCE,
    DEMO_BATCH
}

enum class BalanceChangeStatus {
    AUTO_RECORDED,
    PENDING_REVIEW,
    CONFIRMED,
    IGNORED
}

/**
 * Pure domain model representing a single detected balance fluctuation on a [BankAccount].
 */
data class BalanceChange(
    val id: String = "",
    val userId: String = "",
    val bankAccountId: String = "",
    val previousBalance: Double = 0.0,
    val newBalance: Double = 0.0,
    val changeAmount: Double = 0.0,
    val changeType: BalanceChangeType = BalanceChangeType.DEBIT,
    val source: BalanceChangeSource = BalanceChangeSource.SANDBOX_SMS,
    val rawMessage: String = "",
    val parsedDescription: String = "",
    val counterparty: String = "",
    val referenceCode: String = "",
    val dedupKey: String = "",
    val suggestedCategory: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val status: BalanceChangeStatus = BalanceChangeStatus.PENDING_REVIEW,
    val linkedTransactionId: String? = null
)
