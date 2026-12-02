package com.example.moneymanager.data.mapper

import com.example.moneymanager.data.local.BankAccountEntity
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.RecordingMode

fun BankAccountEntity.toDomain(): BankAccount = BankAccount(
    id = id,
    userId = userId,
    bankCode = bankCode,
    bankName = bankName,
    nickname = nickname,
    accountType = runCatching { BankAccountType.valueOf(accountType) }.getOrDefault(BankAccountType.CHECKING),
    accountNumberMasked = accountNumberMasked,
    last4Digits = last4Digits,
    accountHolder = accountHolder,
    branchName = branchName,
    currentBalance = currentBalance,
    currency = currency,
    accentColorHex = accentColorHex,
    recordingMode = runCatching { RecordingMode.valueOf(recordingMode) }.getOrDefault(RecordingMode.AUTO_RECORD),
    isActive = isActive,
    createdAt = createdAt,
    lastUpdatedAt = lastUpdatedAt
)

fun BankAccount.toEntity(resolvedUserId: String = userId): BankAccountEntity = BankAccountEntity(
    id = id,
    userId = resolvedUserId,
    bankCode = bankCode,
    bankName = bankName,
    nickname = nickname,
    accountType = accountType.name,
    accountNumberMasked = accountNumberMasked,
    last4Digits = last4Digits,
    accountHolder = accountHolder,
    branchName = branchName,
    currentBalance = currentBalance,
    currency = currency,
    accentColorHex = accentColorHex,
    recordingMode = recordingMode.name,
    isActive = isActive,
    createdAt = createdAt,
    lastUpdatedAt = lastUpdatedAt
)
