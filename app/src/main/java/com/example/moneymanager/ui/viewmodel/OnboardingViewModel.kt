package com.example.moneymanager.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.moneymanager.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val currentLanguage: StateFlow<String> = settingsRepository.currentLanguage
    val selectedCurrency: StateFlow<String> = settingsRepository.selectedCurrency

    fun setLanguage(code: String) {
        settingsRepository.setLanguage(code)
    }

    fun setCurrency(currencyCode: String) {
        settingsRepository.setCurrency(currencyCode)
    }

    fun completeOnboarding() {
        settingsRepository.setOnboardingCompleted(true)
    }
}
