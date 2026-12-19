package com.example.moneymanager.domain.parser

import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedVoiceTransaction(
    val rawTranscript: String = "",
    val amount: Double = 0.0,
    val type: String = "expense", // "income" | "expense"
    val category: String = "Khác",
    val description: String = ""
)

@Singleton
class VoiceTransactionParser @Inject constructor() {

    fun parse(transcript: String): ParsedVoiceTransaction {
        val cleaned = transcript.trim()
        if (cleaned.isBlank()) return ParsedVoiceTransaction()

        val normalized = normalizeText(cleaned)
        val type = detectType(normalized)
        val amount = extractAmount(normalized)
        val category = guessCategory(normalized, type)
        val description = buildDescription(cleaned)

        return ParsedVoiceTransaction(
            rawTranscript = cleaned,
            amount = amount,
            type = type,
            category = category,
            description = description
        )
    }

    private fun detectType(normalized: String): String {
        val incomeKeywords = listOf(
            "luong", "thuong", "thu nhap", "nhan duoc", "duoc tang", "duoc cho",
            "duoc chuyen", "ba me cho", "me cho", "bo cho", "phu cap", "hoc bong",
            "ban hang", "tien lai", "hoan tien", "chuyen vao", "chuyen khoan vao",
            "cashback", "salary", "income", "bonus", "earned", "received", "refund"
        )
        return if (incomeKeywords.any { normalized.contains(it) }) "income" else "expense"
    }

    internal fun extractAmount(normalized: String): Double {
        // Loại bỏ cụm "tháng 12", "ngày 26" để tránh nhận nhầm thành tiền
        val safeText = normalized
            .replace(Regex("""\b(thang|ngay|nam)\s+\d{1,4}\b"""), " ")

        // 0. Dạng "X triệu rưỡi" / "X củ rưỡi" -> X.5 triệu
        val halfMillionRegex = Regex("""(\d+)\s*(?:trieu|tr|cu)\s*ruoi\b""")
        halfMillionRegex.find(safeText)?.let { m ->
            val whole = m.groupValues[1].toDoubleOrNull() ?: 0.0
            if (whole > 0) return (whole + 0.5) * 1_000_000.0
        }

        // 1. Dạng ghép triệu: "1 triệu 2", "1tr5", "2 trieu 500", "1 củ 2"
        val compoundMillion = Regex("""(\d+)\s*(?:trieu|tr|cu)\s*(\d{1,3})\b""")
        compoundMillion.find(safeText)?.let { m ->
            val whole = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val subStr = m.groupValues[2]
            val subMultiplier = when (subStr.length) {
                1 -> 100_000.0
                2 -> 10_000.0
                else -> 1_000.0
            }
            val sub = subStr.toDoubleOrNull() ?: 0.0
            return whole * 1_000_000.0 + sub * subMultiplier
        }

        // 2. Dạng đơn vị triệu: "15 triệu", "1.5tr", "2,5 triệu", "3 củ"
        val millionRegex = Regex("""(\d+(?:[.,]\d{1,2})?)\s*(?:trieu|tr|cu|million|m)\b""")
        millionRegex.find(safeText)?.let { m ->
            val base = m.groupValues[1].replace(",", ".").toDoubleOrNull()
            if (base != null && base > 0) return base * 1_000_000.0
        }

        // 2.5. Dạng "X nghìn rưỡi" / "Xk rưỡi" -> X.5 nghìn
        val halfThousandRegex = Regex("""(\d+)\s*(?:k|nghin|ngan|ng)\s*ruoi\b""")
        halfThousandRegex.find(safeText)?.let { m ->
            val whole = m.groupValues[1].toDoubleOrNull() ?: 0.0
            if (whole > 0) return (whole + 0.5) * 1_000.0
        }

        // 3. Dạng đơn vị nghìn/k: "45k", "50 nghìn", "50 ngàn", "45.5k"
        val thousandRegex = Regex("""(\d+(?:[.,]\d{1,2})?)\s*(?:k|nghin|ngan|ng|thousand)\b""")
        thousandRegex.find(safeText)?.let { m ->
            val base = m.groupValues[1].replace(",", ".").toDoubleOrNull()
            if (base != null && base > 0) return base * 1_000.0
        }

        // 4. Dạng USD / $: "$12.50", "15 usd", "20 do"
        val usdRegex = Regex("""(?:\$\s*(\d+(?:[.,]\d{1,2})?))|(?:(\d+(?:[.,]\d{1,2})?)\s*(?:usd|do|dollar|dollars|\$)\b)""")
        usdRegex.find(safeText)?.let { m ->
            val raw = m.groupValues[1].ifBlank { m.groupValues[2] }
            val value = raw.replace(",", ".").toDoubleOrNull()
            if (value != null && value > 0) return value
        }

        // 5. Số phân cách hàng nghìn: "79.000", "1.200.000", "79,000"
        val groupedRegex = Regex("""\b(\d{1,3}(?:[.,]\d{3})+)\b""")
        groupedRegex.find(safeText)?.let { m ->
            val value = m.groupValues[1].replace(".", "").replace(",", "").toDoubleOrNull()
            if (value != null && value > 0) return value
        }

        // 6. Số nguyên lớn đứng độc lập: "50000"
        val plainNumbers = Regex("""\b(\d+)\b""").findAll(safeText)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .filter { it >= 100.0 }
            .toList()
        return plainNumbers.maxOrNull() ?: 0.0
    }

