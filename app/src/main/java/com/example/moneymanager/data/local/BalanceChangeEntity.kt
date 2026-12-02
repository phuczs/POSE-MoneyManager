package com.example.moneymanager.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "balance_changes",
    foreignKeys = [
        ForeignKey(
            entity = BankAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["bankAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["userId", "timestamp"]),
        Index(value = ["bankAccountId", "timestamp"]),
        Index(value = ["userId", "status"]),
        Index(value = ["bankAccountId", "dedupKey"], unique = true)
    ]
)
data class BalanceChangeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val bankAccountId: String,
    val previousBalance: Double,
    val newBalance: Double,
    val changeAmount: Double,
    val changeType: String,
    val source: String,
    val rawMessage: String,
    val parsedDescription: String,
    val counterparty: String,
    val referenceCode: String,
    val dedupKey: String,
    val suggestedCategory: String,
    val timestamp: Long,
    val status: String,
    val linkedTransactionId: String?
)
