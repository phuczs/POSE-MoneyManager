package com.example.moneymanager.domain.parser

import com.example.moneymanager.domain.model.ReceiptData
import com.example.moneymanager.domain.model.ReceiptItem
import com.google.gson.GsonBuilder
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiptParserEngine @Inject constructor() {

    private val prettyGson = GsonBuilder().setPrettyPrinting().create()

    fun parse(rawText: String, predictedCategory: String? = null): ReceiptData {
        val lines = rawText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) {
            return ReceiptData(rawText = rawText, confidenceScore = 0f)
        }

        val currency = detectCurrency(rawText)
        val merchantName = extractMerchantName(lines)
        val totalAmount = extractTotalAmount(lines)
        val date = extractDate(rawText)
        val paymentMethod = detectPaymentMethod(rawText)
        val items = extractItems(lines, totalAmount)
        val category = predictedCategory?.takeIf { it.isNotBlank() }
            ?: guessCategory(merchantName, rawText)

        val confidence = calculateConfidence(
            merchantName = merchantName,
            totalAmount = totalAmount,
            date = date,
            items = items,
            rawText = rawText
        )

        return ReceiptData(
            merchantName = merchantName,
            totalAmount = totalAmount,
            currency = currency,
            date = date,
            category = category,
            type = "expense",
            paymentMethod = paymentMethod,
            items = items,
            rawText = rawText,
            confidenceScore = confidence
        )
    }

    fun toJson(receiptData: ReceiptData): String = prettyGson.toJson(receiptData)

    fun fromJson(json: String): ReceiptData = prettyGson.fromJson(json, ReceiptData::class.java)

    internal fun extractTotalAmount(lines: List<String>): Double {
        val strongTotalKeywords = listOf(
            "tong cong", "tong tien", "tong thanh toan", "thanh toan",
            "can thanh toan", "khach phai tra", "phai tra", "thanh tien",
            "grand total", "amount due", "total due", "net total", "total"
        )
        val excludedKeywords = listOf(
            "phieu tam tinh", "tam tinh", "subtotal", "sub total", "giam gia", "discount",
            "tien thoi", "tien thua", "change", "vat", "thue", "tax",
            "khach dua", "tien khach dua", "cash tendered", "so hd", "ma hd"
        )

        var keywordCandidate = 0.0
        for (i in lines.indices) {
            val normalized = normalizeText(lines[i])
            if (excludedKeywords.any { normalized.contains(it) }) continue
            if (strongTotalKeywords.any { normalized.contains(it) }) {
                val amount = extractAmountsFromLine(lines[i]).maxOrNull()
                    ?: lines.getOrNull(i + 1)?.let { extractAmountsFromLine(it).maxOrNull() }
                    ?: 0.0
                if (amount > keywordCandidate) {
                    keywordCandidate = amount
                }
            }
        }
        if (keywordCandidate > 0.0) return keywordCandidate

        val allAmounts = lines.flatMap { line ->
            val normalized = normalizeText(line)
            if (excludedKeywords.any { normalized.contains(it) }) emptyList()
            else extractAmountsFromLine(line)
        }
        return allAmounts.maxOrNull() ?: 0.0
    }

    internal fun extractAmountsFromLine(line: String): List<Double> {
        val cleaned = line
            .replace(Regex("""\b\d{1,4}[./-]\d{1,2}[./-]\d{1,4}\b"""), " ")
            .replace(Regex("""\b\d{1,2}:\d{2}(:\d{2})?\b"""), " ")

        val amountRegex = Regex(
            """(?i)(?:[$₫]\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(?:vnd|vnđ|đ|d|usd|\$)?"""
        )

        return amountRegex.findAll(cleaned).mapNotNull { match ->
            val rawNumber = match.groupValues[1]
            val fullMatch = match.value
            val parsed = parseLocalizedAmount(rawNumber, fullMatch)
            if (parsed != null && isPlausiblePrice(parsed, rawNumber, fullMatch)) parsed else null
        }.toList()
    }

    private fun parseLocalizedAmount(rawNumber: String, fullMatch: String): Double? {
        val hasUsdSymbol = fullMatch.contains("$") || fullMatch.contains("usd", ignoreCase = true)
        return when {
            rawNumber.matches(Regex("""^\d{1,3}(,\d{3})+\.\d{1,2}$""")) ->
                rawNumber.replace(",", "").toDoubleOrNull()
            rawNumber.matches(Regex("""^\d{1,3}(\.\d{3})+,\d{1,2}$""")) ->
                rawNumber.replace(".", "").replace(",", ".").toDoubleOrNull()
            rawNumber.matches(Regex("""^\d{1,3}([.,]\d{3})+$""")) ->
                rawNumber.replace(".", "").replace(",", "").toDoubleOrNull()
            rawNumber.matches(Regex("""^\d+[.,]\d{1,2}$""")) -> {
                val normalized = rawNumber.replace(",", ".")
                if (hasUsdSymbol || normalized.substringAfter(".").length <= 2) {
                    normalized.toDoubleOrNull()
                } else null
            }
            rawNumber.matches(Regex("""^\d+$""")) -> rawNumber.toDoubleOrNull()
            else -> null
        }
    }

    private fun isPlausiblePrice(value: Double, rawNumber: String, fullMatch: String): Boolean {
        val digitsOnly = rawNumber.filter { it.isDigit() }
        val hasSeparatorOrCurrency = fullMatch.contains(Regex("""(?i)vnd|vnđ|đ|\$|usd|₫""")) ||
                rawNumber.contains(".") || rawNumber.contains(",")

        // Reject unformatted 8+ digit serial/order/phone numbers (e.g. "Số: 1817004519")
        if (!hasSeparatorOrCurrency && digitsOnly.length >= 8) return false
        if (digitsOnly.length >= 9 && digitsOnly.startsWith("0")) return false
        if (digitsOnly.length > 10) return false
        if (value <= 0.0) return false
        if (!hasSeparatorOrCurrency && value < 500.0) return false
        return true
    }

    internal fun extractMerchantName(lines: List<String>): String {
        val ignoredHeaderKeywords = listOf(
            "hoa don", "phieu tam tinh", "phieu thanh toan", "phieu tinh tien",
            "receipt", "invoice", "mst", "ma so thue", "sdt", "tel", "hotline",
            "dia chi", "address", "ngay", "date", "so hd", "hd:", "so:", "so ", "ban:", "bill"
        )
        for (line in lines.take(8)) {
            val normalized = normalizeText(line)
            val letterCount = line.count { it.isLetter() }
            if (letterCount < 3) continue
            if (ignoredHeaderKeywords.any { normalized.startsWith(it) || normalized == it }) continue
            if (line.matches(Regex("""^[\d\s\-/:.+()]+$"""))) continue
            return line
        }
        return lines.firstOrNull().orEmpty()
    }

    internal fun extractDate(rawText: String): String {
        val ymdRegex = Regex("""\b(20\d{2})[./-](\d{1,2})[./-](\d{1,2})\b""")
        ymdRegex.find(rawText)?.let { m ->
            val (y, mo, d) = m.destructured
            if (isValidDate(y.toInt(), mo.toInt(), d.toInt())) {
                return formatIsoDate(y.toInt(), mo.toInt(), d.toInt())
            }
        }

        val dmyFullRegex = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](20\d{2})\b""")
        dmyFullRegex.find(rawText)?.let { m ->
            val (d, mo, y) = m.destructured
            if (isValidDate(y.toInt(), mo.toInt(), d.toInt())) {
                return formatIsoDate(y.toInt(), mo.toInt(), d.toInt())
            }
        }

        val dmyShortRegex = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](\d{2})\b""")
        dmyShortRegex.find(rawText)?.let { m ->
            val (d, mo, yShort) = m.destructured
            val year = 2000 + yShort.toInt()
            if (isValidDate(year, mo.toInt(), d.toInt())) {
                return formatIsoDate(year, mo.toInt(), d.toInt())
            }
        }
        return ""
    }


    internal fun extractItems(lines: List<String>, totalAmount: Double): List<ReceiptItem> {
        val skipKeywords = listOf(
            "tong", "total", "thanh toan", "tam tinh", "subtotal", "giam gia", "discount",
            "vat", "thue", "tax", "tien thua", "tien thoi", "khach dua", "ngay", "date",
            "hd:", "so hd", "sdt", "tel", "cam on", "thank"
        )
        val itemRegex = Regex(
            """^(.+?)\s+(?:x?\s*(\d{1,2})\s+)?(?:[$₫]\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(?:vnd|vnđ|đ|d|usd|\$)?$""",
            RegexOption.IGNORE_CASE
        )

        val items = mutableListOf<ReceiptItem>()
        for (line in lines.drop(1)) {
            val normalized = normalizeText(line)
            if (skipKeywords.any { normalized.contains(it) }) continue

            val match = itemRegex.find(line) ?: continue
            val name = match.groupValues[1].trim().trimEnd('-', ':')
            if (name.count { it.isLetter() } < 2) continue

            val quantity = match.groupValues[2].toIntOrNull()?.takeIf { it in 1..99 } ?: 1
            val priceStr = match.groupValues[3]
            val price = parseLocalizedAmount(priceStr, match.value) ?: continue
            if (!isPlausiblePrice(price, priceStr, match.value)) continue
            if (totalAmount > 0.0 && price > totalAmount) continue

            items.add(
                ReceiptItem(
                    name = name,
                    quantity = quantity,
                    unitPrice = if (quantity > 1) price / quantity else price,
                    totalPrice = price
                )
            )
        }
        return items
    }

    private fun detectCurrency(rawText: String): String {
        val lower = rawText.lowercase(Locale.ROOT)
        return if (lower.contains("$") || lower.contains("usd")) "USD" else "VND"
    }

    private fun detectPaymentMethod(rawText: String): String {
        val normalized = normalizeText(rawText)
        return when {
            listOf("momo", "zalopay", "vnpay", "qr", "chuyen khoan", "transfer").any { normalized.contains(it) } ->
                "Chuyển khoản"
            listOf("visa", "mastercard", "card", "the", "pos").any { normalized.contains(it) } ->
                "Thẻ"
            listOf("tien mat", "cash").any { normalized.contains(it) } ->
                "Tiền mặt"
            else -> ""
        }
    }

    private fun guessCategory(merchantName: String, rawText: String): String {
        val normalized = normalizeText("$merchantName $rawText")
        return when {
            listOf(
                "coffee", "cafe", "ca phe", "tra sua", "tra ", "highlands", "phuc long",
                "starbucks", "katinat", "com", "pho", "bun", "banh", "kfc", "jollibee",
                "lotteria", "pizza", "nha hang", "quan an", "food", "restaurant", "drink"
            ).any { normalized.contains(it) } -> "Ăn uống"
            listOf(
                "winmart", "vinmart", "coopmart", "bach hoa xanh", "circle k", "gs25",
                "familymart", "ministop", "sieu thi", "mart", "mall", "uniqlo", "shopee"
            ).any { normalized.contains(it) } -> "Mua sắm"
            listOf(
                "grab", "be ", "xanh sm", "petrolimex", "xang", "dau", "gui xe", "parking", "taxi"
            ).any { normalized.contains(it) } -> "Di chuyển"
            listOf(
                "nha thuoc", "pharmacity", "long chau", "an khang", "benh vien", "clinic", "pharmacy"
            ).any { normalized.contains(it) } -> "Sức khỏe"
            listOf(
                "cgv", "lotte cinema", "galaxy", "karaoke", "game", "cinema", "ve xem phim"
            ).any { normalized.contains(it) } -> "Giải trí"
            listOf(
                "tien dien", "tien nuoc", "internet", "fpt", "viettel", "vnpt", "evn"
            ).any { normalized.contains(it) } -> "Hóa đơn"
            else -> "Khác"
        }
    }

    private fun calculateConfidence(
        merchantName: String,
        totalAmount: Double,
        date: String,
        items: List<ReceiptItem>,
        rawText: String
    ): Float {
        var score = 0f
        if (totalAmount > 0.0) score += 0.45f
        if (merchantName.isNotBlank()) score += 0.20f
        if (date.isNotBlank()) score += 0.15f
        if (items.isNotEmpty()) score += 0.10f
        if (rawText.length >= 20) score += 0.10f
        return score.coerceIn(0f, 1f)
    }

    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }

    private fun isValidDate(year: Int, month: Int, day: Int): Boolean =
        year in 2000..2100 && month in 1..12 && day in 1..31

    private fun formatIsoDate(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
}