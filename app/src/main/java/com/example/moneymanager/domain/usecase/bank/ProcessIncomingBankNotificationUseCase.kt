package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.BankAppRegistry
import com.example.moneymanager.domain.model.CapturedBankNotification
import com.example.moneymanager.domain.model.ParsedBankAlert
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.BankAccountRepository
import com.example.moneymanager.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject

sealed interface NotificationProcessOutcome {
    data object SyncDisabled : NotificationProcessOutcome
    data object PackageIgnored : NotificationProcessOutcome
    data object NotTransactionAlert : NotificationProcessOutcome
    data class NoMatchingAccount(val parsedAlert: ParsedBankAlert) : NotificationProcessOutcome
    data class Processed(
        val account: BankAccount,
        val result: RecordBalanceResult
    ) : NotificationProcessOutcome
}

/**
 * Pure domain pipeline for incoming Android system notifications captured by
 * [com.example.moneymanager.service.BankNotificationListenerService].
 */
class ProcessIncomingBankNotificationUseCase @Inject constructor(
    private val bankAlertParser: BankAlertParser,
    private val bankAccountRepository: BankAccountRepository,
    private val recordBalanceChangeUseCase: RecordBalanceChangeUseCase,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(
        packageName: String,
        title: String,
        body: String,
        postTime: Long = System.currentTimeMillis()
    ): Result<NotificationProcessOutcome> {
        if (!settingsRepository.isBankNotificationSyncEnabled.value) {
            return Result.success(NotificationProcessOutcome.SyncDisabled)
        }

        val isShellTest = packageName == BankAppRegistry.SHELL_TEST_PACKAGE
        if (isShellTest) {
            if (!settingsRepository.isDeveloperModeEnabled.value ||
                !settingsRepository.allowShellTestNotifications.value
            ) {
                return Result.success(NotificationProcessOutcome.PackageIgnored)
            }
        } else if (packageName !in settingsRepository.monitoredBankPackages.value) {
            return Result.success(NotificationProcessOutcome.PackageIgnored)
        }

        val appInfo = BankAppRegistry.findByPackage(packageName)
        val appLabel = appInfo?.displayName ?: if (isShellTest) "ADB Test Shell" else packageName
        val combinedText = listOf(title.trim(), body.trim())
            .filter { it.isNotBlank() }
            .joinToString("\n")

        val parsed = bankAlertParser.parse(
            rawMessage = combinedText,
            senderHint = appInfo?.displayName.orEmpty(),
            timestamp = postTime
        )
        if (parsed == null) {
            settingsRepository.recordCapturedNotification(
                CapturedBankNotification(
                    id = UUID.randomUUID().toString(),
                    packageName = packageName,
                    appLabel = appLabel,
                    summary = combinedText.take(80),
                    outcome = "Ignored (not a balance alert)",
                    isSuccess = false,
                    timestamp = postTime
                )
            )
            return Result.success(NotificationProcessOutcome.NotTransactionAlert)
        }

        val activeAccounts = bankAccountRepository.observeAccounts().first().filter { it.isActive }
        val targetAccount = resolveMatchingAccount(activeAccounts, parsed, appInfo?.bankCode)
        if (targetAccount == null) {
            settingsRepository.recordCapturedNotification(
                CapturedBankNotification(
                    id = UUID.randomUUID().toString(),
                    packageName = packageName,
                    appLabel = appLabel,
                    summary = "${parsed.bankCode}: ${parsed.description}".take(80),
                    outcome = "No active matching bank account",
                    isSuccess = false,
                    timestamp = postTime
                )
            )
            return Result.success(NotificationProcessOutcome.NoMatchingAccount(parsed))
        }

        val recordResult = recordBalanceChangeUseCase.recordFromSignedDelta(
            bankAccountId = targetAccount.id,
            amount = parsed.amount,
            changeType = parsed.changeType,
            source = BalanceChangeSource.BANK_NOTIFICATION,
            rawMessage = parsed.rawMessage,
            parsedDescription = parsed.description,
            counterparty = parsed.counterparty,
            referenceCode = parsed.referenceCode,
            timestamp = postTime,
            useAiPrediction = true
        )

        return recordResult.fold(
            onSuccess = { outcome ->
                val statusText = when (outcome) {
                    is RecordBalanceResult.Recorded ->
                        if (outcome.autoCreatedTransaction != null) {
                            "Auto-recorded -> ${outcome.autoCreatedTransaction.category}"
                        } else {
                            "Saved to Pending Review"
                        }
                    RecordBalanceResult.DuplicateSkipped -> "Duplicate skipped"
                    RecordBalanceResult.NoBalanceChange -> "No change"
                    is RecordBalanceResult.AccountInactive -> "Account paused"
                }
                settingsRepository.recordCapturedNotification(
                    CapturedBankNotification(
                        id = UUID.randomUUID().toString(),
                        packageName = packageName,
                        appLabel = "${targetAccount.bankCode} ${targetAccount.accountNumberMasked}",
                        summary = parsed.description.take(80),
                        outcome = statusText,
                        isSuccess = outcome is RecordBalanceResult.Recorded,
                        timestamp = postTime
                    )
                )
                Result.success(NotificationProcessOutcome.Processed(targetAccount, outcome))
            },
            onFailure = { e ->
                settingsRepository.recordCapturedNotification(
                    CapturedBankNotification(
                        id = UUID.randomUUID().toString(),
                        packageName = packageName,
                        appLabel = appLabel,
                        summary = parsed.description.take(80),
                        outcome = e.message ?: "Processing error",
                        isSuccess = false,
                        timestamp = postTime
                    )
                )
                Result.failure(e)
            }
        )
    }

    private fun resolveMatchingAccount(
        activeAccounts: List<BankAccount>,
        parsed: ParsedBankAlert,
        packageBankCode: String?
    ): BankAccount? {
        if (activeAccounts.isEmpty()) return null

        val targetCode = packageBankCode ?: parsed.bankCode
        if (parsed.accountHint.isNotBlank()) {
            // Prefer exact bank + last4, then any active account with matching last4
            activeAccounts.firstOrNull {
                it.bankCode.equals(targetCode, ignoreCase = true) && it.last4Digits == parsed.accountHint
            }?.let { return it }

            activeAccounts.firstOrNull {
                it.last4Digits == parsed.accountHint
            }?.let { return it }
        }

        return activeAccounts.firstOrNull {
            it.bankCode.equals(targetCode, ignoreCase = true)
        }
    }
}
