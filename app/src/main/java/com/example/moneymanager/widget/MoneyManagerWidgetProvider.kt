package com.example.moneymanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.moneymanager.MainActivity
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.domain.usecase.transaction.DeleteTransactionUseCase
import com.example.moneymanager.domain.usecase.transaction.GetAllTransactionsUseCase
import com.example.moneymanager.domain.usecase.transaction.QuickAddTransactionUseCase
import com.example.moneymanager.util.LocaleHelper
import com.example.moneymanager.util.toCurrencyString
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MoneyManagerWidgetProvider : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun quickAddTransactionUseCase(): QuickAddTransactionUseCase
        fun deleteTransactionUseCase(): DeleteTransactionUseCase
        fun getAllTransactionsUseCase(): GetAllTransactionsUseCase
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return

        // Synchronous initial render so launcher never hits "Can't load widget"
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context))
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshWidgetsInternal(context, appWidgetManager, appWidgetIds)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val thisWidget = ComponentName(context, MoneyManagerWidgetProvider::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
        if (appWidgetIds == null || appWidgetIds.isEmpty()) return

        when (intent.action) {
            ACTION_REFRESH_WIDGET -> {
                onUpdate(context, appWidgetManager, appWidgetIds)
            }

            ACTION_TOGGLE_PRIVACY -> {
                val widgetPrefs = widgetPrefs(context)
                val next = !widgetPrefs.getBoolean(KEY_HIDE_BALANCE, false)
                widgetPrefs.edit().putBoolean(KEY_HIDE_BALANCE, next).commit()
                onUpdate(context, appWidgetManager, appWidgetIds)
            }

            ACTION_TOGGLE_PERIOD -> {
                val widgetPrefs = widgetPrefs(context)
                val current = WidgetPeriodMode.fromKey(widgetPrefs.getString(KEY_PERIOD_MODE, null))
                widgetPrefs.edit().putString(KEY_PERIOD_MODE, current.toggled().storageKey).commit()
                onUpdate(context, appWidgetManager, appWidgetIds)
            }

            ACTION_QUICK_PRESET -> {
                val presetIndex = intent.getIntExtra(EXTRA_PRESET_INDEX, -1)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleQuickPreset(context, presetIndex)
                        refreshWidgetsInternal(context, appWidgetManager, appWidgetIds)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_UNDO_LAST -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleUndoLast(context)
                        refreshWidgetsInternal(context, appWidgetManager, appWidgetIds)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun handleQuickPreset(context: Context, presetIndex: Int) {
        val localized = localizedContext(context)
        val settingsPrefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val lang = settingsPrefs.getString("app_language", "vi") ?: "vi"
        val currency = settingsPrefs.getString("selected_currency", if (lang == "vi") "VND" else "USD")
            ?: "VND"

        val userId = currentUserId()
        if (userId.isNullOrBlank()) {
            saveFeedback(
                context = context,
                message = localized.getString(R.string.widget_login_required),
                txId = null
            )
            return
        }

        val presets = WidgetHelpers.presetsFor(lang, currency)
        val preset = presets.getOrNull(presetIndex) ?: return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val result = entryPoint.quickAddTransactionUseCase().addPreset(
            amount = preset.amount,
            description = preset.description,
            categoryKeywords = preset.categoryKeywords,
            type = preset.type
        )
        result.onSuccess { savedTx ->
            val msg = localized.getString(
                R.string.widget_added_feedback,
                savedTx.description,
                savedTx.amount.toCurrencyString(currency)
            )
            saveFeedback(context = context, message = msg, txId = savedTx.id)
        }
    }

    private suspend fun handleUndoLast(context: Context) {
        val prefs = widgetPrefs(context)
        val txId = prefs.getString(KEY_LAST_ADDED_TX_ID, null).orEmpty()
        if (txId.isBlank()) {
            clearFeedback(context)
            return
        }
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        entryPoint.deleteTransactionUseCase()(txId)
        val localized = localizedContext(context)
        saveFeedback(
            context = context,
            message = localized.getString(R.string.widget_undone_feedback),
            txId = null
        )
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.moneymanager.ACTION_REFRESH_WIDGET"
        const val ACTION_TOGGLE_PRIVACY = "com.example.moneymanager.ACTION_TOGGLE_PRIVACY"
        const val ACTION_TOGGLE_PERIOD = "com.example.moneymanager.ACTION_TOGGLE_PERIOD"
        const val ACTION_QUICK_PRESET = "com.example.moneymanager.ACTION_QUICK_PRESET"
        const val ACTION_UNDO_LAST = "com.example.moneymanager.ACTION_UNDO_LAST"

        const val EXTRA_NAVIGATE_TO = "navigate_to"
        const val EXTRA_PRESET_INDEX = "preset_index"
        const val EXTRA_START_MODE = "start_mode"
        const val NAV_ADD_TRANSACTION = "add_transaction"
        const val NAV_CHAT = "chat"
        const val NAV_SCAN_RECEIPT = "scan_receipt"
        const val NAV_VOICE_ADD = "voice_add"
        const val MODE_SMART = "smart"
        const val MODE_MANUAL = "manual"

        private const val WIDGET_PREFS = "widget_state"
        private const val KEY_HIDE_BALANCE = "hide_balance"
        private const val KEY_PERIOD_MODE = "period_mode"
        private const val KEY_LAST_ADDED_TX_ID = "last_added_tx_id"
        private const val KEY_LAST_FEEDBACK_TEXT = "last_feedback_text"
        private const val KEY_LAST_FEEDBACK_TS = "last_feedback_ts"

        fun widgetPrefs(context: Context) =
            context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)

        fun saveFeedback(context: Context, message: String, txId: String?) {
            widgetPrefs(context).edit().apply {
                putString(KEY_LAST_FEEDBACK_TEXT, message)
                putLong(KEY_LAST_FEEDBACK_TS, System.currentTimeMillis())
                if (txId.isNullOrBlank()) remove(KEY_LAST_ADDED_TX_ID) else putString(KEY_LAST_ADDED_TX_ID, txId)
            }.commit()
        }

        fun clearFeedback(context: Context) {
            widgetPrefs(context).edit().apply {
                remove(KEY_LAST_FEEDBACK_TEXT)
                remove(KEY_LAST_FEEDBACK_TS)
                remove(KEY_LAST_ADDED_TX_ID)
            }.commit()
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appContext = context.applicationContext
                val intent = Intent(appContext, MoneyManagerWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_WIDGET
                }
                appContext.sendBroadcast(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private fun localizedContext(context: Context): Context {
            val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            val lang = prefs.getString("app_language", "vi") ?: "vi"
            return LocaleHelper.setLocale(context, lang)
        }

        private fun isDarkWidgetTheme(context: Context): Boolean {
            val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            val mode = AppThemeMode.fromStorageKey(prefs.getString("app_theme_mode", null))
            return when (mode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> {
                    val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    nightMask == Configuration.UI_MODE_NIGHT_YES
                }
            }
        }

        private fun currentUserId(): String? = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }

        private fun widgetBroadcastPendingIntent(
            context: Context,
            requestCode: Int,
            action: String,
            presetIndex: Int? = null
        ): PendingIntent {
            val intent = Intent(context, MoneyManagerWidgetProvider::class.java).apply {
                this.action = action
                if (presetIndex != null) {
                    putExtra(EXTRA_PRESET_INDEX, presetIndex)
                }
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun buildRemoteViews(context: Context): RemoteViews {
            val localized = localizedContext(context)
            val settingsPrefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            val lang = settingsPrefs.getString("app_language", "vi") ?: "vi"
            val currency = settingsPrefs.getString("selected_currency", if (lang == "vi") "VND" else "USD")
                ?: "VND"
            val widgetState = widgetPrefs(context)
            val hideBalance = widgetState.getBoolean(KEY_HIDE_BALANCE, false)
            val periodMode = WidgetPeriodMode.fromKey(widgetState.getString(KEY_PERIOD_MODE, null))
            val isDark = isDarkWidgetTheme(context)

            val views = RemoteViews(context.packageName, R.layout.widget_money_manager)

            // Apply adaptive Light / Dark widget palette
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (isDark) R.drawable.bg_widget_card_dark else R.drawable.bg_widget_card
            )
            val chipBg = if (isDark) R.drawable.bg_widget_btn_dark else R.drawable.bg_widget_btn
            val chipTextColor = if (isDark) Color.parseColor("#80CBC4") else Color.parseColor("#004D40")
            val actionBg = if (isDark) R.drawable.bg_widget_action_dark else R.drawable.bg_widget_action
            val actionTextColor = Color.parseColor("#FFFFFF")
            val primaryAccent = if (isDark) Color.parseColor("#4DB6AC") else Color.parseColor("#00796B")
            val textPrimary = if (isDark) Color.parseColor("#E8ECEB") else Color.parseColor("#212121")
            val textSecondary = if (isDark) Color.parseColor("#9AA7A4") else Color.parseColor("#757575")

            views.setTextColor(R.id.widget_tv_title, primaryAccent)
            views.setTextColor(R.id.widget_tv_label, textSecondary)
            views.setTextColor(R.id.widget_tv_balance, textPrimary)
            views.setTextViewText(R.id.widget_tv_label, localized.getString(R.string.total_balance))
            views.setTextViewText(
                R.id.widget_tv_quick_input_hint,
                localized.getString(R.string.widget_quick_input_hint)
            )
            views.setTextColor(R.id.widget_tv_quick_input_hint, textSecondary)
            views.setInt(
                R.id.widget_quick_input_bar,
                "setBackgroundResource",
                if (isDark) R.drawable.bg_widget_input_dark else R.drawable.bg_widget_input
            )
            views.setInt(
                R.id.widget_tv_expense,
                "setBackgroundResource",
                if (isDark) R.drawable.bg_widget_badge_dark else R.drawable.bg_widget_badge
            )
            views.setTextColor(
                R.id.widget_tv_expense,
                if (isDark) Color.parseColor("#FF8A80") else Color.parseColor("#D32F2F")
            )

            views.setTextViewText(
                R.id.widget_btn_toggle_period,
                localized.getString(
                    if (periodMode == WidgetPeriodMode.MONTH) R.string.widget_period_month
                    else R.string.widget_period_today
                )
            )
            views.setInt(R.id.widget_btn_toggle_period, "setBackgroundResource", chipBg)
            views.setTextColor(R.id.widget_btn_toggle_period, chipTextColor)

            views.setTextViewText(R.id.widget_btn_quick_add, localized.getString(R.string.widget_quick_add))
            views.setInt(R.id.widget_btn_quick_add, "setBackgroundResource", chipBg)
            views.setTextColor(R.id.widget_btn_quick_add, chipTextColor)

            views.setTextViewText(R.id.widget_btn_scan_bill, localized.getString(R.string.widget_scan_bill))
            views.setInt(R.id.widget_btn_scan_bill, "setBackgroundResource", actionBg)
            views.setTextColor(R.id.widget_btn_scan_bill, actionTextColor)

            views.setTextViewText(R.id.widget_btn_voice_add, localized.getString(R.string.widget_voice_add))
            views.setInt(R.id.widget_btn_voice_add, "setBackgroundResource", actionBg)
            views.setTextColor(R.id.widget_btn_voice_add, actionTextColor)

            views.setImageViewResource(
                R.id.widget_btn_toggle_privacy,
                if (hideBalance) R.drawable.ic_widget_eye_off else R.drawable.ic_widget_eye
            )

            // Presets
            val presets = WidgetHelpers.presetsFor(lang, currency)
            val chipIds = listOf(R.id.widget_chip_1, R.id.widget_chip_2, R.id.widget_chip_3)
            chipIds.forEachIndexed { idx, chipId ->
                val preset = presets.getOrNull(idx)
                if (preset != null) {
                    views.setTextViewText(chipId, preset.label)
                    views.setInt(chipId, "setBackgroundResource", chipBg)
                    views.setTextColor(chipId, chipTextColor)
                    views.setOnClickPendingIntent(
                        chipId,
                        widgetBroadcastPendingIntent(
                            context = context,
                            requestCode = 200 + idx,
                            action = ACTION_QUICK_PRESET,
                            presetIndex = idx
                        )
                    )
                }
            }

            // Inline feedback banner (active for 2 minutes after quick entry or undo)
            val feedbackText = widgetState.getString(KEY_LAST_FEEDBACK_TEXT, null)
            val feedbackTs = widgetState.getLong(KEY_LAST_FEEDBACK_TS, 0L)
            val lastTxId = widgetState.getString(KEY_LAST_ADDED_TX_ID, null)
            if (!feedbackText.isNullOrBlank() && WidgetHelpers.isFeedbackActive(feedbackTs)) {
                views.setViewVisibility(R.id.widget_banner_feedback, View.VISIBLE)
                views.setInt(
                    R.id.widget_banner_feedback,
                    "setBackgroundResource",
                    if (isDark) R.drawable.bg_widget_feedback_dark else R.drawable.bg_widget_feedback
                )
                views.setTextViewText(R.id.widget_tv_feedback, feedbackText)
                views.setTextColor(
                    R.id.widget_tv_feedback,
                    if (isDark) Color.parseColor("#A5D6A7") else Color.parseColor("#1B5E20")
                )
                views.setViewVisibility(
                    R.id.widget_btn_undo,
                    if (!lastTxId.isNullOrBlank()) View.VISIBLE else View.GONE
                )
                views.setTextViewText(R.id.widget_btn_undo, localized.getString(R.string.widget_undo))
                views.setTextColor(R.id.widget_btn_undo, primaryAccent)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_undo,
                    widgetBroadcastPendingIntent(context, 210, ACTION_UNDO_LAST)
                )
            } else {
                views.setViewVisibility(R.id.widget_banner_feedback, View.GONE)
            }

            // Card tap -> Open Dashboard
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    100,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // Direct in-widget toggles
            views.setOnClickPendingIntent(
                R.id.widget_btn_refresh,
                widgetBroadcastPendingIntent(context, 101, ACTION_REFRESH_WIDGET)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_toggle_privacy,
                widgetBroadcastPendingIntent(context, 104, ACTION_TOGGLE_PRIVACY)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_toggle_period,
                widgetBroadcastPendingIntent(context, 105, ACTION_TOGGLE_PERIOD)
            )

            // Quick-Type Input Pill -> Floating translucent overlay (Smart tab)
            val quickTypeIntent = Intent(context, WidgetQuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(EXTRA_START_MODE, MODE_SMART)
            }
            views.setOnClickPendingIntent(
                R.id.widget_quick_input_bar,
                PendingIntent.getActivity(
                    context,
                    106,
                    quickTypeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // "+ Thêm" button inside input bar -> Floating overlay (Manual Amount & Category tab)
            val quickManualIntent = Intent(context, WidgetQuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(EXTRA_START_MODE, MODE_MANUAL)
            }
            views.setOnClickPendingIntent(
                R.id.widget_btn_quick_add,
                PendingIntent.getActivity(
                    context,
                    102,
                    quickManualIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // Bill photo scan shortcut -> opens Receipt scanner in app
            val scanBillIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NAVIGATE_TO, NAV_SCAN_RECEIPT)
            }
            views.setOnClickPendingIntent(
                R.id.widget_btn_scan_bill,
                PendingIntent.getActivity(
                    context,
                    107,
                    scanBillIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // Voice add shortcut -> opens Voice transaction sheet in app
            val voiceAddIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NAVIGATE_TO, NAV_VOICE_ADD)
            }
            views.setOnClickPendingIntent(
                R.id.widget_btn_voice_add,
                PendingIntent.getActivity(
                    context,
                    108,
                    voiceAddIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // AI Chat shortcut
            val chatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NAVIGATE_TO, NAV_CHAT)
            }
            views.setOnClickPendingIntent(
                R.id.widget_btn_chat,
                PendingIntent.getActivity(
                    context,
                    103,
                    chatIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            return views
        }

        private suspend fun refreshWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            for (appWidgetId in appWidgetIds) {
                val views = buildRemoteViews(context)
                populateWidgetData(context, views)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        suspend fun populateWidgetData(context: Context, views: RemoteViews) {
            try {
                val localized = localizedContext(context)
                val userId = currentUserId()
                val sharedPrefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                val lang = sharedPrefs.getString("app_language", "vi") ?: "vi"
                val currencyCode = sharedPrefs.getString(
                    "selected_currency",
                    if (lang == "vi") "VND" else "USD"
                ) ?: "VND"

                if (userId.isNullOrBlank()) {
                    views.setTextViewText(R.id.widget_tv_balance, "--")
                    views.setTextViewText(
                        R.id.widget_tv_expense,
                        localized.getString(R.string.widget_login_required)
                    )
                    return
                }

                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    WidgetEntryPoint::class.java
                )
                val transactions = withTimeoutOrNull(3_000L) {
                    entryPoint.getAllTransactionsUseCase()().first()
                } ?: emptyList()

                val metrics = WidgetHelpers.computeMetrics(transactions)
                val widgetState = widgetPrefs(context)
                val hideBalance = widgetState.getBoolean(KEY_HIDE_BALANCE, false)
                val periodMode = WidgetPeriodMode.fromKey(widgetState.getString(KEY_PERIOD_MODE, null))

                views.setTextViewText(
                    R.id.widget_tv_balance,
                    WidgetHelpers.formatBalance(metrics.balance, currencyCode, hideBalance)
                )

                val expenseStr = if (periodMode == WidgetPeriodMode.TODAY) {
                    val formatted = if (hideBalance) "••••" else metrics.todayExpense.toCurrencyString(currencyCode)
                    localized.getString(R.string.widget_today_expense, formatted)
                } else {
                    val formatted = if (hideBalance) "••••" else metrics.monthlyExpense.toCurrencyString(currencyCode)
                    localized.getString(R.string.widget_monthly_expense, formatted)
                }
                views.setTextViewText(R.id.widget_tv_expense, expenseStr)
            } catch (_: Exception) {
                views.setTextViewText(R.id.widget_tv_balance, "--")
            }
        }
    }
}
