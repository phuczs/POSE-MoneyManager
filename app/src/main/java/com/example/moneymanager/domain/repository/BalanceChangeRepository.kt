package com.example.moneymanager.domain.repository

import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeStatus
import kotlinx.coroutines.flow.Flow

interface BalanceChangeRepository {
    fun observeChangesByAccount(bankAccountId: String): Flow<List<BalanceChange>>
    fun observeRecentChanges(limit: Int = 50): Flow<List<BalanceChange>>
    fun observePendingReviewCount(): Flow<Int>
    suspend fun getChangeById(changeId: String): BalanceChange?
    suspend fun existsByDedupKey(bankAccountId: String, dedupKey: String): Boolean
    suspend fun recordChangeAndUpdateBalance(
        change: BalanceChange,
        updatedBalance: Double,
        updatedAt: Long
    ): Result<BalanceChange>

    suspend fun recordHistoricalChangesWithoutChangingBalance(
        changes: List<BalanceChange>
    ): Result<Unit>

    suspend fun updateChangeStatus(
        changeId: String,
        status: BalanceChangeStatus,
        linkedTransactionId: String?
    ): Result<Unit>
}
