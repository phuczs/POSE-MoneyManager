package com.example.moneymanager

import android.content.Context
import android.util.Log
import com.example.moneymanager.data.repository.AndroidExportRepositoryImpl
import com.example.moneymanager.domain.model.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExportTransactionsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setup() {
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0
    }

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
    }

    @Test
    fun exportToCsv_writesValidUtf8BomAndEscapedRowsToCacheExports() = runTest {
        val mockContext = mockk<Context>(relaxed = true)
        every { mockContext.cacheDir } returns tempFolder.root

        val repo = AndroidExportRepositoryImpl(mockContext)
        val transactions = listOf(
            Transaction(
                id = "tx1",
                amount = 50000.0,
                type = "expense",
                category = "Food & Drinks",
                description = "Ăn trưa \"cơm tấm\"\nngon",
                date = 1732590000000L,
                month = 11,
                year = 2024
            ),
            Transaction(
                id = "tx2",
                amount = 15000000.0,
                type = "income",
                category = "Salary",
                description = "Lương tháng 11",
                date = 1732593600000L,
                month = 11,
                year = 2024
            )
        )

        val result = repo.exportToCsv(transactions, "test_report")
        assertTrue(result.isSuccess)

        val file = result.getOrThrow()
        assertTrue(file.exists())
        assertEquals("test_report.csv", file.name)
        assertTrue(file.parentFile?.name == "exports")

        val content = file.readText(Charsets.UTF_8)
        assertTrue(content.startsWith("\uFEFFID,Date,Type,Category,Amount,Description\n"))
        assertTrue(content.contains("\"Food & Drinks\""))
        assertTrue(content.contains("\"Ăn trưa \"\"cơm tấm\"\" ngon\""))
        assertTrue(content.contains("15000000"))
    }
}
