package com.example.moneymanager.data.sandbox

data class BankPreset(
    val code: String,
    val name: String,
    val shortBadge: String,
    val accentColorHex: String
)

object BankSmsTemplates {

    val presets: List<BankPreset> = listOf(
        BankPreset("VCB", "Vietcombank", "VCB", "#006A4E"),
        BankPreset("TCB", "Techcombank", "TCB", "#C8102E"),
        BankPreset("MB", "MB Bank", "MB", "#141ED2"),
        BankPreset("CTG", "VietinBank", "VTB", "#00579E"),
        BankPreset("BIDV", "BIDV", "BIDV", "#00524C"),
        BankPreset("TPB", "TPBank", "TPB", "#6F2DA8"),
        BankPreset("ACB", "ACB", "ACB", "#0054A6"),
        BankPreset("VPB", "VPBank", "VPB", "#00864F"),
        BankPreset("MOMO", "MoMo", "MoMo", "#A50064"),
        BankPreset("ZLP", "ZaloPay", "ZLP", "#0068FF")
    )

    fun findPreset(codeOrName: String): BankPreset? = presets.firstOrNull {
        it.code.equals(codeOrName, ignoreCase = true) ||
            it.name.equals(codeOrName, ignoreCase = true)
    }

    fun formatSms(
        bankCode: String,
        last4Digits: String,
        amountFormatted: String,
        newBalanceFormatted: String,
        isCredit: Boolean,
        timeFormatted: String,
        description: String,
        referenceCode: String
    ): String {
        val maskedAcct = "****${last4Digits.takeLast(4).padStart(4, '0')}"
        val sign = if (isCredit) "+" else "-"
        return when (bankCode.uppercase()) {
            "VCB" -> "SD TK $maskedAcct GD: ${sign}${amountFormatted}VND luc $timeFormatted. SD:${newBalanceFormatted}VND. Ref $referenceCode. ND: $description"
            "TCB" -> {
                val verb = if (isCredit) "Ghi co" else "Ghi no"
                "Techcombank TK $maskedAcct $verb $amountFormatted VND luc $timeFormatted. So du $newBalanceFormatted VND. Ref $referenceCode. ND: $description"
            }
            "MB" -> "MBBank TK $maskedAcct ${sign}${amountFormatted}VND luc $timeFormatted. SD: ${newBalanceFormatted}VND. Ref $referenceCode. CT: $description"
            "CTG" -> "VietinBank TK $maskedAcct: ${sign}$amountFormatted VND luc $timeFormatted. SD kha dung: $newBalanceFormatted VND. Ref $referenceCode. ND: $description"
            "BIDV" -> "BIDV GD TK $maskedAcct: ${sign}${amountFormatted}VND $timeFormatted. SD:${newBalanceFormatted}VND. Ref $referenceCode. ND: $description"
            "TPB" -> "TPBank TK $maskedAcct ${sign}${amountFormatted} VND luc $timeFormatted. SD: $newBalanceFormatted VND. Ref $referenceCode. ND: $description"
            else -> "$bankCode TK $maskedAcct ${sign}$amountFormatted VND luc $timeFormatted. SD: $newBalanceFormatted VND. Ref $referenceCode. ND: $description"
        }
    }
}
