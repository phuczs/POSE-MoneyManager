package com.example.moneymanager.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bank_accounts",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "isActive"])
    ]
)
data class BankAccountEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val bankCode: String,
    val bankName: String,
    val nickname: String,
    val accountType: String,
    val accountNumberMasked: String,
    val last4Digits: String,
    val accountHolder: String,
    val branchName: String,
    val currentBalance: Double,
    val currency: String,
    val accentColorHex: String,
    val recordingMode: String,
    val isActive: Boolean,
    val createdAt: Long,
    val lastUpdatedAt: Long
)
