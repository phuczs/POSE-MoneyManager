package com.example.moneymanager.domain.parser

import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.ParsedBankAlert
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin parser for Vietnamese bank balance-change SMS / push alert formats.
 *
 * Supports Vietcombank (VCB), Techcombank (TCB), MB Bank (MB), VietinBank (CTG),
 * BIDV, TPBank, ACB, VPBank, plus a generic fallback for custom alerts.
 *
 * Intentionally skips OTP, promotional, or maintenance messages by returning `null`.
 */
@Singleton
class BankAlertParser @Inject constructor() {

    private data class BankPattern(
        val code: String,
        val displayName: String,
        val keywords: List<String>
    )

    private val knownBanks = listOf(
        BankPattern("VCB", "Vietcombank", listOf("vietcombank", "vcb")),
        BankPattern("TCB", "Techcombank", listOf("techcombank", "tcb")),
        BankPattern("MB", "MB Bank", listOf("mbbank", "mb bank", "mb:")),
        BankPattern("CTG", "VietinBank", listOf("vietinbank", "vietin", "ctg")),
        BankPattern("BIDV", "BIDV", listOf("bidv")),
        BankPattern("TPB", "TPBank", listOf("tpbank", "tpb")),
        BankPattern("ACB", "ACB", listOf("acb")),
        BankPattern("VPB", "VPBank", listOf("vpbank", "vpb")),
        BankPattern("MOMO", "MoMo", listOf("momo", "ví momo", "vi momo")),
        BankPattern("ZLP", "ZaloPay", listOf("zalopay", "zalo pay"))
    )

    fun parse(
        rawMessage: String,
        senderHint: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): ParsedBankAlert? {
        val text = rawMessage.trim()
        if (text.isBlank()) return null

        val lower = text.lowercase(Locale.ROOT)
        if (isNonTransactionMessage(lower)) return null

        val (bankCode, bankName) = detectBank(senderHint, text)

        val deltaResult = extractChangeAmountAndType(text) ?: return null
        val (amount, changeType) = deltaResult
        if (amount <= 0.0) return null

        val newBalance = extractBalance(text)
        val accountHint = extractAccountHint(text)
        val referenceCode = extractReferenceCode(text)
        val description = extractDescription(text, changeType)
        val counterparty = extractCounterparty(description)

        return ParsedBankAlert(
            bankCode = bankCode,
            bankName = bankName,
            accountHint = accountHint,
            amount = amount,
            newBalance = newBalance,
            changeType = changeType,
            description = description,
            counterparty = counterparty,
            referenceCode = referenceCode,
            rawMessage = text,
            timestamp = timestamp
        )
    }

    fun detectBank(senderHint: String, body: String): Pair<String, String> {
        val combined = "${senderHint.trim()} ${body.trim()}".lowercase(Locale.ROOT)
        for (bank in knownBanks) {
            if (bank.keywords.any { combined.contains(it) }) {
                return bank.code to bank.displayName
            }
        }
        // Heuristic for real Vietcombank SMS format that omits bank name in body
        val bodyLower = body.trim().lowercase(Locale.ROOT)
        if (bodyLower.startsWith("sd tk ") && bodyLower.contains("gd:")) {
            return "VCB" to "Vietcombank"
        }
        val cleanSender = senderHint.trim()
        return if (cleanSender.isNotEmpty()) {
            cleanSender.uppercase(Locale.ROOT).take(8) to cleanSender
        } else {
            "BANK" to "Bank"
        }
    }

    private fun isNonTransactionMessage(lowerText: String): Boolean {
        val nonTxIndicators = listOf(
            "ma otp", "mã otp", "otp ", "otp:", "verification code",
            "khong chia se ma", "không chia sẻ mã", "ma xac thuc", "mã xác thực"
        )
        if (nonTxIndicators.any { lowerText.contains(it) }) return true

        val hasAmountSignal = Regex("""[+-]\s*\d""").containsMatchIn(lowerText) ||
            lowerText.contains("ghi no") ||
            lowerText.contains("ghi nợ") ||
            lowerText.contains("ghi co") ||
            lowerText.contains("ghi có") ||
            lowerText.contains("vua tru") ||
            lowerText.contains("vừa trừ") ||
            lowerText.contains("vua giam") ||
            lowerText.contains("vừa giảm") ||
            lowerText.contains("da thanh toan") ||
            lowerText.contains("đã thanh toán") ||
            lowerText.contains("thanh toan thanh cong") ||
            lowerText.contains("thanh toán thành công") ||
            lowerText.contains("chuyen tien thanh cong") ||
            lowerText.contains("chuyển tiền thành công") ||
            lowerText.contains("vua cong") ||
            lowerText.contains("vừa cộng") ||
            lowerText.contains("vua tang") ||
            lowerText.contains("vừa tăng") ||
            lowerText.contains("vua nhan") ||
            lowerText.contains("vừa nhận") ||
            lowerText.contains("da nhan") ||
            lowerText.contains("đã nhận") ||
            lowerText.contains("nhan tien thanh cong") ||
            lowerText.contains("nhận tiền thành công") ||
            lowerText.contains("giao dich") ||
            lowerText.contains("giao dịch") ||
            lowerText.contains("gd ") ||
            lowerText.contains("sd ") ||
            lowerText.contains("sd:") ||
            lowerText.contains("so du") ||
            lowerText.contains("số dư")
        return !hasAmountSignal
    }

