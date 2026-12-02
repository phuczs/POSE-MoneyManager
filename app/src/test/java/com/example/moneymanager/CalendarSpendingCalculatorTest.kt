package com.example.moneymanager

import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.util.CalendarSpendingCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarSpendingCalculatorTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun txOn(
        id: String,
        date: LocalDate,
        amount: Double,
        type: String = "expense",
        desc: String = "Item"
    ): Transaction {
        val millis = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        return Transaction(
            id = id,
            userId = "u1",
            amount = amount,
            type = type,
            category = "Food",
            description = desc,
            date = millis,
            month = date.monthValue,
            year = date.year
        )
    }

    @Test
    fun buildMonthData_alignsMondayFirstAndLeapYearDays() {
        // December 2026 starts on Tuesday -> 1 leading empty slot (Monday)
        val dec2026 = CalendarSpendingCalculator.buildMonthData(
            transactions = emptyList(),
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone
        )
        assertEquals(1, dec2026.leadingEmptySlots)
        assertEquals(31, dec2026.days.size)

        // February 2024 (leap year) starts on Thursday -> 3 leading empty slots, 29 days
        val feb2024 = CalendarSpendingCalculator.buildMonthData(
            transactions = emptyList(),
            yearMonth = YearMonth.of(2024, 2),
            zoneId = zone
        )
        assertEquals(3, feb2024.leadingEmptySlots)
        assertEquals(29, feb2024.days.size)
    }

    @Test
    fun buildMonthData_aggregatesDailyTotalsAndIntensityCorrectly() {
        val ym = YearMonth.of(2026, 12)
        val txs = listOf(
            txOn("1", LocalDate.of(2026, 12, 2), 50_000.0, "expense", "Pho"),
            txOn("2", LocalDate.of(2026, 12, 2), 75_000.0, "expense", "Coffee"),
            txOn("3", LocalDate.of(2026, 12, 2), 500_000.0, "income", "Refund"),
            txOn("4", LocalDate.of(2026, 12, 5), 1_000_000.0, "expense", "Groceries"),
            // Different month should be excluded
            txOn("5", LocalDate.of(2026, 11, 30), 9_000_000.0, "expense", "Old")
        )

        val result = CalendarSpendingCalculator.buildMonthData(txs, ym, zone)

        assertEquals(1_125_000.0, result.monthTotalExpense, 0.01)
        assertEquals(500_000.0, result.monthTotalIncome, 0.01)
        assertEquals(2, result.activeSpendingDays)
        assertEquals(562_500.0, result.averageDailyExpense, 0.01)

        val day2 = result.days[1]
        assertEquals(2, day2.dayOfMonth)
        assertEquals(125_000.0, day2.totalExpense, 0.01)
        assertEquals(500_000.0, day2.totalIncome, 0.01)
        assertEquals(3, day2.transactions.size)
        assertEquals(1, day2.intensityLevel) // 125k / 1000k = 12.5% -> level 1

        val day5 = result.days[4]
        assertEquals(4, day5.intensityLevel) // peak day

        val day10 = result.days[9]
        assertEquals(0, day10.intensityLevel)
        assertTrue(day10.transactions.isEmpty())
    }

    @Test
    fun formatCompactAmount_handlesVndAndUsdCompactLabels() {
        assertEquals("", CalendarSpendingCalculator.formatCompactAmount(0.0, "VND", "vi"))
        assertEquals("125k", CalendarSpendingCalculator.formatCompactAmount(125_000.0, "VND", "vi"))
        assertEquals("1.5tr", CalendarSpendingCalculator.formatCompactAmount(1_500_000.0, "VND", "vi"))
        assertEquals("1.5M", CalendarSpendingCalculator.formatCompactAmount(1_500_000.0, "VND", "en"))
        assertEquals("2tr", CalendarSpendingCalculator.formatCompactAmount(2_000_000.0, "VND", "vi"))
        assertEquals("$45", CalendarSpendingCalculator.formatCompactAmount(45.0, "USD", "en"))
        assertEquals("$1.5k", CalendarSpendingCalculator.formatCompactAmount(1_500.0, "USD", "en"))
    }
}
