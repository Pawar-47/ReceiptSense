package com.receiptsense.scanner

import com.receiptsense.core.util.Money
import com.receiptsense.ocr.ReceiptParser
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Carries what the scanner produced across the scanner -> OCR review -> purchase form
 * screens. Deliberately in memory only: an abandoned scan leaves nothing behind.
 */
@Singleton
class ScanSession @Inject constructor() {

    data class Draft(
        val files: List<StoredFile> = emptyList(),
        val ocrText: String = "",
        val title: String = "",
        val merchant: String = "",
        val dateText: String = "",
        val totalText: String = "",
        val currencyCode: String = "USD",
        val orderNumber: String = "",
        val serialNumber: String = "",
        val returnText: String = "",
        val exchangeText: String = "",
        val warrantyText: String = "",
        val noReturns: Boolean = false,
        val exchangeOnly: Boolean = false,
        val policySummary: String? = null,
        val suggestedCategoryName: String? = null,
        val suggestedSubcategory: String? = null,
        val items: List<ReceiptParser.Item> = emptyList(),
        val repaired: List<String> = emptyList(),
        val warnings: List<String> = emptyList(),
        val duplicateOfTitle: String? = null,
    )

    private val _draft = MutableStateFlow(Draft())
    val draft: StateFlow<Draft> = _draft.asStateFlow()

    fun start(files: List<StoredFile>, ocrText: String, parsed: ReceiptParser.Suggestion) {
        val currency = parsed.currencyCode ?: "USD"
        _draft.value = Draft(
            files = files,
            ocrText = ocrText,
            // A multi-product receipt is a purchase container, not a title for its first item.
            title = when {
                parsed.items.size == 1 -> parsed.items.single().name
                parsed.items.size > 1 -> parsed.merchant?.let { "Purchase at $it" } ?: "Receipt with ${parsed.items.size} items"
                else -> parsed.product.orEmpty()
            },
            merchant = parsed.merchant.orEmpty(),
            dateText = parsed.date?.toString().orEmpty(),
            totalText = parsed.totalMinor?.let { minor ->
                Money.formatInput(minor, currency)
            }.orEmpty(),
            currencyCode = currency,
            orderNumber = parsed.orderNumber.orEmpty(),
            serialNumber = parsed.serialNumber.orEmpty(),
            returnText = parsed.returnBy?.toString().orEmpty(),
            exchangeText = parsed.exchangeBy?.toString().orEmpty(),
            warrantyText = parsed.warrantyEnd?.toString().orEmpty(),
            noReturns = parsed.noReturns,
            exchangeOnly = parsed.exchangeOnly,
            policySummary = parsed.policySummary,
            suggestedCategoryName = parsed.categoryName,
            suggestedSubcategory = parsed.subcategory,
            items = parsed.items,
            repaired = parsed.repaired,
            warnings = parsed.warnings,
        )
    }

    fun update(transform: (Draft) -> Draft) {
        _draft.value = transform(_draft.value)
    }

    fun clear() {
        _draft.value = Draft()
    }
}
