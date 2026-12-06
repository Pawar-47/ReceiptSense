package com.receiptsense.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    fun finish(name: String, onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.completeOnboarding(name)
            onDone()
        }
    }
}