    private fun extractChangeAmountAndType(text: String): Pair<Double, BalanceChangeType>? {
        // 1. Signed amount: +15,000,000 VND / -350,000d / -1.200.000 VND
        val signedRegex = Regex("""([+-])\s*(\d[\d.,]*\d|\d+)\s*(?:vnd|vnđ|đ|d|usd|\$|eur|€|k)?\b""", RegexOption.IGNORE_CASE)
        val signedMatch = signedRegex.find(text)
        if (signedMatch != null) {
            val sign = signedMatch.groupValues[1]
            val parsed = parseLocalizedAmount(signedMatch.groupValues[2])
            if (parsed != null && parsed > 0.0) {
                val type = if (sign == "+") BalanceChangeType.CREDIT else BalanceChangeType.DEBIT
                return parsed to type
            }
        }

        // 2. Vietnamese bank SMS & OTT Push Notification phrases
        val keywordRegex = Regex(
            """(?iu)(ghi\s*n[oợ]|tru\s*tien|trừ\s*tiền|v[uừ]a\s*tr[uừ]|v[uừ]a\s*gi[aả]m|r[uú]t\s*ti[eề]n|(?:[dđ][aã]\s*)?thanh\s*to[aá]n(?:\s*th[aà]nh\s*c[oô]ng)?|(?:[dđ][aã]\s*)?chuy[eể]n\s*(?:ti[eề]n|kho[aả]n)(?:\s*th[aà]nh\s*c[oô]ng)?|chi\s*ti[eê]u|ghi\s*c[oó]|v[uừ]a\s*c[oộ]ng|v[uừ]a\s*t[aă]ng|v[uừ]a\s*nh[aậ]n|[dđ][aã]\s*nh[aậ]n|nh[aậ]n\s*ti[eề]n(?:\s*th[aà]nh\s*c[oô]ng)?|ho[aà]n\s*ti[eề]n|c[oộ]ng\s*ti[eề]n)\s*(?:s[oố]\s*ti[eề]n\s*)?:?\s*(\d[\d.,]*\d|\d+)\s*(?:vnd|vnđ|đ|d|usd)?"""
        )
        val kwMatch = keywordRegex.find(text)
        if (kwMatch != null) {
            val kw = kwMatch.groupValues[1].lowercase(Locale.ROOT)
            val parsed = parseLocalizedAmount(kwMatch.groupValues[2])
            if (parsed != null && parsed > 0.0) {
                val isCredit = kw.contains("co") || kw.contains("có") ||
                    kw.contains("cộng") || kw.contains("cong") ||
                    kw.contains("tăng") || kw.contains("tang") ||
                    kw.contains("nhận") || kw.contains("nhan") ||
                    kw.contains("hoàn") || kw.contains("hoan")
                val type = if (isCredit) BalanceChangeType.CREDIT else BalanceChangeType.DEBIT
                return parsed to type
            }
        }

        return null
    }

    private fun extractBalance(text: String): Double? {
        val cleaned = text.replace(Regex("""(?iu)\bbi[eế]n\s+[dđ][oộ]ng\s+s[oố]\s+d[uư]\b"""), "")
        val balanceRegex = Regex(
            """(?iu)(?:s[oố][ \t]*d[uư](?:[ \t]*(?:kh[aả][ \t]*d[uụ]ng|hi[eệ]n[ \t]*t[aạ]i|v[ií]))?|sd(?:[ \t]*(?:kh[aả][ \t]*d[uụ]ng|hi[eệ]n[ \t]*t[aạ]i))?|balance)[ \t]*:?[ \t]*(\d[\d.,]*\d|\d+)[ \t]*(?:vnd|vnđ|đ|d|usd|\$|eur)?"""
        )
        val matches = balanceRegex.findAll(cleaned).toList()
        // Prefer the last balance keyword match (many VCB alerts start with "SD TK 1234 -350k ... SD: 14,650,000 VND")
        for (match in matches.asReversed()) {
            val candidate = parseLocalizedAmount(match.groupValues[1])
            if (candidate != null) return candidate
        }
        return null
    }

