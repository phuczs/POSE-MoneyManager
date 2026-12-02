package com.example.moneymanager.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BankAccountDao {

    @Query("SELECT * FROM bank_accounts WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAllByUser(userId: String): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getById(userId: String, id: String): BankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: BankAccountEntity)

    @Query("UPDATE bank_accounts SET currentBalance = :balance, lastUpdatedAt = :updatedAt WHERE userId = :userId AND id = :id")
    suspend fun updateBalance(userId: String, id: String, balance: Double, updatedAt: Long)

    @Query("UPDATE bank_accounts SET recordingMode = :mode, lastUpdatedAt = :updatedAt WHERE userId = :userId AND id = :id")
    suspend fun updateRecordingMode(userId: String, id: String, mode: String, updatedAt: Long)

    @Query("UPDATE bank_accounts SET isActive = :isActive, lastUpdatedAt = :updatedAt WHERE userId = :userId AND id = :id")
    suspend fun updateActiveStatus(userId: String, id: String, isActive: Boolean, updatedAt: Long)

    @Query("DELETE FROM bank_accounts WHERE userId = :userId AND id = :id")
    suspend fun deleteById(userId: String, id: String)

    @Query("DELETE FROM bank_accounts WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
