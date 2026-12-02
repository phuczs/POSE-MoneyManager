package com.example.moneymanager.domain.repository

import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.RecordingMode
import kotlinx.coroutines.flow.Flow

interface BankAccountRepository {
    fun observeAccounts(): Flow<List<BankAccount>>
    suspend fun getAccountById(id: String): BankAccount?
    suspend fun saveAccount(account: BankAccount): Result<BankAccount>
    suspend fun updateRecordingMode(accountId: String, mode: RecordingMode): Result<Unit>
    suspend fun toggleActive(accountId: String, isActive: Boolean): Result<Unit>
    suspend fun deleteAccount(accountId: String): Result<Unit>
    suspend fun clearLocalCacheForUser(userId: String)
}