    private fun extractAccountHint(text: String): String {
        val tkRegex = Regex("""(?iu)(?:tk|t[aà]i\s*kho[aả]n|acct|account)\s*:?\s*[*xX0-9\-]*?(\d{4})\b""")
        tkRegex.find(text)?.let { return it.groupValues[1] }

        val maskedRegex = Regex("""(?:\*{2,}|[xX]{2,})(\d{4})\b""")
        maskedRegex.find(text)?.let { return it.groupValues[1] }

        return ""
    }

    private fun extractReferenceCode(text: String): String {
        val refRegex = Regex("""(?iu)(?:ref|m[aã]\s*(?:gd|giao\s*d[iị]ch)|trace|ft)\s*:?\s*([A-Z0-9_-]{5,32})""")
        val match = refRegex.find(text)
        if (match != null) {
            val full = match.groupValues[0]
            val code = match.groupValues[1]
            return if (full.lowercase(Locale.ROOT).startsWith("ft") && !code.lowercase(Locale.ROOT).startsWith("ft")) {
                "FT$code"
            } else {
                code
            }
        }
        return ""
    }

    private fun extractDescription(text: String, changeType: BalanceChangeType): String {
        val labelPattern =
            """(?:n[oộ]i[ \t]*dung(?:[ \t]*(?:chuy[eể]n[ \t]*kho[aả]n|giao[ \t]*d[iị]ch|ck|gd))?|nd|chi[ \t]*ti[eế]t(?:[ \t]*(?:giao[ \t]*d[iị]ch|gd))?|ct|l[oờ]i[ \t]*nh[aắ]n|ghi[ \t]*ch[uú]|di[eễ]n[ \t]*gi[aả]i|m[oô][ \t]*t[aả]|memo|description|desc)"""

        // 1a. Same-line memo with colon: "ND: ...", "Nội dung chuyển khoản: ..."
        val sameLineColonRegex = Regex("""(?ium)\b$labelPattern[ \t]*:[ \t]*([^\r\n]+)$""")
        sameLineColonRegex.find(text)?.let { match ->
            val cleaned = cleanMemoTail(match.groupValues[1])
            if (cleaned.isNotBlank()) return cleaned.take(180)
        }

        // 1b. Next-line memo after colon: e.g. "Nội dung giao dịch:\nHighlands Coffee Q1"
        val nextLineRegex = Regex("""(?ium)\b$labelPattern[ \t]*:[ \t]*\r?\n[ \t]*([^\r\n]+)""")
        nextLineRegex.find(text)?.let { match ->
            val cleaned = cleanMemoTail(match.groupValues[1])
            if (cleaned.isNotBlank()) return cleaned.take(180)
        }

        // 1c. Space-separated memo without colon fallback: e.g. "ND Thanh toan cafe"
        val sameLineSpaceRegex = Regex("""(?ium)\b$labelPattern[ \t]+([^\r\n]+)$""")
        sameLineSpaceRegex.find(text)?.let { match ->
            val cleaned = cleanMemoTail(match.groupValues[1])
            if (cleaned.isNotBlank()) return cleaned.take(180)
        }

        // 2. Fallback for OTT wallet/bank notifications without explicit memo label
        //    e.g. "Đã thanh toán 45.000đ cho Highlands Coffee. Số dư ví..."
        val merchantRegex = Regex(
            """(?iu)\b(?:cho|t[aạ]i|t[oớ]i|d[eế]n|[đd][eế]n|t[uừ])\s+([^.\r\n,;]+?)(?:\.|\r|\n|,|;|\s+(?:s[oố]\s*d[uư]|sd\b|l[uú]c\b|n[oộ]i\s*dung\b|nd\b|m[aã]\s*gd\b|ref\b)|$)"""
        )
        for (merchantMatch in merchantRegex.findAll(text)) {
            val candidate = merchantMatch.groupValues[1].trim()
            val candidateLower = candidate.lowercase(Locale.ROOT)
            val isGenericAccountPhrase = candidateLower.startsWith("quy khach") ||
                candidateLower.startsWith("quý khách") ||
                candidateLower.startsWith("tk ") ||
                candidateLower.startsWith("tài khoản") ||
                candidateLower.startsWith("tai khoan")
            if (candidate.length >= 2 && !isGenericAccountPhrase) {
                return candidate.take(180)
            }
        }

        // 3. Fallback: look at trailing sentence/line after balance clause if present
        val afterBalance = Regex(
            """(?ium)(?:s[oố]\s*d[uư]|sd|balance)[^\r\n.]*(?:\.|\r?\n)+[ \t]*([^\r\n]+)"""
        ).find(text)
        if (afterBalance != null) {
            val candidate = cleanMemoTail(afterBalance.groupValues[1])
            val candidateLower = candidate.lowercase(Locale.ROOT)
            if (candidate.isNotBlank() &&
                !candidateLower.startsWith("ref") &&
                !candidateLower.startsWith("ma gd") &&
                !candidateLower.startsWith("mã gd") &&
                !candidateLower.startsWith("tk ") &&
                !candidateLower.startsWith("lúc") &&
                !candidateLower.startsWith("luc")
            ) {
                return candidate.take(180)
            }
        }

        return if (changeType == BalanceChangeType.CREDIT) "Bank credit alert" else "Bank debit alert"
    }

