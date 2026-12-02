package com.example.moneymanager.domain.usecase.bank

import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.repository.CategoryRepository
import com.example.moneymanager.domain.repository.TransactionRepository
import com.example.moneymanager.domain.usecase.ai.PredictCategoryUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject

/**
 * Predicts the best matching user category for a bank balance-change description.
 * Reuses [PredictCategoryUseCase] with a short timeout and falls back to bilingual
 * Vietnamese/English keyword matching against the user's real categories.
 */
class SuggestCategoryForBankAlertUseCase @Inject constructor(
    private val predictCategoryUseCase: PredictCategoryUseCase,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(
        description: String,
        amount: Double,
        changeType: BalanceChangeType,
        useAiPrediction: Boolean = true
    ): String {
        val txType = if (changeType == BalanceChangeType.CREDIT) "income" else "expense"
        val categories = runCatching { categoryRepository.getAllCategories().first() }
            .getOrDefault(emptyList())
        val typedCategories = categories.filter { it.type.equals(txType, ignoreCase = true) }
            .ifEmpty { categories }

        val categoryNames = typedCategories.map { it.name }

        if (useAiPrediction && description.trim().length >= 3 && categoryNames.isNotEmpty()) {
            val recentTxs = runCatching { transactionRepository.getRecentTransactions(15).first() }
                .getOrDefault(emptyList())
            val aiMatch = withTimeoutOrNull(2_000L) {
                runCatching {
                    predictCategoryUseCase(
                        rawDescription = description,
                        amount = amount,
                        recentTransactions = recentTxs,
                        availableCategories = categoryNames
                    )
                }.getOrNull()
            }
            if (!aiMatch.isNullOrBlank()) {
                val valid = categoryNames.firstOrNull { it.equals(aiMatch, ignoreCase = true) }
                if (valid != null) return valid
            }
        }

        return matchByKeywords(
            text = description.lowercase(Locale.ROOT),
            txType = txType,
            availableCategories = typedCategories
        )
    }

    internal fun matchByKeywords(
        text: String,
        txType: String,
        availableCategories: List<Category>
    ): String {
        val direct = availableCategories.firstOrNull { text.contains(it.name.lowercase(Locale.ROOT)) }
        if (direct != null) return direct.name

        val keywordGroups = if (txType == "income") {
            listOf(
                listOf("luong", "lương", "salary", "payroll", "thuong", "thưởng", "bonus") to
                    listOf("salary", "lương", "thu nhập", "thưởng"),
                listOf("hoan tien", "hoàn tiền", "refund", "cashback", "lai", "lãi") to
                    listOf("other", "khác", "hoàn", "lãi", "gift", "salary")
            )
        } else {
            listOf(
                listOf("grab", "be ", "gojek", "taxi", "xang", "xăng", "petrolimex", "bus", "parking", "gui xe") to
                    listOf("transport", "di chuyển", "đi lại", "xe"),
                listOf("shopee", "lazada", "tiki", "sendo", "uniqlo", "zara", "mua sam", "mua sắm") to
                    listOf("shop", "mua sắm"),
                listOf("evn", "dien", "điện", "nuoc", "nước", "viettel", "vnpt", "fpt", "internet", "wifi", "netflix", "spotify", "tien nha", "tiền nhà") to
                    listOf("bill", "utilit", "hóa đơn", "tiện ích", "sinh hoạt", "nhà"),
                listOf("highlands", "starbucks", "phuc long", "cafe", "coffee", "tra sua", "trà sữa", "com ", "cơm", "pho", "phở", "bun", "bún", "an ", "ăn", "food", "kfc", "lotteria") to
                    listOf("food", "ăn", "uống", "dining", "coffee", "ẩm thực"),
                listOf("vinmart", "winmart", "coopmart", "bach hoa", "bách hóa", "sieu thi", "siêu thị", "grocer") to
                    listOf("grocer", "siêu thị", "chợ", "ăn"),
                listOf("benh vien", "bệnh viện", "nha khoa", "pharmacy", "nha thuoc", "nhà thuốc", "hospital") to
                    listOf("health", "sức khỏe", "y tế")
            )
        }

        for ((triggers, categoryHints) in keywordGroups) {
            if (triggers.any { text.contains(it) }) {
                for (hint in categoryHints) {
                    val matched = availableCategories.firstOrNull {
                        it.name.contains(hint, ignoreCase = true)
                    }
                    if (matched != null) return matched.name
                }
                return when (categoryHints.first()) {
                    "transport" -> "Transportation"
                    "shop" -> "Shopping"
                    "bill" -> "Bills & Utilities"
                    "food" -> "Food & Drinks"
                    "grocer" -> "Groceries"
                    "health" -> "Healthcare"
                    "salary" -> "Salary"
                    else -> "Other"
                }
            }
        }

        return availableCategories.firstOrNull()?.name
            ?: if (txType == "income") "Salary" else "General"
    }
}
