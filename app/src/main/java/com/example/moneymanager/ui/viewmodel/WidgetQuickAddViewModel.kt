package com.example.moneymanager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.usecase.auth.GetCurrentUserUseCase
import com.example.moneymanager.domain.usecase.category.GetAllCategoriesUseCase
import com.example.moneymanager.domain.usecase.transaction.QuickAddTransactionUseCase
import com.example.moneymanager.util.PromptUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WidgetQuickAddUiState {
    data object Idle : WidgetQuickAddUiState
    data object Saving : WidgetQuickAddUiState
    data class Success(val transaction: Transaction) : WidgetQuickAddUiState
    data class Error(val message: String) : WidgetQuickAddUiState
}

@HiltViewModel
class WidgetQuickAddViewModel @Inject constructor(
    private val quickAddTransactionUseCase: QuickAddTransactionUseCase,
    getAllCategoriesUseCase: GetAllCategoriesUseCase,
    settingsRepository: SettingsRepository,
    getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    val categories: StateFlow<List<Category>> = getAllCategoriesUseCase()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currentLanguage = settingsRepository.currentLanguage
    val selectedCurrency = settingsRepository.selectedCurrency
    val themeMode = settingsRepository.themeMode
    val accentColorHex = settingsRepository.accentColorHex

    val isAuthenticated: StateFlow<Boolean> = getCurrentUserUseCase()
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = getCurrentUserUseCase.currentUserSnapshot != null
        )

    private val _uiState = MutableStateFlow<WidgetQuickAddUiState>(WidgetQuickAddUiState.Idle)
    val uiState: StateFlow<WidgetQuickAddUiState> = _uiState.asStateFlow()

    fun previewSmartInput(input: String): Transaction? {
        if (input.isBlank()) return null
        return PromptUtils.parseQuickAddFallback(input, categories.value)
    }

    fun clearError() {
        if (_uiState.value is WidgetQuickAddUiState.Error) {
            _uiState.value = WidgetQuickAddUiState.Idle
        }
    }

    fun submitSmart(input: String) {
        val isVi = currentLanguage.value.equals("vi", ignoreCase = true)
        if (input.isBlank()) {
            _uiState.value = WidgetQuickAddUiState.Error(
                if (isVi) "Hãy nhập giao dịch, ví dụ: Ăn trưa 45k" else "Enter an entry, e.g. Lunch $12"
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = WidgetQuickAddUiState.Saving
            quickAddTransactionUseCase.addNaturalLanguage(input, preferAi = true)
                .onSuccess { tx ->
                    _uiState.value = WidgetQuickAddUiState.Success(tx)
                }
                .onFailure {
                    _uiState.value = WidgetQuickAddUiState.Error(
                        if (isVi) "Không hiểu nội dung. Thử 'Cafe 25k' hoặc 'Lương 15tr'"
                        else "Could not parse. Try 'Coffee \$5' or 'Lunch 45k'"
                    )
                }
        }
    }

    fun submitManual(
        amountRaw: String,
        type: String,
        categoryName: String,
        note: String
    ) {
        val isVi = currentLanguage.value.equals("vi", ignoreCase = true)
        val parsedAmount = parseFlexibleAmount(amountRaw)
        if (parsedAmount == null || parsedAmount <= 0.0) {
            _uiState.value = WidgetQuickAddUiState.Error(
                if (isVi) "Số tiền không hợp lệ" else "Please enter a valid positive amount"
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = WidgetQuickAddUiState.Saving
            quickAddTransactionUseCase.addManual(
                amount = parsedAmount,
                type = type,
                category = categoryName,
                description = note
            ).onSuccess { tx ->
                _uiState.value = WidgetQuickAddUiState.Success(tx)
            }.onFailure { err ->
                _uiState.value = WidgetQuickAddUiState.Error(
                    err.message ?: if (isVi) "Không thể lưu giao dịch" else "Failed to save transaction"
                )
            }
        }
    }

    companion object {
        fun parseFlexibleAmount(raw: String): Double? {
            val cleaned = raw.trim()
                .lowercase()
                .replace(" ", "")
                .replace(",", ".")
            if (cleaned.isBlank()) return null

            val regex = Regex("""^(\d+(?:\.\d+)?)(k|tr|m|trieu|ng|nghin)?$""")
            val match = regex.matchEntire(cleaned) ?: return cleaned.toDoubleOrNull()
            val number = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = match.groupValues[2]
            val multiplier = when (unit) {
                "k", "ng", "nghin" -> 1_000.0
                "tr", "m", "trieu" -> 1_000_000.0
                else -> 1.0
            }
            return number * multiplier
        }
    }
}
