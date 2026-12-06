package com.receiptsense.ui.screens.claims

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Carries an optional purchaseId when navigating from PurchaseDetails -> "Start a claim"
 * so ClaimsScreen opens the New Claim sheet pre-selected for that purchase.
 */
@Singleton
class ClaimStartRequest @Inject constructor() {

    private val _purchaseId = MutableStateFlow<Long?>(null)
    val current: StateFlow<Long?> = _purchaseId.asStateFlow()

    fun set(purchaseId: Long) {
        _purchaseId.value = purchaseId
    }

    fun take(): Long? = _purchaseId.value.also { _purchaseId.value = null }
}
