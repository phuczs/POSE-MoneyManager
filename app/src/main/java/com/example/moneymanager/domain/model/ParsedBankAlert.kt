package com.example.moneymanager.domain.model

/**
 * Result produced by [com.example.moneymanager.domain.parser.BankAlertParser]
 * from a simulated bank SMS or push alert payload.
 */
data class ParsedBankAlert(
    val bankCode: String,
    val bankName: String,
    val accountHint: String,
    val amount: Double,
    val newBalance: Double?,
    val changeType: BalanceChangeType,
    val description: String,
    val counterparty: String,
    val referenceCode: String,
    val rawMessage: String,
    val timestamp: Long
)
