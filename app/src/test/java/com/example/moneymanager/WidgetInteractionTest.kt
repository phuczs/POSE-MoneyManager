package com.example.moneymanager

import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.repository.AiServiceRepository
import com.example.moneymanager.domain.repository.CategoryRepository
import com.example.moneymanager.domain.repository.TransactionRepository
import com.example.moneymanager.domain.usecase.category.GetAllCategoriesUseCase
import com.example.moneymanager.domain.usecase.transaction.AddTransactionUseCase
import com.example.moneymanager.domain.usecase.transaction.QuickAddTransactionUseCase
import com.example.moneymanager.ui.viewmodel.WidgetQuickAddViewModel
import com.example.moneymanager.widget.WidgetHelpers
import com.example.moneymanager.widget.WidgetPeriodMode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WidgetInteractionTest {

    @Test
    fun `presetsFor adapts to VND and USD currencies`() {
        val vndPresets = WidgetHelpers.presetsFor("vi", "VND")
        assertEquals(3, vndPresets.size)
        assertEquals(25_000.0, vndPresets[0].amount, 0.01)
        assertTrue(vndPresets[0].label.contains("25k"))

        val usdPresets = WidgetHelpers.presetsFor("en", "USD")
        assertEquals(3, usdPresets.size)
        assertEquals(5.0, usdPresets[0].amount, 0.01)
        assertTrue(usdPresets[0].label.contains("$5"))
    }

    @Test
    fun `computeMetrics accurately separates balance monthly and today expenses`() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 7)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
        }
        val todayMs = cal.timeInMillis
        val sameMonthEarlierMs = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -3) }.timeInMillis
        val prevMonthMs = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }.timeInMillis

        val txs = listOf(
            Transaction(id = "1", amount = 10_000_000.0, type = "income", category = "Lương", date = todayMs, month = 12, year = 2026),
            Transaction(id = "2", amount = 50_000.0, type = "expense", category = "Ăn uống", date = todayMs, month = 12, year = 2026),
            Transaction(id = "3", amount = 200_000.0, type = "expense", category = "Mua sắm", date = sameMonthEarlierMs, month = 12, year = 2026),
            Transaction(id = "4", amount = 1_000_000.0, type = "expense", category = "Nhà", date = prevMonthMs, month = 11, year = 2026)
        )

        val metrics = WidgetHelpers.computeMetrics(txs, nowMillis = todayMs)
        assertEquals(8_750_000.0, metrics.balance, 0.01)
        assertEquals(250_000.0, metrics.monthlyExpense, 0.01)
        assertEquals(50_000.0, metrics.todayExpense, 0.01)
    }

    @Test
    fun `privacy masking period toggle and feedback TTL work as expected`() {
        assertEquals("••••••", WidgetHelpers.formatBalance(500_000.0, "VND", hideBalance = true))
        assertFalse(WidgetHelpers.formatBalance(500_000.0, "VND", hideBalance = false).contains("•"))

        assertEquals(WidgetPeriodMode.TODAY, WidgetPeriodMode.MONTH.toggled())
        assertEquals(WidgetPeriodMode.MONTH, WidgetPeriodMode.TODAY.toggled())

        val now = 1_000_000L
        assertTrue(WidgetHelpers.isFeedbackActive(now - 30_000L, nowMs = now))
        assertFalse(WidgetHelpers.isFeedbackActive(now - 300_000L, nowMs = now))
    }

    @Test
    fun `parseFlexibleAmount supports shorthand units and plain numbers`() {
        assertEquals(45_000.0, WidgetQuickAddViewModel.parseFlexibleAmount("45k")!!, 0.01)
        assertEquals(1_500_000.0, WidgetQuickAddViewModel.parseFlexibleAmount("1.5tr")!!, 0.01)
        assertEquals(12.5, WidgetQuickAddViewModel.parseFlexibleAmount("12,5")!!, 0.01)
        assertEquals(250_000.0, WidgetQuickAddViewModel.parseFlexibleAmount("250000")!!, 0.01)
        assertNull(WidgetQuickAddViewModel.parseFlexibleAmount("abc"))
        assertNull(WidgetQuickAddViewModel.parseFlexibleAmount("   "))
    }

    @Test
    fun `quickAddTransactionUseCase falls back cleanly and saves preset with matched category`() = runTest {
        val savedTransactions = mutableListOf<Transaction>()
        val txRepo = mockk<TransactionRepository>(relaxed = true)
        coEvery { txRepo.addTransaction(any()) } answers {
            val tx = firstArg<Transaction>().copy(id = "tx_${savedTransactions.size + 1}")
            savedTransactions.add(tx)
            Result.success(tx)
        }

        val catRepo = mockk<CategoryRepository>()
        every { catRepo.getAllCategories() } returns flowOf(
            listOf(
                Category(id = "c1", name = "Ăn uống", type = "expense"),
                Category(id = "c2", name = "Di chuyển", type = "expense"),
                Category(id = "c3", name = "Lương", type = "income")
            )
        )

        val aiRepo = mockk<AiServiceRepository>()
        coEvery { aiRepo.queryAi(any(), any()) } returns Result.failure(RuntimeException("Offline"))

        val useCase = QuickAddTransactionUseCase(
            addTransactionUseCase = AddTransactionUseCase(txRepo),
            getAllCategoriesUseCase = GetAllCategoriesUseCase(catRepo),
            aiServiceRepository = aiRepo
        )

        val nlResult = useCase.addNaturalLanguage("Ăn trưa 45k", preferAi = true)
        assertTrue(nlResult.isSuccess)
        val nlTx = nlResult.getOrThrow()
        assertEquals(45_000.0, nlTx.amount, 0.01)
        assertEquals("expense", nlTx.type)
        assertNotNull(nlTx.id)

        val presetResult = useCase.addPreset(
            amount = 50_000.0,
            description = "Đổ xăng",
            categoryKeywords = listOf("xe", "di chuyển", "xăng")
        )
        assertTrue(presetResult.isSuccess)
        assertEquals("Di chuyển", presetResult.getOrThrow().category)

        val invalidResult = useCase.addNaturalLanguage("   ", preferAi = false)
        assertTrue(invalidResult.isFailure)
    }
}