    private fun guessCategory(normalized: String, type: String): String {
        if (type == "income") {
            return when {
                containsAnyPhrase(normalized, listOf("luong", "salary")) -> "Lương"
                containsAnyPhrase(normalized, listOf("thuong", "bonus")) -> "Thưởng"
                else -> "Thu nhập khác"
            }
        }

        return when {
            // Kiểm tra Hóa đơn trước để tránh "tiền nước" bị nhầm sang "uống nước"
            containsAnyPhrase(
                normalized,
                listOf(
                    "tien dien", "tien nuoc", "hoa don", "mang", "internet", "wifi",
                    "tien nha", "thue nha", "tien tro", "thue tro", "4g", "5g",
                    "nap dien thoai", "cuoc dien thoai", "bill", "rent"
                )
            ) -> "Hóa đơn"

            containsAnyPhrase(
                normalized,
                listOf(
                    "an sang", "an trua", "an toi", "an vat", "do an", "quan an",
                    "com", "pho", "bun", "hu tieu", "mi quang", "banh mi", "banh",
                    "cafe", "ca phe", "coffee", "tra sua", "tra dao", "uong nuoc",
                    "nuoc ngot", "nhau", "lau", "nuong", "pizza", "ga ran",
                    "grabfood", "shopeefood", "food", "lunch", "dinner", "breakfast"
                )
            ) || Regex("""\ban\b""").containsMatchIn(normalized) -> "Ăn uống"

            containsAnyPhrase(
                normalized,
                listOf(
                    "xang", "do xang", "grab", "xanh sm", "taxi", "xe om",
                    "gui xe", "ve xe", "ve tau", "ve may bay", "bus", "xe buyt",
                    "rua xe", "sua xe", "thay nhot", "transport", "gas"
                )
            ) || Regex("""\bbe\b""").containsMatchIn(normalized) -> "Di chuyển"

            containsAnyPhrase(
                normalized,
                listOf(
                    "mua", "quan ao", "giay", "dep", "tui xach", "my pham",
                    "shopee", "lazada", "tiktok shop", "tiki", "sieu thi",
                    "winmart", "bach hoa xanh", "circle k", "gs25", "tap hoa",
                    "shopping", "market"
                )
            ) -> "Mua sắm"

            containsAnyPhrase(
                normalized,
                listOf(
                    "thuoc", "nha thuoc", "kham", "benh vien", "nha khoa",
                    "xet nghiem", "gym", "yoga", "the thao", "health", "medicine"
                )
            ) -> "Sức khỏe"

            containsAnyPhrase(
                normalized,
                listOf(
                    "phim", "xem phim", "cgv", "lotte", "game", "nap game",
                    "netflix", "spotify", "youtube", "karaoke", "du lich",
                    "movie", "entertainment"
                )
            ) -> "Giải trí"

            else -> "Khác"
        }
    }

    private fun containsAnyPhrase(text: String, phrases: List<String>): Boolean =
        phrases.any { text.contains(it) }

    private fun buildDescription(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isNotEmpty()) {
            trimmed.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        } else ""
    }

    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}