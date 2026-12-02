package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChangeSource
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.domain.model.ParsedBankAlert
import com.example.moneymanager.domain.parser.BankAlertParser
import com.example.moneymanager.domain.repository.BankAccountRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Coordinates the sandbox SMS/alert pipeline:
 * raw SMS -> [BankAlertParser] -> target [BankAccount] resolution -> [RecordBalanceChangeUseCase].
 */
class SimulateBankAlertUseCase @Inject constructor(
    private val bankAlertParser: BankAlertParser,
    private val bankAccountRepository: BankAccountRepository,
    private val recordBalanceChangeUseCase: RecordBalanceChangeUseCase
) {
    fun previewParse(rawMessage: String, senderHint: String = ""): ParsedBankAlert? =
        bankAlertParser.parse(rawMessage = rawMessage, senderHint = senderHint)

    suspend fun processRawAlert(
        rawMessage: String,
        senderHint: String = "",
        explicitAccountId: String? = null,
        source: BalanceChangeSource = BalanceChangeSource.SANDBOX_SMS,
        timestamp: Long = System.currentTimeMillis(),
        useAiPrediction: Boolean = true
    ): Result<RecordBalanceResult> {
        val parsed = bankAlertParser.parse(rawMessage = rawMessage, senderHint = senderHint, timestamp = timestamp)
            ?: return Result.failure(IllegalArgumentException("Could not parse a valid bank balance alert from message"))

        val targetAccount = resolveTargetAccount(parsed, explicitAccountId)
            ?: return Result.failure(IllegalStateException("No matching bank account found"))

        return recordBalanceChangeUseCase.recordFromSignedDelta(
            bankAccountId = targetAccount.id,
            amount = parsed.amount,
            changeType = parsed.changeType,
            source = source,
            rawMessage = parsed.rawMessage,
            parsedDescription = parsed.description,
            counterparty = parsed.counterparty,
            referenceCode = parsed.referenceCode,
            timestamp = timestamp,
            useAiPrediction = useAiPrediction
        )
    }

    private suspend fun resolveTargetAccount(
        parsed: ParsedBankAlert,
        explicitAccountId: String?
    ): BankAccount? {
        if (!explicitAccountId.isNullOrBlank()) {
            return bankAccountRepository.getAccountById(explicitAccountId)
        }
        val accounts = bankAccountRepository.observeAccounts().first()
        if (parsed.accountHint.isNotBlank()) {
            val byDigits = accounts.firstOrNull { it.last4Digits == parsed.accountHint }
            if (byDigits != null) return byDigits
        }
        return accounts.firstOrNull {
            it.bankCode.equals(parsed.bankCode, ignoreCase = true)
        } ?: accounts.firstOrNull()
    }
}
