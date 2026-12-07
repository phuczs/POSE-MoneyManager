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
import com.example.moneymanager.widget.MoneyManagerWidgetProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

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
        } catch (e: SecurityException) {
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
        languageCode: String
    ) {
        try {
            val isVi = languageCode.equals("vi", ignoreCase = true)
            val sign = if (isCredit) "+" else "-"
            val title = if (isVi) {
                "$bankLabel $accountMasked: $sign$amountFormatted"
            } else {
                "$bankLabel $accountMasked: $sign$amountFormatted"
            }
            val body = if (autoRecorded) {
                if (isVi) {
                    "Đã tự động ghi vào '$categoryName' • $description"
                } else {
                    "Auto-recorded in '$categoryName' • $description"
                }
            } else {
                if (isVi) {
                    "Biến động mới đang chờ xác nhận • $description"
                } else {
                    "New balance change pending review • $description"
                }
            }
            val navTarget = "$NAV_BANK_DETAIL_PREFIX$bankAccountId"
            persistNotification(
                type = AppNotificationType.BANK_BALANCE,
                title = title,
                message = body,
                navTarget = navTarget
            )

            val notificationId = 6400 + (bankAccountId.hashCode() and 0xFF)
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

            val builder = NotificationCompat.Builder(context, BANK_BALANCE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            with(NotificationManagerCompat.from(context)) {
                notify(notificationId, builder.build())
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}