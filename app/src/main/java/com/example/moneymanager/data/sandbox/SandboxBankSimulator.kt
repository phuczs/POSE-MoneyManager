package com.example.moneymanager.data.sandbox

import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.parser.BankAlertParser
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

data class SandboxScenario(
    val amount: Double,
    val isCredit: Boolean,
    val description: String,
    val counterparty: String,
    val suggestedCategory: String
)

data class GeneratedSandboxSms(
    val sender: String,
    val body: String,
    val referenceCode: String,
    val expectedNewBalance: Double,
    val timestamp: Long
)

@Singleton
class SandboxBankSimulator @Inject constructor(
    private val bankAlertParser: BankAlertParser
) {
    private val refSequence = AtomicInteger(100)

    private val realisticScenarios = listOf(
        SandboxScenario(65_000.0, false, "Highlands Coffee ca phe sang", "HIGHLANDS", "Food & Drinks"),
        SandboxScenario(350_000.0, false, "Thanh toan don hang SHOPEE", "SHOPEE", "Shopping"),
        SandboxScenario(85_000.0, false, "GrabCar di lam Q1 - Q7", "GRAB", "Transportation"),
        SandboxScenario(52_000.0, false, "Com trua van phong", "", "Food & Drinks"),
        SandboxScenario(950_000.0, false, "Thanh toan hoa don dien EVN", "EVN", "Bills & Utilities"),
        SandboxScenario(199_000.0, false, "Gia han goi Internet FPT", "FPT", "Bills & Utilities"),
        SandboxScenario(420_000.0, false, "Mua sam sieu thi WinMart", "", "Groceries"),
        SandboxScenario(120_000.0, false, "Do xang Petrolimex", "", "Transportation"),
        SandboxScenario(15_000_000.0, true, "Thanh toan luong thang", "", "Salary"),
        SandboxScenario(500_000.0, true, "Nhan tien chuyen khoan an trua", "", "Other"),
        SandboxScenario(150_000.0, true, "Hoan tien don hang TIKI", "TIKI", "Other")
    )

    fun generateRealisticScenario(preferCredit: Boolean? = null): SandboxScenario {
        val pool = when (preferCredit) {
            true -> realisticScenarios.filter { it.isCredit }
            false -> realisticScenarios.filter { !it.isCredit }
            null -> realisticScenarios
        }
        return pool[Random.nextInt(pool.size)]
    }

    fun generateFormattedSms(
        account: BankAccount,
        amount: Double,
        isCredit: Boolean,
        description: String,
        timestamp: Long = System.currentTimeMillis()
    ): GeneratedSandboxSms {
        val signedDelta = if (isCredit) amount else -amount
        val expectedNewBalance = account.currentBalance + signedDelta
        val refCode = buildReferenceCode(timestamp)

        val amountFmt = formatNumber(amount)
        val balanceFmt = formatNumber(expectedNewBalance.coerceAtLeast(0.0))
        val timeFmt = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).format(Date(timestamp))

        val body = BankSmsTemplates.formatSms(
            bankCode = account.bankCode,
            last4Digits = account.last4Digits,
            amountFormatted = amountFmt,
            newBalanceFormatted = balanceFmt,
            isCredit = isCredit,
            timeFormatted = timeFmt,
            description = description.ifBlank { if (isCredit) "Chuyen khoan den" else "Thanh toan" },
            referenceCode = refCode
        )

        return GeneratedSandboxSms(
            sender = account.bankName.ifBlank { account.bankCode },
            body = body,
            referenceCode = refCode,
            expectedNewBalance = expectedNewBalance,
            timestamp = timestamp
        )
    }

    /**
     * Generates a realistic 7-day timeline of historical fluctuations whose running balance
     * ends EXACTLY at [account.currentBalance], avoiding distortion of the opening balance.
     */
    fun generateHistoricalTimeline(
        account: BankAccount,
        count: Int = 6,
        nowMs: Long = System.currentTimeMillis()
    ): List<BalanceChange> {
        val dayMs = 24L * 60 * 60 * 1000
        val events = listOf(
            realisticScenarios[8], // +15M Salary (oldest)
            realisticScenarios[4], // -950k EVN
            realisticScenarios[1], // -350k Shopee
            realisticScenarios[2], // -85k Grab
            realisticScenarios[9], // +500k transfer
            realisticScenarios[0]  // -65k coffee (most recent)
        ).take(count.coerceIn(1, 6))

        // Compute net change of those events so we start from a mathematically consistent prior balance
        val netDelta = events.sumOf { if (it.isCredit) it.amount else -it.amount }
        var runningBalance = (account.currentBalance - netDelta).coerceAtLeast(1_000_000.0)

        val result = mutableListOf<BalanceChange>()
        events.forEachIndexed { idx, scenario ->
            val eventTime = nowMs - (events.size - idx) * dayMs + (idx * 3_600_000L)
            val prev = runningBalance
            val signed = if (scenario.isCredit) scenario.amount else -scenario.amount
            val next = if (idx == events.lastIndex) account.currentBalance else (prev + signed).coerceAtLeast(0.0)
            runningBalance = next

            val changeType = if (next >= prev) BalanceChangeType.CREDIT else BalanceChangeType.DEBIT
            val changeAmt = kotlin.math.abs(next - prev)
            val refCode = "FTDEMO${1000 + idx}"
            val rawSms = BankSmsTemplates.formatSms(
                bankCode = account.bankCode,
                last4Digits = account.last4Digits,
                amountFormatted = formatNumber(changeAmt),
                newBalanceFormatted = formatNumber(next),
                isCredit = changeType == BalanceChangeType.CREDIT,
                timeFormatted = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).format(Date(eventTime)),
                description = scenario.description,
                referenceCode = refCode
            )

            result.add(
                BalanceChange(
                    id = UUID.randomUUID().toString(),
                    userId = account.userId,
                    bankAccountId = account.id,
                    previousBalance = prev,
                    newBalance = next,
                    changeAmount = changeAmt,
                    changeType = changeType,
                    source = BalanceChangeSource.DEMO_BATCH,
                    rawMessage = rawSms,
                    parsedDescription = scenario.description,
                    counterparty = scenario.counterparty,
                    referenceCode = refCode,
                    dedupKey = bankAlertParser.buildDedupKey(
                        bankAccountId = account.id,
                        referenceCode = refCode,
                        changeType = changeType,
                        changeAmount = changeAmt,
                        newBalance = next,
                        timestamp = eventTime
                    ),
                    suggestedCategory = scenario.suggestedCategory,
                    timestamp = eventTime,
                    status = BalanceChangeStatus.PENDING_REVIEW,
                    linkedTransactionId = null
                )
            )
        }
        return result
    }

    private fun buildReferenceCode(timestamp: Long): String {
        val seq = refSequence.incrementAndGet() % 1000
        return "FT${(timestamp / 1000L) % 1_000_000L}$seq"
    }

    private fun formatNumber(value: Double): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        return if (value % 1.0 == 0.0) {
            DecimalFormat("#,###", symbols).format(value)
        } else {
            DecimalFormat("#,##0.##", symbols).format(value)
        }
    }
}
