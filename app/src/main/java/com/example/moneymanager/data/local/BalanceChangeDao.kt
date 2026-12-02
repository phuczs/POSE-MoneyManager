package com.example.moneymanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BalanceChangeDao {

    @Query("SELECT * FROM balance_changes WHERE userId = :userId AND bankAccountId = :bankAccountId ORDER BY timestamp DESC")
    fun observeByAccount(userId: String, bankAccountId: String): Flow<List<BalanceChangeEntity>>

    @Query("SELECT * FROM balance_changes WHERE userId = :userId ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(userId: String, limit: Int): Flow<List<BalanceChangeEntity>>

    @Query("SELECT COUNT(*) FROM balance_changes WHERE userId = :userId AND status = 'PENDING_REVIEW'")
    fun observePendingReviewCount(userId: String): Flow<Int>

    @Query("SELECT * FROM balance_changes WHERE userId = :userId AND id = :changeId LIMIT 1")
    suspend fun getById(userId: String, changeId: String): BalanceChangeEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM balance_changes WHERE userId = :userId AND bankAccountId = :bankAccountId AND dedupKey = :dedupKey)")
    suspend fun existsByDedupKey(userId: String, bankAccountId: String, dedupKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(change: BalanceChangeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(changes: List<BalanceChangeEntity>)

    @Query("UPDATE balance_changes SET status = :status, linkedTransactionId = :linkedTransactionId WHERE userId = :userId AND id = :changeId")
    suspend fun updateStatus(userId: String, changeId: String, status: String, linkedTransactionId: String?)

    @Query("DELETE FROM balance_changes WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
