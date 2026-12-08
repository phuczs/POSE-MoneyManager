package com.example.moneymanager.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.moneymanager.MainActivity
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.model.AppNotificationType
import com.example.moneymanager.domain.repository.NotificationRepository
import com.example.moneymanager.service.BankNotificationActionReceiver
import com.example.moneymanager.widget.MoneyManagerWidgetProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class BankBalanceAlertEvent(
    val bankAccountId: String,
    val changeId: String,
    val transactionId: String?,
    val title: String,
    val message: String,
    val navTarget: String,
    val autoRecorded: Boolean,
    val isCredit: Boolean
)

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationRepository: NotificationRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val CHANNEL_ID = "budget_alerts"
        const val CHANNEL_NAME = "Budget Alerts"
        const val RECURRING_CHANNEL_ID = "recurring_transactions"
        const val RECURRING_CHANNEL_NAME = "Recurring Transactions"
        const val AI_COACH_CHANNEL_ID = "ai_coach"
        const val AI_COACH_CHANNEL_NAME = "AI Coach & Weekly Digest"
        const val BANK_BALANCE_CHANNEL_ID = "bank_balance_alerts"
        const val BANK_BALANCE_CHANNEL_NAME = "Bank Balance Alerts"
        const val NAV_WEEKLY_DIGEST = "weekly_digest"
        const val NAV_BUDGETS = "budgets"
        const val NAV_RECURRING = "recurring"
        const val NAV_BANK_DETAIL_PREFIX = "bank_detail:"
        const val NAV_BANK_DETAIL_CONFIRM_PREFIX = "bank_confirm:"
        const val NAV_EDIT_TRANSACTION_PREFIX = "edit_transaction:"

        private val _liveBankAlertEvents = MutableSharedFlow<BankBalanceAlertEvent>(
            extraBufferCapacity = 16
        )
        val liveBankAlertEvents: SharedFlow<BankBalanceAlertEvent> =
            _liveBankAlertEvents.asSharedFlow()

        fun buildBankNavTarget(
            bankAccountId: String,
            changeId: String,
            transactionId: String?
        ): String = when {
            !transactionId.isNullOrBlank() -> "$NAV_EDIT_TRANSACTION_PREFIX$transactionId"
            changeId.isNotBlank() -> "$NAV_BANK_DETAIL_CONFIRM_PREFIX$bankAccountId|$changeId"
            else -> "$NAV_BANK_DETAIL_PREFIX$bankAccountId"
        }
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val budgetChannel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for budget limits"
            }
            manager.createNotificationChannel(budgetChannel)

            val recurringChannel = NotificationChannel(
                RECURRING_CHANNEL_ID,
                RECURRING_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for automated recurring transactions"
            }
            manager.createNotificationChannel(recurringChannel)

            val aiCoachChannel = NotificationChannel(
                AI_COACH_CHANNEL_ID,
                AI_COACH_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Proactive AI Coach nudges and Monday Weekly Financial Digest"
            }
            manager.createNotificationChannel(aiCoachChannel)

            val bankChannel = NotificationChannel(
                BANK_BALANCE_CHANNEL_ID,
                BANK_BALANCE_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for sandbox bank balance fluctuations and auto-recorded transactions"
            }
            manager.createNotificationChannel(bankChannel)
        }
    }

    private fun persistNotification(
        type: AppNotificationType,
        title: String,
        message: String,
        navTarget: String = ""
    ) {
        scope.launch {
            runCatching {
                notificationRepository.saveNotification(
                    AppNotification(
                        id = UUID.randomUUID().toString(),
                        type = type,
                        title = title,
                        message = message,
                        timestamp = System.currentTimeMillis(),
                        isRead = false,
                        navTarget = navTarget
                    )
                )
            }
        }
    }

    fun showBudgetAlert(budgetId: String, budgetName: String, percent: Int) {
        val title = "Budget Alert: $budgetName"
        val message = "You have reached $percent% of your $budgetName budget."
        persistNotification(
            type = AppNotificationType.BUDGET_ALERT,
            title = title,
            message = message,
            navTarget = NAV_BUDGETS
        )
        try {
            val icon = android.R.drawable.stat_sys_warning
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO, NAV_BUDGETS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                budgetId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(message)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(context)) {
                notify(budgetId.hashCode(), builder.build())
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun showRecurringTransactionNotification(count: Int) {
        val title = "Recurring Transactions Processed"
        val message = "Processed $count automated recurring transaction(s)."
        persistNotification(
            type = AppNotificationType.RECURRING,
            title = title,
            message = message,
            navTarget = NAV_RECURRING
        )
        try {
            val icon = android.R.drawable.stat_notify_sync

            val builder = NotificationCompat.Builder(context, RECURRING_CHANNEL_ID)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(context)) {
                notify(System.currentTimeMillis().toInt(), builder.build())
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun showWeeklyDigestNotification(title: String, summary: String) {
        persistNotification(
            type = AppNotificationType.AI_COACH,
            title = title,
            message = summary,
            navTarget = NAV_WEEKLY_DIGEST
        )
        showDeepLinkedCoachNotification(
            notificationId = 5301,
            title = title,
            body = summary,
            navTarget = NAV_WEEKLY_DIGEST
        )
    }

    fun showCoachNudgeNotification(
        nudgeId: String,
        title: String,
        body: String,
        navTarget: String
    ) {
        persistNotification(
            type = AppNotificationType.AI_COACH,
            title = title,
            message = body,
            navTarget = navTarget
        )
        showDeepLinkedCoachNotification(
            notificationId = 5302 + (nudgeId.hashCode() and 0xFF),
            title = title,
            body = body,
            navTarget = navTarget
        )
    }

    private fun showDeepLinkedCoachNotification(
        notificationId: Int,
        title: String,
        body: String,
        navTarget: String
    ) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO, navTarget)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, AI_COACH_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(context)) {
                notify(notificationId, builder.build())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showBankBalanceAlert(
        bankAccountId: String,
        bankLabel: String,
        accountMasked: String,
        amountFormatted: String,
        isCredit: Boolean,
        autoRecorded: Boolean,
        categoryName: String,
        description: String,
        languageCode: String,
        changeId: String = "",
        transactionId: String? = null,
        overrideNotificationId: Int? = null
    ) {
        val isVi = languageCode.equals("vi", ignoreCase = true)
        val sign = if (isCredit) "+" else "-"
        val title = "$bankLabel $accountMasked: $sign$amountFormatted"
        val body = if (autoRecorded) {
            if (isVi) {
                "Đã ghi giao dịch '$categoryName' • $description. Nhấn để cập nhật chi tiết"
            } else {
                "Recorded transaction '$categoryName' • $description. Tap to update"
            }
        } else {
            if (isVi) {
                "Biến động mới chưa cập nhật transaction • Gợi ý '$categoryName' • $description"
            } else {
                "Balance change needs transaction update • Suggested '$categoryName' • $description"
            }
        }

        val navTarget = buildBankNavTarget(bankAccountId, changeId, transactionId)

        // Emit in-app live alert & update home screen widget regardless of OS notification permission
        _liveBankAlertEvents.tryEmit(
            BankBalanceAlertEvent(
                bankAccountId = bankAccountId,
                changeId = changeId,
                transactionId = transactionId,
                title = title,
                message = body,
                navTarget = navTarget,
                autoRecorded = autoRecorded,
                isCredit = isCredit
            )
        )
        MoneyManagerWidgetProvider.updateAllWidgets(context)

        // Avoid duplicating notification history entry when refreshing in-place after quick-confirm
        if (overrideNotificationId == null) {
            persistNotification(
                type = AppNotificationType.BANK_BALANCE,
                title = title,
                message = body,
                navTarget = navTarget
            )
        }

        try {
            val notifKey = changeId.ifBlank { "$bankAccountId:${System.currentTimeMillis()}" }
            val notificationId = overrideNotificationId ?: (6400 + (notifKey.hashCode() and 0x0FFF))

            val contentIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO, navTarget)
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                contentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, BANK_BALANCE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)

            if (autoRecorded && !transactionId.isNullOrBlank()) {
                val editIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(
                        MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO,
                        "$NAV_EDIT_TRANSACTION_PREFIX$transactionId"
                    )
                }
                val editPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId + 10_001,
                    editIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_menu_edit,
                    if (isVi) "Cập nhật GD" else "Update Tx",
                    editPendingIntent
                )

                val accountIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(
                        MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO,
                        "$NAV_BANK_DETAIL_PREFIX$bankAccountId"
                    )
                }
                val accountPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId + 10_002,
                    accountIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_menu_view,
                    if (isVi) "Xem tài khoản" else "Account",
                    accountPendingIntent
                )
            } else if (!autoRecorded && changeId.isNotBlank()) {
                val quickConfirmIntent = Intent(context, BankNotificationActionReceiver::class.java).apply {
                    action = BankNotificationActionReceiver.ACTION_QUICK_CONFIRM
                    putExtra(BankNotificationActionReceiver.EXTRA_CHANGE_ID, changeId)
                    putExtra(BankNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(BankNotificationActionReceiver.EXTRA_BANK_ACCOUNT_ID, bankAccountId)
                    putExtra(BankNotificationActionReceiver.EXTRA_BANK_LABEL, bankLabel)
                    putExtra(BankNotificationActionReceiver.EXTRA_ACCOUNT_MASKED, accountMasked)
                    putExtra(BankNotificationActionReceiver.EXTRA_AMOUNT_FORMATTED, amountFormatted)
                    putExtra(BankNotificationActionReceiver.EXTRA_IS_CREDIT, isCredit)
                    putExtra(BankNotificationActionReceiver.EXTRA_CATEGORY_NAME, categoryName)
                    putExtra(BankNotificationActionReceiver.EXTRA_DESCRIPTION, description)
                }
                val quickConfirmPendingIntent = PendingIntent.getBroadcast(
                    context,
                    notificationId + 10_001,
                    quickConfirmIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_input_add,
                    if (isVi) "Ghi ngay" else "Save Tx",
                    quickConfirmPendingIntent
                )

                val reviewPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId + 10_002,
                    contentIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_menu_edit,
                    if (isVi) "Cập nhật" else "Update",
                    reviewPendingIntent
                )

                val ignoreIntent = Intent(context, BankNotificationActionReceiver::class.java).apply {
                    action = BankNotificationActionReceiver.ACTION_IGNORE
                    putExtra(BankNotificationActionReceiver.EXTRA_CHANGE_ID, changeId)
                    putExtra(BankNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                }
                val ignorePendingIntent = PendingIntent.getBroadcast(
                    context,
                    notificationId + 10_003,
                    ignoreIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    if (isVi) "Bỏ qua" else "Ignore",
                    ignorePendingIntent
                )
            }

            with(NotificationManagerCompat.from(context)) {
                notify(notificationId, builder.build())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}