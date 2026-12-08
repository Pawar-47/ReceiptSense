package com.receiptsense.ui.screens.ocr

import androidx.lifecycle.ViewModel
import com.receiptsense.domain.intelligence.OfflineDictionaries
import com.receiptsense.scanner.ScanSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class OcrReviewViewModel @Inject constructor(
    private val scanSession: ScanSession,
) : ViewModel() {

    val draft: StateFlow<ScanSession.Draft> = scanSession.draft

    val categoryOptions: List<String> = OfflineDictionaries.canonicalCategories.map { it.name }

    fun setTitle(value: String) = scanSession.update { it.copy(title = value) }

    fun setMerchant(value: String) = scanSession.update { it.copy(merchant = value) }

    fun setDate(value: String) = scanSession.update { it.copy(dateText = value) }

    fun setTotal(value: String) = scanSession.update { it.copy(totalText = value) }

    fun setCurrency(value: String) = scanSession.update { it.copy(currencyCode = value) }

    fun setOrderNumber(value: String) = scanSession.update { it.copy(orderNumber = value) }

    fun setCategoryName(value: String) = scanSession.update { it.copy(suggestedCategoryName = value) }

    fun discard() = scanSession.clear()
}
