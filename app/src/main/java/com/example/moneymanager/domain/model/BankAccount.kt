package com.example.moneymanager.domain.model

/**
 * Type of sandbox bank account tracked by the user.
 */
enum class BankAccountType {
    CHECKING,
    SAVINGS,
    CARD_WALLET
}

/**
 * Controls how incoming balance fluctuations are turned into [Transaction] records.
 */
enum class RecordingMode {
    /** Automatically inserts a linked Transaction immediately when balance changes. */
    AUTO_RECORD,
    /** Stores the change in PENDING_REVIEW until the user confirms or ignores it. */
    REVIEW_BEFORE_SAVE
}

/**
 * Pure domain model for a user-configured sandbox bank account.
 *
 * Security note:
 * - Full account numbers are never stored; only [last4Digits] and [accountNumberMasked]
 *   (e.g. "****1234") are persisted.
 * - [userId] is always enforced from the authenticated user in the repository layer.
 */
data class BankAccount(
    val id: String = "",
    val userId: String = "",
    val bankCode: String = "VCB",
    val bankName: String = "",
    val nickname: String = "",
    val accountType: BankAccountType = BankAccountType.CHECKING,
    val accountNumberMasked: String = "",
    val last4Digits: String = "",
    val accountHolder: String = "",
    val branchName: String = "",
    val currentBalance: Double = 0.0,
    val currency: String = "VND",
    val accentColorHex: String = "#006A4E",
    val recordingMode: RecordingMode = RecordingMode.AUTO_RECORD,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUpdatedAt: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = nickname.ifBlank { bankName }
}
