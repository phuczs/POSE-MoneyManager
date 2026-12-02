package com.example.moneymanager.data.repository

import com.example.moneymanager.data.local.BankAccountDao
import com.example.moneymanager.data.mapper.toDomain
import com.example.moneymanager.data.mapper.toEntity
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.repository.BankAccountRepository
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
class RoomBankAccountRepositoryImpl @Inject constructor(
    private val dao: BankAccountDao,
    private val auth: FirebaseAuth
) : BankAccountRepository {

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
    override fun observeAccounts(): Flow<List<BankAccount>> =
        authUserIdFlow().flatMapLatest { userId ->
            dao.observeAllByUser(userId).map { entities -> entities.map { it.toDomain() } }
        }.flowOn(Dispatchers.IO)

    override suspend fun getAccountById(id: String): BankAccount? = withContext(Dispatchers.IO) {
        dao.getById(currentUserId(), id)?.toDomain()
    }

    override suspend fun saveAccount(account: BankAccount): Result<BankAccount> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = currentUserId()
            val now = System.currentTimeMillis()
            val resolvedId = account.id.ifBlank { UUID.randomUUID().toString() }
            val prepared = account.copy(
                id = resolvedId,
                userId = userId,
                createdAt = if (account.createdAt > 0L) account.createdAt else now,
                lastUpdatedAt = now
            )
            dao.upsert(prepared.toEntity(resolvedUserId = userId))
            prepared
        }
    }

    override suspend fun updateRecordingMode(accountId: String, mode: RecordingMode): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.updateRecordingMode(
                    userId = currentUserId(),
                    id = accountId,
                    mode = mode.name,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }

    override suspend fun toggleActive(accountId: String, isActive: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.updateActiveStatus(
                    userId = currentUserId(),
                    id = accountId,
                    isActive = isActive,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }

    override suspend fun deleteAccount(accountId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.deleteById(currentUserId(), accountId)
            }
        }

    override suspend fun clearLocalCacheForUser(userId: String) {
        withContext(Dispatchers.IO) {
            dao.deleteAllForUser(userId)
        }
    }
}
