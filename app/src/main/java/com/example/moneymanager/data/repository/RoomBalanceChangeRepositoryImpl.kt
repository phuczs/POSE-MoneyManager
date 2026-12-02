package com.example.moneymanager.data.repository

import androidx.room.withTransaction
import com.example.moneymanager.data.local.AppDatabase
import com.example.moneymanager.data.local.BalanceChangeDao
import com.example.moneymanager.data.local.BankAccountDao
import com.example.moneymanager.data.mapper.toDomain
import com.example.moneymanager.data.mapper.toEntity
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.repository.BalanceChangeRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomBalanceChangeRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val balanceChangeDao: BalanceChangeDao,
    private val bankAccountDao: BankAccountDao,
    private val auth: FirebaseAuth
) : BalanceChangeRepository {

    private fun currentUserId(): String = auth.currentUser?.uid ?: "local_user"

    private fun authUserIdFlow(): Flow<String> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid ?: "local_user")
        }
        trySend(currentUserId())
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeChangesByAccount(bankAccountId: String): Flow<List<BalanceChange>> =
        authUserIdFlow().flatMapLatest { userId ->
            balanceChangeDao.observeByAccount(userId, bankAccountId)
                .map { list -> list.map { it.toDomain() } }
        }.flowOn(Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRecentChanges(limit: Int): Flow<List<BalanceChange>> =
        authUserIdFlow().flatMapLatest { userId ->
            balanceChangeDao.observeRecent(userId, limit)
                .map { list -> list.map { it.toDomain() } }
        }.flowOn(Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePendingReviewCount(): Flow<Int> =
        authUserIdFlow().flatMapLatest { userId ->
            balanceChangeDao.observePendingReviewCount(userId)
        }.flowOn(Dispatchers.IO)

    override suspend fun getChangeById(changeId: String): BalanceChange? = withContext(Dispatchers.IO) {
        balanceChangeDao.getById(currentUserId(), changeId)?.toDomain()
    }

    override suspend fun existsByDedupKey(bankAccountId: String, dedupKey: String): Boolean =
        withContext(Dispatchers.IO) {
            balanceChangeDao.existsByDedupKey(currentUserId(), bankAccountId, dedupKey)
        }

    override suspend fun recordChangeAndUpdateBalance(
        change: BalanceChange,
        updatedBalance: Double,
        updatedAt: Long
    ): Result<BalanceChange> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = currentUserId()
            val prepared = change.copy(
                id = change.id.ifBlank { UUID.randomUUID().toString() },
                userId = userId
            )
            database.withTransaction {
                balanceChangeDao.insert(prepared.toEntity(resolvedUserId = userId))
                bankAccountDao.updateBalance(
                    userId = userId,
                    id = prepared.bankAccountId,
                    balance = updatedBalance,
                    updatedAt = updatedAt
                )
            }
            prepared
        }
    }

    override suspend fun recordHistoricalChangesWithoutChangingBalance(
        changes: List<BalanceChange>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (changes.isEmpty()) return@runCatching
            val userId = currentUserId()
            val entities = changes.map { change ->
                change.copy(
                    id = change.id.ifBlank { UUID.randomUUID().toString() },
                    userId = userId
                ).toEntity(resolvedUserId = userId)
            }
            balanceChangeDao.insertAllIgnore(entities)
        }
    }

    override suspend fun updateChangeStatus(
        changeId: String,
        status: BalanceChangeStatus,
        linkedTransactionId: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            balanceChangeDao.updateStatus(
                userId = currentUserId(),
                changeId = changeId,
                status = status.name,
                linkedTransactionId = linkedTransactionId
            )
        }
    }
}
