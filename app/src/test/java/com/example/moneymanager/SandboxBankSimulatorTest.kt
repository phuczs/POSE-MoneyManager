package com.example.moneymanager

import com.example.moneymanager.data.sandbox.BankSmsTemplates
import com.example.moneymanager.data.sandbox.SandboxBankSimulator
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.parser.BankAlertParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class SandboxBankSimulatorTest {

    private lateinit var parser: BankAlertParser
    private lateinit var simulator: SandboxBankSimulator

    @Before
    fun setUp() {
        parser = BankAlertParser()
        simulator = SandboxBankSimulator(parser)
    }

    @Test
    fun generatedSms_roundTripsThroughParserForAllBankPresets() {
        for (preset in BankSmsTemplates.presets) {
            val account = BankAccount(
                id = "id-${preset.code}",
                bankCode = preset.code,
                bankName = preset.name,
                accountNumberMasked = "****4321",
                last4Digits = "4321",
                currentBalance = 10_000_000.0
            )

            val debitSms = simulator.generateFormattedSms(
                account = account,
                amount = 250_000.0,
                isCredit = false,
                description = "Thanh toan cafe"
            )
            val parsedDebit = parser.parse(debitSms.body, debitSms.sender)
            assertNotNull("Failed to parse debit SMS for ${preset.code}: ${debitSms.body}", parsedDebit)
            assertEquals(BalanceChangeType.DEBIT, parsedDebit!!.changeType)
            assertEquals(250_000.0, parsedDebit.amount, 0.01)
            assertEquals(9_750_000.0, parsedDebit.newBalance!!, 0.01)
            assertEquals("4321", parsedDebit.accountHint)

            val creditSms = simulator.generateFormattedSms(
                account = account,
                amount = 1_500_000.0,
                isCredit = true,
                description = "Nhan chuyen khoan"
            )
            val parsedCredit = parser.parse(creditSms.body, creditSms.sender)
            assertNotNull("Failed to parse credit SMS for ${preset.code}: ${creditSms.body}", parsedCredit)
            assertEquals(BalanceChangeType.CREDIT, parsedCredit!!.changeType)
            assertEquals(1_500_000.0, parsedCredit.amount, 0.01)
            assertEquals(11_500_000.0, parsedCredit.newBalance!!, 0.01)
        }
    }

    @Test
    fun generateHistoricalTimeline_endsExactlyAtAccountBalance() {
        val account = BankAccount(
            id = "acc-demo",
            userId = "u1",
            bankCode = "VCB",
            bankName = "Vietcombank",
            accountNumberMasked = "****1234",
            last4Digits = "1234",
            currentBalance = 18_500_000.0
        )

        val timeline = simulator.generateHistoricalTimeline(account, count = 6)

        assertEquals(6, timeline.size)
        assertEquals(account.currentBalance, timeline.last().newBalance, 0.01)
    }
}
