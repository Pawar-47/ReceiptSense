package com.receiptsense.ui.screens.scanner

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.model.ActivityType
import com.receiptsense.ocr.OcrEngine
import com.receiptsense.ocr.ReceiptParser
import com.receiptsense.scanner.ReceiptFileStore
import com.receiptsense.scanner.ScanSession
import com.receiptsense.scanner.StoredFile
import com.receiptsense.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ScannerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val fileStore: ReceiptFileStore,
    private val ocrEngine: OcrEngine,
    private val scanSession: ScanSession,
    private val purchaseRepository: PurchaseRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    companion object {
        /** A longer receipt is read page by page; three pages hold every normal receipt. */
        private const val MAX_OCR_PAGES = 3
    }

    val targetPurchaseId: Long = savedStateHandle.get<Long>(Routes.ARG_PURCHASE_ID) ?: 0L

    data class UiState(
        val attachToPurchaseId: Long = 0L,
        val targetPurchaseTitle: String? = null,
        val busy: Boolean = false,
        val message: String? = null,
        val ready: Boolean = false,
        val attached: Boolean = false,
        val duplicateOfId: Long? = null,
        val duplicateTitle: String? = null,
    )

    private val _state = MutableStateFlow(UiState(attachToPurchaseId = targetPurchaseId))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        if (targetPurchaseId > 0L) {
            viewModelScope.launch {
                val purchase = purchaseRepository.getPurchase(targetPurchaseId)
                _state.value = _state.value.copy(targetPurchaseTitle = purchase?.title)
            }
        }
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun reportUnavailable(message: String) {
        _state.value = _state.value.copy(busy = false, message = message)
    }

    /**
     * Copies every page into private storage and either attaches them directly to an existing
     * purchase (when [targetPurchaseId] > 0) or runs OCR and hands off to review.
     */
    fun process(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val currentTitle = _state.value.targetPurchaseTitle
        _state.value = UiState(
            attachToPurchaseId = targetPurchaseId,
            targetPurchaseTitle = currentTitle,
            busy = true,
        )
        viewModelScope.launch {
            val settings = settingsRepository.current()
            val startIndex = if (targetPurchaseId > 0L) {
                purchaseRepository.nextPageIndex(targetPurchaseId)
            } else {
                0
            }
            val stored = mutableListOf<StoredFile>()
            uris.forEachIndexed { index, uri ->
                fileStore.save(uri, startIndex + index)?.let { stored += it }
            }
            if (stored.isEmpty()) {
                _state.value = UiState(
                    attachToPurchaseId = targetPurchaseId,
                    targetPurchaseTitle = currentTitle,
                    message = "Those files could not be saved. Try again.",
                )
                return@launch
            }

            if (targetPurchaseId > 0L) {
                stored.forEachIndexed { index, file ->
                    purchaseRepository.addDocument(
                        fileStore.toEntity(targetPurchaseId, startIndex + index, file),
                    )
                }
                val countLabel = if (stored.size == 1) "1 receipt page" else "${stored.size} receipt pages"
                purchaseRepository.recordActivity(
                    purchaseId = targetPurchaseId,
                    type = ActivityType.DOCUMENT_ADDED,
                    title = "Receipt added",
                    detail = countLabel,
                )
                _state.value = UiState(
                    attachToPurchaseId = targetPurchaseId,
                    targetPurchaseTitle = currentTitle,
                    attached = true,
                )
                return@launch
            }

            // Every page matters: on an itemised receipt the total is often on the last page.
            // The copies are read, not the picker's temporary files, so what is read is
            // exactly what is kept — a gallery grant that has expired cannot blank a page.
            val text = buildString {
                uris.take(MAX_OCR_PAGES).forEachIndexed { index, uri ->
                    // The picker's own file is read first, and the copy that is kept is read
                    // when that grant has expired, so a page is never silently lost.
                    val page = ocrEngine.recognizeOrEmpty(uri).ifBlank {
                        stored.getOrNull(index)?.let { file ->
                            ocrEngine.recognizeOrEmpty(
                                Uri.fromFile(fileStore.fileFor(file.relativePath)),
                            )
                        }.orEmpty()
                    }
                    if (page.isNotBlank()) {
                        if (isNotEmpty()) append('\n')
                        append(page)
                    }
                }
            }
            val suggestion = ReceiptParser.parse(text, settings.defaultCurrency)
            scanSession.start(stored, text, suggestion)

            // A photograph taken again, or read again, is still the same receipt.
            val sameReceipt = purchaseRepository.findSameReceipt(
                merchantName = suggestion.merchant.orEmpty(),
                orderNumber = suggestion.orderNumber.orEmpty(),
                purchaseDate = suggestion.date,
                totalMinor = suggestion.totalMinor,
            )
            if (sameReceipt != null) {
                scanSession.update { it.copy(duplicateOfTitle = sameReceipt.title) }
                _state.value = UiState(
                    message = "This receipt is already saved as \"${sameReceipt.title}\".",
                    duplicateOfId = sameReceipt.id,
                    duplicateTitle = sameReceipt.title,
                )
                return@launch
            }

            // The same file saved twice, even when nothing could be read from it.
            var duplicate: com.receiptsense.data.db.entity.ReceiptDocumentEntity? = null
            for (file in stored) {
                val found = purchaseRepository.findByHash(file.sha256)
                if (found != null) {
                    duplicate = found
                    break
                }
            }
            if (duplicate != null) {
                // The same page already lives on a purchase: offer that one instead of a second
                // copy, exactly as a receipt read twice does.
                val saved = "Purchase #${duplicate.purchaseId}"
                scanSession.update { it.copy(duplicateOfTitle = saved) }
                _state.value = UiState(
                    message = "This page is already saved as \"$saved\".",
                    duplicateOfId = duplicate.purchaseId,
                    duplicateTitle = saved,
                )
                return@launch
            }
            _state.value = UiState(ready = true)
        }
    }

    /** Saves the receipt even though one looking the same is already in the vault. */
    fun saveAnyway() {
        scanSession.update { it.copy(duplicateOfTitle = null) }
        _state.value = UiState(ready = true)
    }

    /** Don't add this receipt: the scan is discarded and the entry screen comes back. */
    fun cancelDuplicate() {
        scanSession.clear()
        _state.value = UiState()
    }
}
