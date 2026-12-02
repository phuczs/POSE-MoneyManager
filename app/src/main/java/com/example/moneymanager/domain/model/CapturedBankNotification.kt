package com.example.moneymanager.domain.model

data class CapturedBankNotification(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val summary: String,
    val outcome: String,
    val isSuccess: Boolean,
    val timestamp: Long
)
