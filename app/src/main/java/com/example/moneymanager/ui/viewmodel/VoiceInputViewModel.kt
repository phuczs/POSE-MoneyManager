package com.example.moneymanager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.parser.ParsedVoiceTransaction
import com.example.moneymanager.domain.parser.VoiceTransactionParser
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
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

sealed interface VoiceInputUiState {
    data object Idle : VoiceInputUiState
    data object Parsing : VoiceInputUiState
    data class Parsed(val data: ParsedVoiceTransaction) : VoiceInputUiState
    data class Error(val message: String) : VoiceInputUiState
}

@HiltViewModel
class VoiceInputViewModel @Inject constructor(
    private val voiceParser: VoiceTransactionParser,
    private val predictCategoryUseCase: PredictCategoryUseCase,
    private val getCategoriesByTypeUseCase: GetCategoriesByTypeUseCase,
    private val getAllTransactionsUseCase: GetAllTransactionsUseCase,
    private val addTransactionUseCase: AddTransactionUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<VoiceInputUiState>(VoiceInputUiState.Idle)
    val uiState: StateFlow<VoiceInputUiState> = _uiState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun processTranscript(transcript: String) {
        if (transcript.isBlank()) {
            _uiState.value = VoiceInputUiState.Idle
            return
        }
        viewModelScope.launch {
            _uiState.value = VoiceInputUiState.Parsing
            val baseParsed = withContext(Dispatchers.Default) {
                voiceParser.parse(transcript)
            }
            val matchedCategory = resolveCategory(baseParsed)
            _uiState.value = VoiceInputUiState.Parsed(
                baseParsed.copy(category = matchedCategory)
            )
        }
    }

    private suspend fun resolveCategory(parsed: ParsedVoiceTransaction): String {
        val availableCategories = runCatching {
            withTimeoutOrNull(1_500L) {
                getCategoriesByTypeUseCase(parsed.type).firstOrNull()
            }?.map { it.name }?.filter { it.isNotBlank() }
        }.getOrNull().orEmpty()

        if (availableCategories.isEmpty()) return parsed.category

        val recentTxs = runCatching {
            withTimeoutOrNull(1_500L) {
                getAllTransactionsUseCase().firstOrNull()
            }?.take(15)
        }.getOrNull().orEmpty()

        val aiCategory = withTimeoutOrNull(4_000L) {
            runCatching {
                predictCategoryUseCase(
                    rawDescription = parsed.description,
                    amount = parsed.amount,
                    recentTransactions = recentTxs,
                    availableCategories = availableCategories
                )
            }.getOrNull()
        }

        val isGenericFallback = aiCategory.equals("General", ignoreCase = true) &&
                !parsed.category.equals("Khác", ignoreCase = true)

        if (!aiCategory.isNullOrBlank() && !isGenericFallback) {
            availableCategories.firstOrNull { it.equals(aiCategory, ignoreCase = true) }
                ?.let { return it }
        }

        val synonyms = mapOf(
            "Ăn uống" to listOf("ăn uống", "food", "dining", "drink", "beverage"),
            "Mua sắm" to listOf("mua sắm", "shopping", "grocery"),
            "Di chuyển" to listOf("di chuyển", "transport", "travel"),
            "Sức khỏe" to listOf("sức khỏe", "health", "medical", "fitness"),
            "Giải trí" to listOf("giải trí", "entertainment"),
            "Hóa đơn" to listOf("hóa đơn", "bills", "utilities"),
            "Lương" to listOf("lương", "salary"),
            "Thưởng" to listOf("thưởng", "bonus"),
            "Thu nhập khác" to listOf("thu nhập khác", "other income", "khác", "other", "general"),
            "Khác" to listOf("khác", "other", "general")
        )
        val matchKeys = synonyms[parsed.category] ?: listOf(parsed.category.lowercase(Locale.ROOT))
        availableCategories.firstOrNull { cat ->
            val lower = cat.lowercase(Locale.ROOT)
            matchKeys.any { key -> lower.contains(key) }
        }?.let { return it }

        return parsed.category.ifBlank { availableCategories.first() }
    }

    fun saveTransaction(
        amount: Double,
        type: String,
        category: String,
        description: String,
        onSaved: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (amount <= 0.0) {
            onError("INVALID_AMOUNT")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val tx = Transaction(
                amount = amount,
                type = type,
                category = category.ifBlank { "Other" },
                description = description.trim(),
                date = now,
                month = cal.get(Calendar.MONTH) + 1,
                year = cal.get(Calendar.YEAR)
            )
            val result = addTransactionUseCase(tx)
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
        _uiState.value = VoiceInputUiState.Idle
    }
}