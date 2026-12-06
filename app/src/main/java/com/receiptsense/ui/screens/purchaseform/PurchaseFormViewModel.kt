package com.receiptsense.ui.screens.purchaseform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.WarrantyType
import com.receiptsense.domain.security.AppLockSession
import com.receiptsense.scanner.ReceiptFileStore
import com.receiptsense.scanner.ScanSession
import com.receiptsense.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class PurchaseFormViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository,
    private val deadlineRepository: DeadlineRepository,
    private val protectionRepository: ProtectionRepository,
    private val categoryDao: CategoryDao,
    private val settingsRepository: SettingsRepository,
    private val scanSession: ScanSession,
    private val fileStore: ReceiptFileStore,
    private val appLockSession: AppLockSession,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {

    companion object {
        const val FREE_PURCHASE_LIMIT = 30
    }

    data class ItemRow(
        val key: Int,
        val id: Long = 0L,
        val name: String = "",
        val quantity: Double = 1.0,
        val amountText: String = "",
    )

    data class UiState(
        val loading: Boolean = true,
        val isEditing: Boolean = false,
        val purchaseId: Long = 0,
        val title: String = "",
        val merchant: String = "",
        val purchaseDate: LocalDate = LocalDate.now(),
        val amountText: String = "",
        val currency: String = "USD",
        val categoryId: Long? = null,
        val serialNumber: String = "",
        val orderNumber: String = "",
        val notes: String = "",
        val returnDate: LocalDate? = null,
        val warrantyEndDate: LocalDate? = null,
        val items: List<ItemRow> = emptyList(),
        val ocrText: String = "",
        val categories: List<CategoryEntity> = emptyList(),
        val duplicateOfId: Long? = null,
        val duplicateTitle: String? = null,
        val error: String? = null,
        val savedId: Long? = null,
        val saving: Boolean = false,
        val showProUpsell: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState(purchaseDate = LocalDate.now(clock)))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var nextItemKey = 1
    private var initialReturnDate: LocalDate? = null
    private var initialWarrantyEndDate: LocalDate? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepository.current()
            val categories = categoryDao.getAll()
            val id = savedStateHandle.get<Long>(Routes.ARG_PURCHASE_ID) ?: 0L
            if (id > 0) {
                val draft = purchaseRepository.getDraft(id)
                val existingDeadlines = deadlineRepository.forPurchase(id)
                val existingWarranties = protectionRepository.observeWarranties(id).first()

                val loadedReturnDate = existingDeadlines
                    .filter { it.type == DeadlineType.RETURN && it.status == DeadlineStatus.ACTIVE }
                    .minByOrNull { it.dueDate }
                    ?.dueDate
                val loadedWarrantyEnd = existingWarranties
                    .mapNotNull { it.endDate }
                    .maxOrNull()
                    ?: existingDeadlines
                        .filter {
                            (it.type == DeadlineType.WARRANTY || it.type == DeadlineType.EXTENDED_WARRANTY) &&
                                it.status == DeadlineStatus.ACTIVE
                        }
                        .maxByOrNull { it.dueDate }
                        ?.dueDate
                initialReturnDate = loadedReturnDate
                initialWarrantyEndDate = loadedWarrantyEnd

                _state.value = _state.value.copy(
                    loading = false,
                    isEditing = true,
                    purchaseId = id,
                    title = draft.title,
                    merchant = draft.merchantName,
                    purchaseDate = draft.purchaseDate,
                    amountText = Money.formatInput(draft.totalAmountMinor, draft.currencyCode),
                    currency = draft.currencyCode,
                    categoryId = draft.categoryId,
                    serialNumber = draft.serialNumber,
                    orderNumber = draft.orderNumber,
                    notes = draft.notes,
                    returnDate = loadedReturnDate,
                    warrantyEndDate = loadedWarrantyEnd,
                    ocrText = draft.ocrText,
                    items = draft.items.map { item ->
                        nextItemKey += 1
                        ItemRow(
                            key = nextItemKey,
                            id = item.id,
                            name = item.name,
                            quantity = item.quantity,
                            amountText = Money.formatInput(item.totalMinor, draft.currencyCode),
                        )
                    },
                    categories = categories,
                )
            } else {
                val scan = scanSession.draft.value
                val scannedCurrency = scan.currencyCode.ifBlank { settings.defaultCurrency }
                _state.value = _state.value.copy(
                    loading = false,
                    currency = scannedCurrency,
                    categories = categories,
                    title = scan.title,
                    merchant = scan.merchant,
                    amountText = scan.totalText,
                    purchaseDate = parseDate(scan.dateText) ?: _state.value.purchaseDate,
                    serialNumber = scan.serialNumber,
                    orderNumber = scan.orderNumber,
                    returnDate = parseDate(scan.returnText),
                    warrantyEndDate = parseDate(scan.warrantyText),
                    items = scan.items.map { item ->
                        nextItemKey += 1
                        ItemRow(
                            key = nextItemKey,
                            name = item.name,
                            quantity = (item.quantity ?: 1).toDouble(),
                            amountText = item.totalMinor
                                ?.let { minor -> Money.formatInput(minor, scannedCurrency) }
                                .orEmpty(),
                        )
                    },
                    ocrText = scan.ocrText,
                )
            }
        }
    }

    fun setTitle(value: String) = update { it.copy(title = value, error = null) }
    fun setMerchant(value: String) = update { it.copy(merchant = value) }
    fun setAmount(value: String) = update { it.copy(amountText = value, error = null) }
    fun setCurrency(value: String) = update { it.copy(currency = value) }
    fun setCategory(value: Long?) = update { it.copy(categoryId = value) }
    fun setSerial(value: String) = update { it.copy(serialNumber = value) }
    fun setOrderNumber(value: String) = update { it.copy(orderNumber = value) }
    fun setNotes(value: String) = update { it.copy(notes = value) }
    fun setPurchaseDate(value: LocalDate) = update { it.copy(purchaseDate = value) }
    fun setReturnDate(value: LocalDate?) = update { it.copy(returnDate = value) }
    fun setWarrantyEnd(value: LocalDate?) = update { it.copy(warrantyEndDate = value) }
    fun dismissProUpsell() = update { it.copy(showProUpsell = false) }

    fun addItem() {
        nextItemKey += 1
        update { it.copy(items = it.items + ItemRow(key = nextItemKey)) }
    }

    fun updateItem(key: Int, name: String, amountText: String) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(name = name, amountText = amountText) else it
            },
        )
    }

    fun removeItem(key: Int) = update { current ->
        current.copy(items = current.items.filterNot { it.key == key })
    }

    private var keepDuplicate = false

    fun requestSave() {
        appLockSession.runWhenUnlocked { save() }
    }

    fun saveDuplicateAnyway() {
        keepDuplicate = true
        update { it.copy(duplicateOfId = null, duplicateTitle = null) }
        requestSave()
    }

    fun dismissDuplicate() {
        update { it.copy(duplicateOfId = null, duplicateTitle = null) }
    }

    fun save() {
        val current = _state.value
        if (current.saving || current.savedId != null) return
        if (current.title.isBlank()) {
            update { it.copy(error = "Give this purchase a name so you can find it later.") }
            return
        }
        val amountMinor = if (current.amountText.isBlank()) {
            0L
        } else {
            Money.parseToMinor(current.amountText, current.currency)
                ?: run {
                    update { it.copy(error = "That amount could not be read. Try something like 129.99.") }
                    return
                }
        }

        update { it.copy(error = null) }
        viewModelScope.launch {
            try {
                if (!current.isEditing && !keepDuplicate) {
                    val same = purchaseRepository.findSameReceipt(
                        merchantName = current.merchant,
                        orderNumber = current.orderNumber,
                        purchaseDate = current.purchaseDate,
                        totalMinor = amountMinor,
                    )
                    if (same != null && same.id != current.purchaseId) {
                        update {
                            it.copy(duplicateOfId = same.id, duplicateTitle = same.title, error = null)
                        }
                        return@launch
                    }
                }

                update { it.copy(saving = true, error = null) }
                val settings = settingsRepository.current()
                if (!current.isEditing && !settings.proEntitled &&
                    purchaseRepository.count() >= FREE_PURCHASE_LIMIT
                ) {
                    update {
                        it.copy(
                            saving = false,
                            showProUpsell = true,
                            error = "The free plan holds $FREE_PURCHASE_LIMIT purchases. " +
                                "Upgrade to ReceiptSense Pro for unlimited purchases.",
                        )
                    }
                    return@launch
                }

                val itemDrafts = current.items
                    .filter { it.name.isNotBlank() }
                    .map { item ->
                        val parsedMinor = Money.parseToMinor(item.amountText, current.currency) ?: 0L
                        val unitMinor = if (item.quantity > 0.0 && item.quantity != 1.0) {
                            (parsedMinor / item.quantity).toLong()
                        } else {
                            parsedMinor
                        }
                        PurchaseRepository.ItemDraft(
                            id = item.id,
                            name = item.name,
                            quantity = item.quantity,
                            totalMinor = parsedMinor,
                            unitPriceMinor = unitMinor,
                        )
                    }

                val draft = PurchaseRepository.Draft(
                    id = current.purchaseId,
                    title = current.title,
                    merchantName = current.merchant,
                    purchaseDate = current.purchaseDate,
                    totalAmountMinor = amountMinor,
                    currencyCode = current.currency,
                    categoryId = current.categoryId,
                    serialNumber = current.serialNumber,
                    orderNumber = current.orderNumber,
                    notes = current.notes,
                    ocrText = current.ocrText,
                    items = itemDrafts,
                )
                val id = purchaseRepository.save(draft)

                if (!current.isEditing) {
                    val savedItems = if (itemDrafts.isEmpty()) {
                        emptyList()
                    } else {
                        purchaseRepository.observeItems(id).first()
                    }
                    if (savedItems.isEmpty()) {
                        current.returnDate?.let { due ->
                            deadlineRepository.create(id, DeadlineType.RETURN, due, current.purchaseDate)
                        }
                        current.warrantyEndDate?.let { end ->
                            protectionRepository.addWarranty(
                                purchaseId = id,
                                type = WarrantyType.MANUFACTURER,
                                provider = current.merchant,
                                startDate = current.purchaseDate,
                                endDate = end,
                                partsCovered = true,
                                labourCovered = true,
                                terms = "",
                                serialNumber = current.serialNumber,
                                notes = "",
                            )
                            deadlineRepository.create(id, DeadlineType.WARRANTY, end, current.purchaseDate)
                        }
                    } else {
                        savedItems.forEach { item ->
                            current.returnDate?.let { due ->
                                deadlineRepository.create(
                                    purchaseId = id,
                                    type = DeadlineType.RETURN,
                                    dueDate = due,
                                    startDate = current.purchaseDate,
                                    purchaseItemId = item.id,
                                )
                            }
                            current.warrantyEndDate?.let { end ->
                                protectionRepository.addWarranty(
                                    purchaseId = id,
                                    type = WarrantyType.MANUFACTURER,
                                    provider = current.merchant,
                                    startDate = current.purchaseDate,
                                    endDate = end,
                                    partsCovered = true,
                                    labourCovered = true,
                                    terms = "",
                                    serialNumber = current.serialNumber,
                                    notes = "",
                                    purchaseItemId = item.id,
                                )
                                deadlineRepository.create(
                                    purchaseId = id,
                                    type = DeadlineType.WARRANTY,
                                    dueDate = end,
                                    startDate = current.purchaseDate,
                                    purchaseItemId = item.id,
                                )
                            }
                        }
                    }
                } else {
                    syncEditedProtectionDates(id, current)
                }

                val scanned = scanSession.draft.value.files
                scanned.forEachIndexed { index, file ->
                    purchaseRepository.addDocument(fileStore.toEntity(id, index, file))
                }
                if (scanned.isNotEmpty()) scanSession.clear()

                keepDuplicate = false
                update { it.copy(saving = false, savedId = id) }
            } catch (failure: Throwable) {
                update {
                    it.copy(
                        saving = false,
                        error = "This purchase could not be saved. Your receipt and what you " +
                            "typed are still here — try Save again.",
                    )
                }
            }
        }
    }

    private suspend fun syncEditedProtectionDates(purchaseId: Long, current: UiState) {
        if (current.returnDate != initialReturnDate) {
            val deadlines = deadlineRepository.forPurchase(purchaseId)
                .filter { it.type == DeadlineType.RETURN && it.status == DeadlineStatus.ACTIVE }
            val targetDate = current.returnDate
            if (targetDate == null) {
                deadlines.forEach { deadlineRepository.delete(it) }
            } else if (deadlines.isEmpty()) {
                deadlineRepository.create(purchaseId, DeadlineType.RETURN, targetDate, current.purchaseDate)
            } else {
                val primary = deadlines.first()
                deadlineRepository.update(primary.copy(dueDate = targetDate))
            }
        }
        if (current.warrantyEndDate != initialWarrantyEndDate) {
            val warranties = protectionRepository.observeWarranties(purchaseId).first()
            val deadlines = deadlineRepository.forPurchase(purchaseId)
                .filter { it.type == DeadlineType.WARRANTY && it.status == DeadlineStatus.ACTIVE }
            val targetEnd = current.warrantyEndDate
            if (targetEnd == null) {
                deadlines.forEach { deadlineRepository.delete(it) }
            } else {
                if (warranties.isEmpty()) {
                    protectionRepository.addWarranty(
                        purchaseId = purchaseId,
                        type = WarrantyType.MANUFACTURER,
                        provider = current.merchant,
                        startDate = current.purchaseDate,
                        endDate = targetEnd,
                        partsCovered = true,
                        labourCovered = true,
                        terms = "",
                        serialNumber = current.serialNumber,
                        notes = "",
                    )
                } else {
                    val primaryWarranty = warranties.first()
                    protectionRepository.updateWarranty(primaryWarranty.copy(endDate = targetEnd))
                }
                if (deadlines.isEmpty()) {
                    deadlineRepository.create(purchaseId, DeadlineType.WARRANTY, targetEnd, current.purchaseDate)
                } else {
                    deadlineRepository.update(deadlines.first().copy(dueDate = targetEnd))
                }
            }
        }
    }

    private fun update(transform: (UiState) -> UiState) {
        _state.value = transform(_state.value)
    }

    private fun parseDate(text: String): LocalDate? =
        if (text.isBlank()) null else runCatching { LocalDate.parse(text) }.getOrNull()
}
