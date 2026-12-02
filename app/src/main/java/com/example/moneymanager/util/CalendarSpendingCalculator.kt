package com.example.moneymanager.util

import com.example.moneymanager.domain.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

data class DailySpendingSummary(
    val dayOfMonth: Int,
    val date: LocalDate,
    val totalExpense: Double,
    val totalIncome: Double,
    val transactions: List<Transaction>,
    val intensityLevel: Int // 0 = none, 1..4 = low..peak
)

data class CalendarMonthData(
    val yearMonth: YearMonth,
    val leadingEmptySlots: Int, // Monday = 0 .. Sunday = 6
    val days: List<DailySpendingSummary>,
    val monthTotalExpense: Double,
    val monthTotalIncome: Double,
    val activeSpendingDays: Int,
    val averageDailyExpense: Double
)

object CalendarSpendingCalculator {

    fun buildMonthData(
        transactions: List<Transaction>,
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CalendarMonthData {
        val groupedByDay = mutableMapOf<Int, MutableList<Transaction>>()

        for (tx in transactions) {
            val txDate = Instant.ofEpochMilli(tx.date).atZone(zoneId).toLocalDate()
            val txMonth = if (tx.month in 1..12 && tx.year > 0) tx.month else txDate.monthValue
            val txYear = if (tx.month in 1..12 && tx.year > 0) tx.year else txDate.year
            if (txYear == yearMonth.year && txMonth == yearMonth.monthValue) {
                val day = txDate.dayOfMonth.coerceIn(1, yearMonth.lengthOfMonth())
                groupedByDay.getOrPut(day) { mutableListOf() }.add(tx)
            }
        }

        val rawExpenses = (1..yearMonth.lengthOfMonth()).associateWith { day ->
            groupedByDay[day].orEmpty()
                .filter { it.type.equals("expense", ignoreCase = true) }
                .sumOf { it.amount }
        }
        val maxExpense = rawExpenses.values.maxOrNull() ?: 0.0

        val days = (1..yearMonth.lengthOfMonth()).map { day ->
            val date = yearMonth.atDay(day)
            val dayTxs = groupedByDay[day].orEmpty().sortedByDescending { it.date }
            val expense = rawExpenses[day] ?: 0.0
            val income = dayTxs
                .filter { it.type.equals("income", ignoreCase = true) }
                .sumOf { it.amount }
            val level = computeIntensityLevel(expense, maxExpense)
            DailySpendingSummary(
                dayOfMonth = day,
                date = date,
                totalExpense = expense,
                totalIncome = income,
                transactions = dayTxs,
                intensityLevel = level
            )
        }

        val monthTotalExpense = days.sumOf { it.totalExpense }
        val monthTotalIncome = days.sumOf { it.totalIncome }
        val activeSpendingDays = days.count { it.totalExpense > 0.0 }
        val averageDailyExpense = if (activeSpendingDays > 0) monthTotalExpense / activeSpendingDays else 0.0

        // Monday = 1 -> 0 empty slots; Sunday = 7 -> 6 empty slots
        val leadingEmptySlots = yearMonth.atDay(1).dayOfWeek.value - 1

        return CalendarMonthData(
            yearMonth = yearMonth,
            leadingEmptySlots = leadingEmptySlots,
            days = days,
            monthTotalExpense = monthTotalExpense,
            monthTotalIncome = monthTotalIncome,
            activeSpendingDays = activeSpendingDays,
            averageDailyExpense = averageDailyExpense
        )
    }

    internal fun computeIntensityLevel(amount: Double, maxAmount: Double): Int {
        if (amount <= 0.0 || maxAmount <= 0.0) return 0
        val ratio = amount / maxAmount
        return when {
            ratio >= 0.75 -> 4
            ratio >= 0.45 -> 3
            ratio >= 0.20 -> 2
            else -> 1
        }
    }

    fun formatCompactAmount(
        amount: Double,
        currencyCode: String,
        languageCode: String = "vi"
    ): String {
        if (amount <= 0.0) return ""
        return if (currencyCode.equals("VND", ignoreCase = true)) {
            when {
                amount >= 1_000_000.0 -> {
                    val millions = amount / 1_000_000.0
                    val suffix = if (languageCode == "vi") "tr" else "M"
                    val formatted = if ((millions * 10).roundToInt() % 10 == 0) {
                        "${millions.roundToInt()}"
                    } else {
                        String.format(Locale.US, "%.1f", millions)
                    }
                    "$formatted$suffix"
                }
                amount >= 1_000.0 -> {
                    val thousands = amount / 1_000.0
                    if (thousands < 10.0 && (thousands * 10).roundToInt() % 10 != 0) {
                        String.format(Locale.US, "%.1fk", thousands)
                    } else {
                        "${thousands.roundToInt()}k"
                    }
                }
                else -> "${amount.roundToInt()}"
            }
        } else {
            val symbol = if (currencyCode.equals("EUR", ignoreCase = true)) "€" else "$"
            when {
                amount >= 1_000.0 -> String.format(Locale.US, "%s%.1fk", symbol, amount / 1_000.0)
                amount % 1.0 == 0.0 -> "$symbol${amount.roundToInt()}"
                else -> String.format(Locale.US, "%s%.0f", symbol, amount)
            }
        }
    }
}
