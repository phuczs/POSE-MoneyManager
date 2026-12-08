package com.example.moneymanager

import android.content.Context
import com.example.moneymanager.domain.model.AppNotification
import com.example.moneymanager.domain.model.AppNotificationType
import com.example.moneymanager.domain.repository.NotificationRepository
import com.example.moneymanager.ui.navigation.Screen
import com.example.moneymanager.util.NotificationHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BankNotificationUpdateAlertTest {

    @Test
    fun `buildBankNavTarget chooses direct transaction edit for auto-recorded alerts and confirm dialog for pending alerts`() {
        val autoTarget = NotificationHelper.buildBankNavTarget(
            bankAccountId = "bank_1",
            changeId = "chg_1",
            transactionId = "tx_99"
        )
        assertEquals("edit_transaction:tx_99", autoTarget)

        val pendingTarget = NotificationHelper.buildBankNavTarget(
            bankAccountId = "bank_1",
            changeId = "chg_2",
            transactionId = null
        )
        assertEquals("bank_confirm:bank_1|chg_2", pendingTarget)

        val fallbackTarget = NotificationHelper.buildBankNavTarget(
            bankAccountId = "bank_1",
            changeId = "",
            transactionId = null
        )
        assertEquals("bank_detail:bank_1", fallbackTarget)
    }

    @Test
    fun `screen BankDetail createRoute encodes optional confirmChangeId cleanly`() {
        assertEquals(
            "bank_detail_screen/bank_1",
            Screen.BankDetail.createRoute("bank_1")
        )
        assertEquals(
            "bank_detail_screen/bank_1?confirmChangeId=chg_42",
            Screen.BankDetail.createRoute("bank_1", "chg_42")
        )
    }

    @Test
    fun `showBankBalanceAlert emits live event and persists update-transaction deep link`() = runTest {
        val mockContext = mockk<Context>(relaxed = true)
        val notificationRepo = mockk<NotificationRepository>(relaxed = true)
        val savedSlot = slot<AppNotification>()
        coEvery { notificationRepo.saveNotification(capture(savedSlot)) } returns Unit

        val helper = NotificationHelper(mockContext, notificationRepo)

        val deferredEvent = async { NotificationHelper.liveBankAlertEvents.first() }
        kotlinx.coroutines.yield()

        helper.showBankBalanceAlert(
            bankAccountId = "bank_vcb",
            bankLabel = "VCB",
            accountMasked = "••1234",
            amountFormatted = "45.000 ₫",
            isCredit = false,
            autoRecorded = false,
            categoryName = "Ăn uống",
            description = "Highlands Coffee",
            languageCode = "vi",
            changeId = "chg_100",
            transactionId = null
        )

        val event = deferredEvent.await()
        assertEquals("VCB ••1234: -45.000 ₫", event.title)
        assertEquals("bank_confirm:bank_vcb|chg_100", event.navTarget)
        assertFalse(event.autoRecorded)
        assertTrue(event.message.contains("Ăn uống"))

        advanceUntilIdle()
        // Wait briefly for NotificationHelper internal IO scope persistNotification if needed
        Thread.sleep(50)
        coVerify(atLeast = 1) { notificationRepo.saveNotification(any()) }
        if (savedSlot.isCaptured) {
            assertEquals(AppNotificationType.BANK_BALANCE, savedSlot.captured.type)
            assertEquals("bank_confirm:bank_vcb|chg_100", savedSlot.captured.navTarget)
        }
    }
}
