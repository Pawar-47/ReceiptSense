package com.receiptsense.ui.screens.pro

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.billing.BillingManager
import com.receiptsense.billing.BillingState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ProViewModel @Inject constructor(
    private val billingManager: BillingManager,
) : ViewModel() {

    data class UiState(val billing: BillingState = BillingState.Loading)

    val state: StateFlow<UiState> = billingManager.state
        .map { UiState(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState(),
        )

    fun refresh() = billingManager.refresh()

    fun purchase(activity: Activity, productId: String) = billingManager.purchase(activity, productId)

    fun restore() = billingManager.restore()
}
