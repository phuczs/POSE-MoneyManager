package com.example.moneymanager.data.mapper

import com.example.moneymanager.data.local.BalanceChangeEntity
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType

fun BalanceChangeEntity.toDomain(): BalanceChange = BalanceChange(
    id = id,
    userId = userId,
    bankAccountId = bankAccountId,
    previousBalance = previousBalance,
    newBalance = newBalance,
    changeAmount = changeAmount,
    changeType = runCatching { BalanceChangeType.valueOf(changeType) }.getOrDefault(BalanceChangeType.DEBIT),
    source = runCatching { BalanceChangeSource.valueOf(source) }.getOrDefault(BalanceChangeSource.SANDBOX_SMS),
    rawMessage = rawMessage,
    parsedDescription = parsedDescription,
    counterparty = counterparty,
    referenceCode = referenceCode,
    dedupKey = dedupKey,
    suggestedCategory = suggestedCategory,
    timestamp = timestamp,
    status = runCatching { BalanceChangeStatus.valueOf(status) }.getOrDefault(BalanceChangeStatus.PENDING_REVIEW),
    linkedTransactionId = linkedTransactionId
)

fun BalanceChange.toEntity(resolvedUserId: String = userId): BalanceChangeEntity = BalanceChangeEntity(
    id = id,
    userId = resolvedUserId,
    bankAccountId = bankAccountId,
    previousBalance = previousBalance,
    newBalance = newBalance,
    changeAmount = changeAmount,
    changeType = changeType.name,
    source = source.name,
    rawMessage = rawMessage,
    parsedDescription = parsedDescription,
    counterparty = counterparty,
    referenceCode = referenceCode,
    dedupKey = dedupKey,
    suggestedCategory = suggestedCategory,
    timestamp = timestamp,
    status = status.name,
    linkedTransactionId = linkedTransactionId
)
