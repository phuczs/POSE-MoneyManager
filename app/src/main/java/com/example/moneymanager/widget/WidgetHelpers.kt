package com.example.moneymanager.widget

import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.util.toCurrencyString
import java.util.Calendar

data class WidgetPreset(
    val index: Int,
    val label: String,
    val amount: Double,
    val description: String,
    val categoryKeywords: List<String>,
    val type: String = "expense"
)

enum class WidgetPeriodMode(val storageKey: String) {
    MONTH("month"),
    TODAY("today");

    fun toggled(): WidgetPeriodMode = if (this == MONTH) TODAY else MONTH

    companion object {
        fun fromKey(raw: String?): WidgetPeriodMode =
            if (raw == TODAY.storageKey) TODAY else MONTH
    }
}

data class WidgetSummaryMetrics(
    val balance: Double,
    val monthlyExpense: Double,
    val todayExpense: Double
)

object WidgetHelpers {

    private const val FEEDBACK_TTL_MS = 120_000L

    fun presetsFor(languageCode: String, currencyCode: String): List<WidgetPreset> {
        val isVi = languageCode.equals("vi", ignoreCase = true)
        return if (currencyCode.equals("VND", ignoreCase = true)) {
            listOf(
                WidgetPreset(
                    index = 0,
                    label = "☕ Cafe 25k",
                    amount = 25_000.0,
                    description = "Cafe",
                    categoryKeywords = listOf("ăn", "uống", "food", "drink", "cafe", "coffee")
                ),
                WidgetPreset(
                    index = 1,
                    label = if (isVi) "🍜 Ăn 45k" else "🍜 Meal 45k",
                    amount = 45_000.0,
                    description = if (isVi) "Ăn uống" else "Meal",
                    categoryKeywords = listOf("ăn", "food", "meal", "lunch")
                ),
                WidgetPreset(
                    index = 2,
                    label = if (isVi) "⛽ Xăng 50k" else "⛽ Fuel 50k",
                    amount = 50_000.0,
                    description = if (isVi) "Đổ xăng" else "Fuel",
                    categoryKeywords = listOf("xe", "di chuyển", "transport", "fuel", "xăng")
                )
            )
        } else {
            val symbol = if (currencyCode.equals("EUR", ignoreCase = true)) "€" else "$"
            listOf(
                WidgetPreset(
                    index = 0,
                    label = if (isVi) "☕ Cafe ${symbol}5" else "☕ Coffee ${symbol}5",
                    amount = 5.0,
                    description = if (isVi) "Cafe" else "Coffee",
                    categoryKeywords = listOf("food", "drink", "cafe", "coffee", "ăn")
                ),
                WidgetPreset(
                    index = 1,
                    label = if (isVi) "🍜 Ăn ${symbol}12" else "🍜 Lunch ${symbol}12",
                    amount = 12.0,
                    description = if (isVi) "Ăn uống" else "Lunch",
                    categoryKeywords = listOf("food", "meal", "lunch", "ăn")
                ),
                WidgetPreset(
                    index = 2,
                    label = if (isVi) "🚗 Xe ${symbol}10" else "🚗 Ride ${symbol}10",
                    amount = 10.0,
                    description = if (isVi) "Di chuyển" else "Ride",
                    categoryKeywords = listOf("transport", "xe", "di chuyển")
                )
            )
        }
    }

    fun computeMetrics(
        transactions: List<Transaction>,
        nowMillis: Long = System.currentTimeMillis()
    ): WidgetSummaryMetrics {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curYear = cal.get(Calendar.YEAR)
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curDay = cal.get(Calendar.DAY_OF_YEAR)

        var income = 0.0
        var expense = 0.0
        var monthlyExpense = 0.0
        var todayExpense = 0.0

        val txCal = Calendar.getInstance()
        for (tx in transactions) {
            val isIncome = tx.type.equals("income", ignoreCase = true)
            val isExpense = tx.type.equals("expense", ignoreCase = true)
            if (isIncome) income += tx.amount
            if (isExpense) expense += tx.amount

            if (isExpense) {
                txCal.timeInMillis = tx.date
                val txYear = if (tx.year != 0) tx.year else txCal.get(Calendar.YEAR)
                val txMonth = if (tx.month != 0) tx.month else txCal.get(Calendar.MONTH) + 1
                if (txYear == curYear && txMonth == curMonth) {
                    monthlyExpense += tx.amount
                }
                if (txCal.get(Calendar.YEAR) == curYear && txCal.get(Calendar.DAY_OF_YEAR) == curDay) {
                    todayExpense += tx.amount
                }
            }
        }

        return WidgetSummaryMetrics(
            balance = income - expense,
            monthlyExpense = monthlyExpense,
            todayExpense = todayExpense
        )
    }

    fun formatBalance(balance: Double, currencyCode: String, hideBalance: Boolean): String {
        return if (hideBalance) "••••••" else balance.toCurrencyString(currencyCode)
    }

    fun isFeedbackActive(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        return timestampMs > 0L && (nowMs - timestampMs) <= FEEDBACK_TTL_MS
    }
}