    private fun cleanMemoTail(raw: String): String {
        return raw
            .replace(
                Regex(
                    """(?iu)(?:[.;,|\s]+)\b(?:s[oố]\s*d[uư](?:\s*(?:kh[aả]\s*d[uụ]ng|hi[eệ]n\s*t[aạ]i|v[ií]|tk))?\s*(?::|\d)|sd\s*(?::|\d)|balance\s*(?::|\d)|ref\s*:?\s*[A-Z0-9_-]{4,}|m[aã]\s*(?:gd|giao\s*d[iị]ch)\s*:?\s*[A-Z0-9_-]{4,}|trace\s*:?\s*[A-Z0-9_-]{4,}|(?:l[uú]c|at)\s+\d{1,2}:\d{2}\b).*$"""
                ),
                ""
            )
            .replace(
                Regex("""(?iu)\b(?:ref|m[aã]\s*(?:gd|giao\s*d[iị]ch)|trace)\s*:?\s*[A-Z0-9_-]+.*$"""),
                ""
            )
            .trim()
            .trimEnd('.', ';', ',', '|', '-')
            .trim()
    }

    private fun extractCounterparty(description: String): String {
        val upperMarkers = listOf("SHOPEE", "LAZADA", "TIKI", "GRAB", "BE ", "GOJEK", "HIGHLANDS", "STARBUCKS", "EVN", "VIETTEL", "FPT", "VNPT", "NETFLIX", "SPOTIFY")
        val upper = description.uppercase(Locale.ROOT)
        for (marker in upperMarkers) {
            if (upper.contains(marker)) return marker.trim()
        }
        return ""
    }

    /**
     * Normalizes formatted numbers such as "1,500,000", "1.500.000", "1,500,000.50", or "1.500.000,50".
     */
    fun parseLocalizedAmount(raw: String): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null

        val normalized = when {
            s.contains(',') && s.contains('.') -> {
                val lastComma = s.lastIndexOf(',')
                val lastDot = s.lastIndexOf('.')
                if (lastComma > lastDot) {
                    // European/VN style: 1.500.000,50
                    s.replace(".", "").replace(',', '.')
                } else {
                    // US style: 1,500,000.50
                    s.replace(",", "")
                }
            }
            s.contains(',') -> {
                val parts = s.split(',')
                if (parts.size > 2 || parts.last().length == 3) {
                    // Thousand separator: 1,500,000 or 350,000
                    s.replace(",", "")
                } else {
                    // Decimal comma: 35,50
                    s.replace(',', '.')
                }
            }
            s.contains('.') -> {
                val parts = s.split('.')
                if (parts.size > 2 || parts.last().length == 3) {
                    // Thousand separator: 1.500.000 or 350.000
                    s.replace(".", "")
                } else {
                    // Decimal dot: 35.50
                    s
                }
            }
            else -> s
        }
        return normalized.toDoubleOrNull()
    }

    fun buildDedupKey(
        bankAccountId: String,
        referenceCode: String,
        changeType: BalanceChangeType,
        changeAmount: Double,
        newBalance: Double,
        timestamp: Long
    ): String {
        val raw = if (referenceCode.isNotBlank()) {
            "$bankAccountId|REF|${referenceCode.uppercase(Locale.ROOT)}"
        } else {
            val minuteBucket = timestamp / 60_000L
            "$bankAccountId|${changeType.name}|${changeAmount.toLong()}|${newBalance.toLong()}|$minuteBucket"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
