package com.receiptsense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.model.AppSettings
import com.receiptsense.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val deadlineRepository: DeadlineRepository,
) : ViewModel() {

    data class UiState(
        val ready: Boolean = false,
        val settings: AppSettings = AppSettings(),
    )

    val state: StateFlow<UiState> = settingsRepository.settings
        .map { UiState(ready = true, settings = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UiState(),
        )

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    fun openFromDeadlineNotification(deadlineId: Long) {
        if (deadlineId <= 0L) return
        viewModelScope.launch {
            val deadline = deadlineRepository.get(deadlineId)
            _pendingRoute.value = if (deadline != null) {
                Routes.purchase(deadline.purchaseId)
            } else {
                Routes.DEADLINES
            }
        }
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }
}
