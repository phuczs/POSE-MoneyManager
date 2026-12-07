package com.example.moneymanager.domain.usecase.transaction

import com.example.moneymanager.data.model.AiTransactionData
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.repository.AiServiceRepository
import com.example.moneymanager.domain.usecase.category.GetAllCategoriesUseCase
import com.example.moneymanager.util.PromptUtils
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject

/**
 * Shared use case for quick-adding transactions from natural language, 1-tap widget presets,
 * or lightweight overlays. Tries AI extraction when [preferAi] is true and falls back to the
 * deterministic local parser [PromptUtils.parseQuickAddFallback].
 */
class QuickAddTransactionUseCase @Inject constructor(
    private val addTransactionUseCase: AddTransactionUseCase,
    private val getAllCategoriesUseCase: GetAllCategoriesUseCase,
    private val aiServiceRepository: AiServiceRepository
) {
    private val gson = Gson()

    suspend fun addNaturalLanguage(
        input: String,
        preferAi: Boolean = true
    ): Result<Transaction> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Quick add input cannot be blank"))
        }

        val categories = loadCategoriesSafe()
        var candidate: Transaction? = null

        if (preferAi) {
            candidate = tryAiExtract(trimmed, categories)
        }
        if (candidate == null) {
            candidate = PromptUtils.parseQuickAddFallback(trimmed, categories)
        }

        if (candidate == null || candidate.amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Unable to parse transaction input"))
        }

        return addTransactionUseCase(candidate)
    }

    suspend fun addPreset(
        amount: Double,
        description: String,
        categoryKeywords: List<String>,
        type: String = "expense"
    ): Result<Transaction> {
        val categories = loadCategoriesSafe()
        val matchedCategory = categories.firstOrNull { cat ->
            cat.type.equals(type, ignoreCase = true) &&
                categoryKeywords.any { kw -> cat.name.contains(kw, ignoreCase = true) }
        } ?: categories.firstOrNull { cat ->
            categoryKeywords.any { kw -> cat.name.contains(kw, ignoreCase = true) }
        } ?: categories.firstOrNull {
            it.type.equals(type, ignoreCase = true)
        } ?: Category(name = categoryKeywords.firstOrNull() ?: "General", type = type)

        val today = LocalDate.now()
        val tx = Transaction(
            amount = amount,
            type = type,
            category = matchedCategory.name,
            description = description,
            date = System.currentTimeMillis(),
            month = today.monthValue,
            year = today.year
        )
        return addTransactionUseCase(tx)
    }

    suspend fun addManual(
        amount: Double,
        type: String,
        category: String,
        description: String
    ): Result<Transaction> {
        val today = LocalDate.now()
        val normalizedCategory = category.ifBlank { "General" }
        val normalizedDesc = description.trim().ifBlank { normalizedCategory }
        val tx = Transaction(
            amount = amount,
            type = type,
            category = normalizedCategory,
            description = normalizedDesc,
            date = System.currentTimeMillis(),
            month = today.monthValue,
            year = today.year
        )
        return addTransactionUseCase(tx)
    }

    private suspend fun loadCategoriesSafe(): List<Category> {
        return try {
            withTimeoutOrNull(2_000L) {
                getAllCategoriesUseCase().first()
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun tryAiExtract(
        input: String,
        categories: List<Category>
    ): Transaction? {
        return try {
            val categoryNames = categories.joinToString(", ") { it.name }
            val prompt = PromptUtils.getQuickAddPrompt(input, categoryNames)
            val result = withTimeoutOrNull(3_500L) {
                aiServiceRepository.queryAi(prompt, jsonMode = true)
            }
            if (result == null || !result.isSuccess) return null

            val aiData = gson.fromJson(result.getOrThrow(), AiTransactionData::class.java)
                ?: return null
            val amount = aiData.amount ?: return null
            if (amount <= 0.0) return null

            val txType = if (aiData.type.equals("income", ignoreCase = true)) "income" else "expense"
            val matchedCategory = categories.firstOrNull {
                it.name.equals(aiData.category, ignoreCase = true)
            }?.name ?: categories.firstOrNull {
                it.type.equals(txType, ignoreCase = true)
            }?.name ?: aiData.category?.takeIf { it.isNotBlank() } ?: "General"

            val today = LocalDate.now()
            Transaction(
                amount = amount,
                type = txType,
                category = matchedCategory,
                description = aiData.description?.takeIf { it.isNotBlank() } ?: input,
                date = System.currentTimeMillis(),
                month = today.monthValue,
                year = today.year
            )
        } catch (_: Exception) {
            null
        }
    }
}
