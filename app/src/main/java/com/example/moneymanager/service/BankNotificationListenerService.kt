package com.example.moneymanager.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.usecase.bank.NotificationProcessOutcome
import com.example.moneymanager.domain.usecase.bank.ProcessIncomingBankNotificationUseCase
import com.example.moneymanager.domain.usecase.bank.RecordBalanceResult
import com.example.moneymanager.util.NotificationHelper
import com.example.moneymanager.util.toCurrencyString
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Listens to real-time Android status bar notifications from monitored Vietnamese banking
 * and e-wallet applications and forwards valid balance alerts into the domain pipeline.
 */
class BankNotificationListenerService : NotificationListenerService() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ListenerEntryPoint {
        fun processIncomingBankNotificationUseCase(): ProcessIncomingBankNotificationUseCase
        fun settingsRepository(): SettingsRepository
        fun notificationHelper(): NotificationHelper
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentFingerprints = ArrayDeque<String>(36)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return

        // Guard 1: Never inspect MoneyTracker's own notifications (prevents infinite loops).
        if (pkg == applicationContext.packageName) return

        val notification = sbn.notification ?: return
        // Guard 2: Skip persistent ongoing services and parent group summary notifications.
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString("\n") { it?.toString().orEmpty() }
            .orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()

        val bodyParts = mutableListOf<String>()
        fun appendDistinct(rawPart: String) {
            val trimmed = rawPart.trim()
            if (trimmed.isBlank()) return
            if (bodyParts.any { it.contains(trimmed, ignoreCase = true) }) return
            bodyParts.removeAll { trimmed.contains(it, ignoreCase = true) }
            bodyParts.add(trimmed)
        }
        appendDistinct(bigText)
        appendDistinct(textLines)
        appendDistinct(text)
        appendDistinct(subText)
        val body = bodyParts.joinToString("\n")
        if (title.isBlank() && body.isBlank()) return

        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val fingerprint = "${sbn.key}|$postTime|${body.hashCode()}"
        synchronized(recentFingerprints) {
            if (recentFingerprints.contains(fingerprint)) return
            if (recentFingerprints.size >= 32) recentFingerprints.removeFirst()
            recentFingerprints.addLast(fingerprint)
        }

        serviceScope.launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    ListenerEntryPoint::class.java
                )
                val useCase = entryPoint.processIncomingBankNotificationUseCase()
                val settings = entryPoint.settingsRepository()
                val notificationHelper = entryPoint.notificationHelper()

                val outcome = useCase(
                    packageName = pkg,
                    title = title,
                    body = body,
                    postTime = postTime
                ).getOrNull()

                if (outcome is NotificationProcessOutcome.Processed &&
                    outcome.result is RecordBalanceResult.Recorded &&
                    settings.isNotificationsEnabled.value
                ) {
                    val recorded = outcome.result
                    val acct = outcome.account
                    val amtText = recorded.change.changeAmount.toCurrencyString(acct.currency)
                    notificationHelper.showBankBalanceAlert(
                        bankAccountId = acct.id,
                        bankLabel = acct.bankCode,
                        accountMasked = acct.accountNumberMasked,
                        amountFormatted = amtText,
                        isCredit = recorded.change.changeType == BalanceChangeType.CREDIT,
                        autoRecorded = recorded.autoCreatedTransaction != null,
                        categoryName = recorded.autoCreatedTransaction?.category
                            ?: recorded.change.suggestedCategory,
                        description = recorded.change.parsedDescription,
                        languageCode = settings.currentLanguage.value,
                        changeId = recorded.change.id,
                        transactionId = recorded.autoCreatedTransaction?.id
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed handling incoming notification from $pkg: ${e.message}")
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BankNotifListener"
    }
}
