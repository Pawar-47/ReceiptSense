package com.receiptsense.ui.screens.ocr

import androidx.lifecycle.ViewModel
import com.receiptsense.core.util.Money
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

    /** Correct the extracted product before it is mapped into persistent item records. */
    fun updateItemName(index: Int, value: String) = scanSession.update { draft ->
        val previous = draft.items.getOrNull(index)?.name
        val updated = draft.items.mapIndexed { i, item -> if (i == index) item.copy(name = value) else item }
        draft.copy(
            title = if (draft.items.size == 1 && draft.title == previous) value else draft.title,
            items = updated,
        )
    }

    fun updateItemQuantity(index: Int, value: String) = scanSession.update { draft ->
        val quantity = value.toIntOrNull()?.takeIf { it in 1..9999 }
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) item.copy(quantity = quantity) else item })
    }

    fun updateItemTotal(index: Int, value: String) = scanSession.update { draft ->
        val total = Money.parseToMinor(value, draft.currencyCode)
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) item.copy(totalMinor = total) else item })
    }

    fun updateItemWarrantyEnd(index: Int, value: String) = scanSession.update { draft ->
        val date = value.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) item.copy(warrantyEnd = date) else item })
    }

    fun updateItemReturnBy(index: Int, value: String) = scanSession.update { draft ->
        val date = value.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) item.copy(returnBy = date) else item })
    }

    fun updateItemExchangeBy(index: Int, value: String) = scanSession.update { draft ->
        val date = value.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        draft.copy(items = draft.items.mapIndexed { i, item -> if (i == index) item.copy(exchangeBy = date) else item })
    }

    fun discard() = scanSession.clear()
}
