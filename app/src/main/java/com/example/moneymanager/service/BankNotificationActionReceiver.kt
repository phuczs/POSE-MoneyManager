package com.example.moneymanager.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.usecase.bank.CreateTransactionFromBalanceChangeUseCase
import com.example.moneymanager.domain.usecase.bank.IgnoreBalanceChangeUseCase
import com.example.moneymanager.util.NotificationHelper
import com.example.moneymanager.widget.MoneyManagerWidgetProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles direct notification action buttons on bank balance alerts
 * (one-tap Save/Confirm or Ignore without requiring the user to open the app).
 */
class BankNotificationActionReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ActionEntryPoint {
        fun createTransactionFromBalanceChangeUseCase(): CreateTransactionFromBalanceChangeUseCase
        fun ignoreBalanceChangeUseCase(): IgnoreBalanceChangeUseCase
        fun notificationHelper(): NotificationHelper
        fun settingsRepository(): SettingsRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val changeId = intent.getStringExtra(EXTRA_CHANGE_ID).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (changeId.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    ActionEntryPoint::class.java
                )
                when (action) {
                    ACTION_QUICK_CONFIRM -> {
                        val category = intent.getStringExtra(EXTRA_CATEGORY_NAME)
                        val description = intent.getStringExtra(EXTRA_DESCRIPTION)
                        val result = entryPoint.createTransactionFromBalanceChangeUseCase()(
                            changeId = changeId,
                            overrideCategory = category,
                            overrideDescription = description,
                            targetStatus = BalanceChangeStatus.CONFIRMED
                        )
                        result.onSuccess { createdTx ->
                            MoneyManagerWidgetProvider.updateAllWidgets(context.applicationContext)
                            val bankAccountId = intent.getStringExtra(EXTRA_BANK_ACCOUNT_ID).orEmpty()
                            val bankLabel = intent.getStringExtra(EXTRA_BANK_LABEL).orEmpty()
                            val accountMasked = intent.getStringExtra(EXTRA_ACCOUNT_MASKED).orEmpty()
                            val amountFormatted = intent.getStringExtra(EXTRA_AMOUNT_FORMATTED).orEmpty()
                            val isCredit = intent.getBooleanExtra(EXTRA_IS_CREDIT, false)
                            val lang = entryPoint.settingsRepository().currentLanguage.value

                            entryPoint.notificationHelper().showBankBalanceAlert(
                                bankAccountId = bankAccountId,
                                bankLabel = bankLabel,
                                accountMasked = accountMasked,
                                amountFormatted = amountFormatted,
                                isCredit = isCredit,
                                autoRecorded = true,
                                categoryName = createdTx.category,
                                description = createdTx.description,
                                languageCode = lang,
                                changeId = changeId,
                                transactionId = createdTx.id,
                                overrideNotificationId = notificationId.takeIf { it > 0 }
                            )
                        }
                    }

                    ACTION_IGNORE -> {
                        entryPoint.ignoreBalanceChangeUseCase()(changeId)
                        if (notificationId > 0) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    }
                }
            } catch (_: Exception) {
                // Swallow receiver background errors safely
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICK_CONFIRM = "com.example.moneymanager.BANK_ACTION_QUICK_CONFIRM"
        const val ACTION_IGNORE = "com.example.moneymanager.BANK_ACTION_IGNORE"

        const val EXTRA_CHANGE_ID = "extra_change_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_BANK_ACCOUNT_ID = "extra_bank_account_id"
        const val EXTRA_BANK_LABEL = "extra_bank_label"
        const val EXTRA_ACCOUNT_MASKED = "extra_account_masked"
        const val EXTRA_AMOUNT_FORMATTED = "extra_amount_formatted"
        const val EXTRA_IS_CREDIT = "extra_is_credit"
        const val EXTRA_CATEGORY_NAME = "extra_category_name"
        const val EXTRA_DESCRIPTION = "extra_description"
    }
}
