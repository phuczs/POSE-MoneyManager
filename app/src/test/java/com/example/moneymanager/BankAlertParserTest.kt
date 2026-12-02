package com.example.moneymanager

import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.parser.BankAlertParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BankAlertParserTest {

    private lateinit var parser: BankAlertParser

    @Before
    fun setUp() {
        parser = BankAlertParser()
    }

    @Test
    fun parse_vietcombankDebitSms_extractsAllFields() {
        val sms = "SD TK 1029xxxx1234 GD: -350,000VND luc 10:15 30/11/2026. SD:14,650,000VND. Ref FT26334991. ND: Thanh toan don hang SHOPEE"

        val parsed = parser.parse(sms)

        assertNotNull(parsed)
        assertEquals("VCB", parsed!!.bankCode)
        assertEquals("Vietcombank", parsed.bankName)
        assertEquals("1234", parsed.accountHint)
        assertEquals(BalanceChangeType.DEBIT, parsed.changeType)
        assertEquals(350_000.0, parsed.amount, 0.01)
        assertEquals(14_650_000.0, parsed.newBalance!!, 0.01)
        assertEquals("FT26334991", parsed.referenceCode)
        assertEquals("Thanh toan don hang SHOPEE", parsed.description)
        assertEquals("SHOPEE", parsed.counterparty)
    }

    @Test
    fun parse_techcombankCreditSms_extractsCreditAndBalance() {
        val sms = "Techcombank TK ****5678 Ghi co 15,000,000 VND luc 09:00 30/11/2026. So du 23,500,000 VND. Ref FT998811. ND: Luong thang 11"

        val parsed = parser.parse(sms)

        assertNotNull(parsed)
        assertEquals("TCB", parsed!!.bankCode)
        assertEquals(BalanceChangeType.CREDIT, parsed.changeType)
        assertEquals(15_000_000.0, parsed.amount, 0.01)
        assertEquals(23_500_000.0, parsed.newBalance!!, 0.01)
        assertEquals("5678", parsed.accountHint)
        assertEquals("Luong thang 11", parsed.description)
    }

    @Test
    fun parse_dotSeparatedVndAmounts_normalizesCorrectly() {
        val sms = "BIDV GD TK ****6789: -1.250.000VND. SD: 5.300.000VND. ND: Thanh toan hoa don dien EVN"

        val parsed = parser.parse(sms)

        assertNotNull(parsed)
        assertEquals("BIDV", parsed!!.bankCode)
        assertEquals(BalanceChangeType.DEBIT, parsed.changeType)
        assertEquals(1_250_000.0, parsed.amount, 0.01)
        assertEquals(5_300_000.0, parsed.newBalance!!, 0.01)
        assertEquals("EVN", parsed.counterparty)
    }

    @Test
    fun parse_smsWithoutBalanceField_returnsNullNewBalanceButValidDelta() {
        val sms = "MBBank TK ****9012 -85,000VND. CT: GrabCar Q1 - Q7"

        val parsed = parser.parse(sms)

        assertNotNull(parsed)
        assertEquals("MB", parsed!!.bankCode)
        assertEquals(85_000.0, parsed.amount, 0.01)
        assertNull(parsed.newBalance)
        assertEquals("GRAB", parsed.counterparty)
    }

    @Test
    fun parse_otpMessage_returnsNull() {
        val sms = "Vietcombank: Ma OTP giao dich cua quy khach la 849201. Khong chia se ma voi bat ky ai."

        val parsed = parser.parse(sms)

        assertNull(parsed)
    }

    @Test
    fun parse_malformedText_returnsNull() {
        assertNull(parser.parse("Xin chao quy khach, chuc mung sinh nhat!"))
        assertNull(parser.parse("   "))
    }
}
