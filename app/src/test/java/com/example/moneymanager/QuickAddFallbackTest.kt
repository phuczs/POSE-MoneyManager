package com.example.moneymanager

import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.util.PromptUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class QuickAddFallbackTest {

    private lateinit var mockCategories: List<Category>

    @Before
    fun setup() {
        mockCategories = listOf(
            Category(id = "1", name = "Food & Drinks", type = "expense"),
            Category(id = "2", name = "Transportation", type = "expense"),
            Category(id = "3", name = "Shopping", type = "expense"),
            Category(id = "4", name = "Bills & Utilities", type = "expense"),
            Category(id = "5", name = "Groceries", type = "expense"),
            Category(id = "6", name = "Salary", type = "income"),
            Category(id = "7", name = "Bonus", type = "income"),
            Category(id = "8", name = "General", type = "expense")
        )
    }

    @Test
    fun parseQuickAddFallback_standardThousandK() {
        val tx = PromptUtils.parseQuickAddFallback("Ăn trưa 35k", mockCategories)
        assertNotNull(tx)
        assertEquals(35000.0, tx!!.amount, 0.001)
        assertEquals("expense", tx.type)
        assertEquals("Food & Drinks", tx.category)
        assertEquals("Ăn trưa", tx.description)
    }

    @Test
    fun parseQuickAddFallback_decimalK() {
        val tx = PromptUtils.parseQuickAddFallback("Cafe sáng 20.5k", mockCategories)
        assertNotNull(tx)
        assertEquals(20500.0, tx!!.amount, 0.001)
        assertEquals("expense", tx.type)
        assertEquals("Food & Drinks", tx.category)
        assertEquals("Cafe sáng", tx.description)
    }

    @Test
    fun parseQuickAddFallback_millionsTr() {
        val tx = PromptUtils.parseQuickAddFallback("Nhận lương 15tr", mockCategories)
        assertNotNull(tx)
        assertEquals(15000000.0, tx!!.amount, 0.001)
        assertEquals("income", tx.type)
        assertEquals("Salary", tx.category)
    }

    @Test
    fun parseQuickAddFallback_slangCuAndLit() {
        val rentTx = PromptUtils.parseQuickAddFallback("Tiền nhà 2 củ", mockCategories)
        assertNotNull(rentTx)
        assertEquals(2000000.0, rentTx!!.amount, 0.001)
        assertEquals("Bills & Utilities", rentTx.category)

        val gasTx = PromptUtils.parseQuickAddFallback("Đổ xăng 1 lít", mockCategories)
        assertNotNull(gasTx)
        assertEquals(100000.0, gasTx!!.amount, 0.001)
        assertEquals("Transportation", gasTx.category)
    }

    @Test
    fun parseQuickAddFallback_rawLargeAmount() {
        val tx = PromptUtils.parseQuickAddFallback("Đi chợ 250000", mockCategories)
        assertNotNull(tx)
        assertEquals(250000.0, tx!!.amount, 0.001)
        assertEquals("Groceries", tx.category)
    }

    @Test
    fun parseQuickAddFallback_invalidOrNoNumbersReturnsNull() {
        assertNull(PromptUtils.parseQuickAddFallback("", mockCategories))
        assertNull(PromptUtils.parseQuickAddFallback("   ", mockCategories))
        assertNull(PromptUtils.parseQuickAddFallback("Xin chào hôm nay đẹp trời", mockCategories))
    }
}
