package com.example.moneymanager

import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.parser.BankAlertParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BankAlertParserPushTest {

    private lateinit var parser: BankAlertParser

    @Before
    fun setUp() {
        parser = BankAlertParser()
    }

    @Test
    fun parse_vcbDigibankPushNotification_extractsAllFields() {
        val msg = "VCB Digibank\nTài khoản 1029xxxx1234 vừa trừ 150,000 VND lúc 30/11 10:15. Số dư hiện tại 14,500,000 VND. Nội dung: Highlands Coffee"

        val parsed = parser.parse(msg, senderHint = "VCB Digibank")

        assertNotNull(parsed)
        assertEquals("VCB", parsed!!.bankCode)
        assertEquals("1234", parsed.accountHint)
        assertEquals(BalanceChangeType.DEBIT, parsed.changeType)
        assertEquals(150_000.0, parsed.amount, 0.01)
        assertEquals(14_500_000.0, parsed.newBalance!!, 0.01)
        assertEquals("Highlands Coffee", parsed.description)
        assertEquals("HIGHLANDS", parsed.counterparty)
    }

    @Test
    fun parse_techcombankPushCredit_extractsPlusAndBalance() {
        val msg = "Techcombank Mobile\nTài khoản của bạn vừa nhận +500,000 VND từ NGUYEN VAN B. Số dư: 12,000,000 VND"

        val parsed = parser.parse(msg, senderHint = "Techcombank Mobile")

        assertNotNull(parsed)
        assertEquals("TCB", parsed!!.bankCode)
        assertEquals(BalanceChangeType.CREDIT, parsed.changeType)
        assertEquals(500_000.0, parsed.amount, 0.01)
        assertEquals(12_000_000.0, parsed.newBalance!!, 0.01)
        assertEquals("NGUYEN VAN B", parsed.description)
    }

    @Test
    fun parse_mbBankPushWithoutBalance_extractsDebitDelta() {
        val msg = "Biến động số dư\nTài khoản 9012 của Quý khách vừa giảm 85,000 VND. Nội dung: GrabCar Q1"

        val parsed = parser.parse(msg, senderHint = "MB Bank")

        assertNotNull(parsed)
        assertEquals("MB", parsed!!.bankCode)
        assertEquals("9012", parsed.accountHint)
        assertEquals(BalanceChangeType.DEBIT, parsed.changeType)
        assertEquals(85_000.0, parsed.amount, 0.01)
        assertNull(parsed.newBalance)
        assertEquals("GrabCar Q1", parsed.description)
    }

    @Test
    fun parse_momoPushPayment_extractsWalletBalanceAndMerchant() {
        val msg = "Thanh toán thành công\nBạn đã thanh toán 45.000đ cho Highlands Coffee. Số dư ví: 1.250.000đ"

        val parsed = parser.parse(msg, senderHint = "MoMo")

        assertNotNull(parsed)
        assertEquals("MOMO", parsed!!.bankCode)
        assertEquals(BalanceChangeType.DEBIT, parsed.changeType)
        assertEquals(45_000.0, parsed.amount, 0.01)
        assertEquals(1_250_000.0, parsed.newBalance!!, 0.01)
        assertEquals("Highlands Coffee", parsed.description)
    }

    @Test
    fun parse_vietcombankPromoOrOtpNotification_returnsNull() {
        assertNull(parser.parse("VCB Digibank\nƯu đãi hoàn tiền 10% khi thanh toán QR tại cửa hàng đối tác!", senderHint = "VCB Digibank"))
        assertNull(parser.parse("VCB Digibank\nMã xác thực OTP của Quý khách là 456789.", senderHint = "VCB Digibank"))
    }
}
