package com.example.moneymanager.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.domain.model.ReceiptData
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.parser.ReceiptParserEngine
import com.example.moneymanager.domain.repository.ReceiptScannerService
import com.example.moneymanager.domain.usecase.ai.PredictCategoryUseCase
import com.example.moneymanager.domain.usecase.category.GetCategoriesByTypeUseCase
import com.example.moneymanager.domain.usecase.transaction.AddTransactionUseCase
import com.example.moneymanager.domain.usecase.transaction.GetAllTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

sealed interface ReceiptScanUiState {
    data object Idle : ReceiptScanUiState
    data class Scanning(val imageUri: Uri) : ReceiptScanUiState
    data class Success(
        val receipt: ReceiptData,
        val jsonString: String,
        val imageUri: Uri
    ) : ReceiptScanUiState
    data class Error(val message: String, val isNoText: Boolean = false) : ReceiptScanUiState
}

@HiltViewModel
class ReceiptScannerViewModel @Inject constructor(
    private val scannerService: ReceiptScannerService,
    private val parserEngine: ReceiptParserEngine,
    private val predictCategoryUseCase: PredictCategoryUseCase,
    private val getCategoriesByTypeUseCase: GetCategoriesByTypeUseCase,
    private val getAllTransactionsUseCase: GetAllTransactionsUseCase,
    private val addTransactionUseCase: AddTransactionUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReceiptScanUiState>(ReceiptScanUiState.Idle)
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun scanImage(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = ReceiptScanUiState.Scanning(uri)
            val scanResult = withContext(Dispatchers.Default) {
                scannerService.scanReceipt(uri)
            }
            scanResult.fold(
                onSuccess = { parsed ->
                    val enrichedCategory = resolveBestCategory(parsed)
                    val finalReceipt = parsed.copy(category = enrichedCategory)
                    val json = parserEngine.toJson(finalReceipt)
                    _uiState.value = ReceiptScanUiState.Success(
                        receipt = finalReceipt,
                        jsonString = json,
                        imageUri = uri
                    )
                },
                onFailure = { error ->
                    val isNoText = error.message == "NO_TEXT_DETECTED"
                    _uiState.value = ReceiptScanUiState.Error(
                        message = error.message.orEmpty(),
                        isNoText = isNoText
                    )
                }
            )
        }
    }

    private suspend fun resolveBestCategory(receipt: ReceiptData): String {
        val availableCategories = runCatching {
            withTimeoutOrNull(1_500L) {
                getCategoriesByTypeUseCase("expense").firstOrNull()
            }?.map { it.name }?.filter { it.isNotBlank() }
        }.getOrNull().orEmpty()

        if (availableCategories.isEmpty()) return receipt.category

        // 1. Direct or synonym match first (fast, avoids a redundant second Gemini API call)
        matchCategoryLocally(receipt.category, availableCategories)?.let { return it }

        // 2. Only call PredictCategoryUseCase if confidence is low (e.g., offline ML Kit fallback)
        if (receipt.confidenceScore < 0.8f) {
            val recentTxs = runCatching {
                withTimeoutOrNull(1_500L) {
                    getAllTransactionsUseCase().firstOrNull()
                }?.take(15)
            }.getOrNull().orEmpty()

            val descriptionHint = buildString {
                append(receipt.merchantName)
                if (receipt.items.isNotEmpty()) {
                    append(" ")
                    append(receipt.items.take(3).joinToString(" ") { it.name })
                }
            }.trim().ifBlank {
                receipt.rawText.lines().take(4).joinToString(" ").take(120)
            }

            val aiCategory = withTimeoutOrNull(4_500L) {
                runCatching {
                    predictCategoryUseCase(
                        rawDescription = descriptionHint,
                        amount = receipt.totalAmount,
                        recentTransactions = recentTxs,
                        availableCategories = availableCategories
                    )
                }.getOrNull()
            }

            val isGenericFallback = aiCategory.equals("General", ignoreCase = true) &&
                    receipt.category.isNotBlank() &&
                    !receipt.category.equals("Khác", ignoreCase = true)

            if (!aiCategory.isNullOrBlank() && !isGenericFallback) {
                matchCategoryLocally(aiCategory, availableCategories)?.let { return it }
            }
        }

        return receipt.category.ifBlank { availableCategories.first() }
    }

    private fun matchCategoryLocally(rawCategory: String, availableCategories: List<String>): String? {
        if (rawCategory.isBlank()) return null

        availableCategories.firstOrNull { it.equals(rawCategory, ignoreCase = true) }
            ?.let { return it }

        val synonyms = mapOf(
            "Ăn uống" to listOf("ăn uống", "food", "dining", "drink", "beverage", "restaurant", "cafe"),
            "Mua sắm" to listOf("mua sắm", "shopping", "grocery", "groceries", "store"),
            "Di chuyển" to listOf("di chuyển", "transport", "transportation", "travel", "grab", "fuel"),
            "Sức khỏe" to listOf("sức khỏe", "health", "medical", "fitness", "pharmacy"),
            "Giải trí" to listOf("giải trí", "entertainment", "movie", "game"),
            "Hóa đơn" to listOf("hóa đơn", "bills", "utilities", "electric", "water", "internet"),
            "Khác" to listOf("khác", "other", "general")
        )
        val matchKeys = synonyms[rawCategory] ?: listOf(rawCategory.lowercase(Locale.ROOT))
        return availableCategories.firstOrNull { cat ->
            val lower = cat.lowercase(Locale.ROOT)
            matchKeys.any { key -> lower.contains(key) }
        }
    }

    fun saveReceiptImmediately(
        receipt: ReceiptData,
        onSaved: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (receipt.totalAmount <= 0.0) {
            onError("INVALID_AMOUNT")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val dateMillis = parseReceiptDateToMillis(receipt.date)
            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
            val description = buildString {
                if (receipt.merchantName.isNotBlank()) append(receipt.merchantName)
                if (receipt.items.isNotEmpty()) {
                    if (isNotEmpty()) append(" - ")
                    append(receipt.items.take(3).joinToString(", ") { it.name })
                }
            }.ifBlank { "Receipt" }

            val transaction = Transaction(
                amount = receipt.totalAmount,
                type = receipt.type.ifBlank { "expense" },
                category = receipt.category.ifBlank { "Other" },
                description = description,
                date = dateMillis,
                month = cal.get(Calendar.MONTH) + 1,
                year = cal.get(Calendar.YEAR)
            )
            val result = addTransactionUseCase(transaction)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    resetState()
                    onSaved()
                },
                onFailure = { e ->
                    onError(e.message ?: "Save failed")
                }
            )
        }
    }

    fun resetState() {
        _uiState.value = ReceiptScanUiState.Idle
    }

    companion object {
        fun parseReceiptDateToMillis(dateStr: String): Long {
            val trimmed = dateStr.trim()
            if (trimmed.isBlank()) return System.currentTimeMillis()
            val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy")
            for (pattern in patterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                    val parsed = sdf.parse(trimmed)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
            return System.currentTimeMillis()
        }
    }
}