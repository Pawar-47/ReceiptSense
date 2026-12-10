package com.receiptsense.ui.screens.purchaseform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.OfflineLexiconRepository
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.intelligence.OfflineCatalog
import com.receiptsense.domain.intelligence.OfflineDictionaries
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
import kotlin.math.abs
import kotlin.math.roundToLong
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
    private val offlineLexiconRepository: OfflineLexiconRepository,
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
        /** The unit price the receipt printed, when it printed one apart from the line total. */
        val unitPriceMinor: Long? = null,
        val returnDate: LocalDate? = null,
        val exchangeDate: LocalDate? = null,
        val warrantyEndDate: LocalDate? = null,
        val categoryName: String? = null,
        val suggestedWarrantyMonths: Int? = null,
        /** The model and serial number printed for this product alone. */
        val modelNumber: String = "",
        val serialNumber: String = "",
        /** A note kept about this product alone, editable on its row. */
        val notes: String = "",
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
        val autoSuggestedCategoryName: String? = null,
        val suggestedWarrantyMonths: Int? = null,
        val suggestedReturnDays: Int? = null,
        val productSuggestions: List<OfflineCatalog.CatalogProduct> = emptyList(),
        val serialNumber: String = "",
        val orderNumber: String = "",
        val notes: String = "",
        val returnDate: LocalDate? = null,
        val exchangeDate: LocalDate? = null,
        val warrantyEndDate: LocalDate? = null,
        val items: List<ItemRow> = emptyList(),
        /** Fields the receipt's own numbers contradict, for the user to check before saving. */
        val warnings: List<String> = emptyList(),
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
    private var initialExchangeDate: LocalDate? = null
    private var initialWarrantyEndDate: LocalDate? = null
    private var userManuallyPickedCategory = false

    init {
        viewModelScope.launch {
            offlineLexiconRepository.ensureSeeded()
        }
        viewModelScope.launch {
            val settings = settingsRepository.current()
            val categories = categoryDao.getAll()
            val id = savedStateHandle.get<Long>(Routes.ARG_PURCHASE_ID) ?: 0L
            if (id > 0) {
                userManuallyPickedCategory = true
                val draft = purchaseRepository.getDraft(id)
                val existingDeadlines = deadlineRepository.forPurchase(id)
                val existingWarranties = protectionRepository.observeWarranties(id).first()

                val loadedReturnDate = existingDeadlines
                    .filter { it.type == DeadlineType.RETURN && it.status == DeadlineStatus.ACTIVE }
                    .minByOrNull { it.dueDate }
                    ?.dueDate
                val loadedExchangeDate = existingDeadlines
                    .filter { it.type == DeadlineType.EXCHANGE && it.status == DeadlineStatus.ACTIVE }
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
                initialExchangeDate = loadedExchangeDate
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
                    exchangeDate = loadedExchangeDate,
                    warrantyEndDate = loadedWarrantyEnd,
                    ocrText = draft.ocrText,
                    items = draft.items.map { item ->
                        nextItemKey += 1
                        val itemReturn = existingDeadlines
                            .firstOrNull {
                                it.purchaseItemId == item.id &&
                                    it.type == DeadlineType.RETURN &&
                                    it.status == DeadlineStatus.ACTIVE
                            }?.dueDate
                        val itemExchange = existingDeadlines
                            .firstOrNull {
                                it.purchaseItemId == item.id &&
                                    it.type == DeadlineType.EXCHANGE &&
                                    it.status == DeadlineStatus.ACTIVE
                            }?.dueDate
                        val itemWarranty = existingWarranties
                            .firstOrNull { it.purchaseItemId == item.id && it.endDate != null }
                            ?.endDate
                            ?: existingDeadlines.firstOrNull {
                                it.purchaseItemId == item.id &&
                                    (it.type == DeadlineType.WARRANTY || it.type == DeadlineType.EXTENDED_WARRANTY) &&
                                    it.status == DeadlineStatus.ACTIVE
                            }?.dueDate
                        val info = offlineLexiconRepository.classifyProduct(item.name)
                        ItemRow(
                            key = nextItemKey,
                            id = item.id,
                            name = item.name,
                            quantity = item.quantity,
                            amountText = Money.formatInput(item.totalMinor, draft.currencyCode),
                            unitPriceMinor = item.unitPriceMinor.takeIf { it > 0 },
                            returnDate = itemReturn,
                            exchangeDate = itemExchange,
                            warrantyEndDate = itemWarranty,
                            categoryName = item.categoryName
                                ?: info.category.takeIf { it != "Other" },
                            modelNumber = item.modelNumber.orEmpty(),
                            serialNumber = item.serialNumber.orEmpty(),
                            suggestedWarrantyMonths = info.suggestedWarrantyMonths,
                            notes = item.notes,
                        )
                    },
                    categories = categories,
                )
            } else {
                val scan = scanSession.draft.value
                val scannedCurrency = scan.currencyCode.ifBlank { settings.defaultCurrency }
                val purchaseDate = parseDate(scan.dateText) ?: _state.value.purchaseDate
                val scanReturnDate = parseDate(scan.returnText)
                val scanExchangeDate = parseDate(scan.exchangeText)
                val scanWarrantyDate = parseDate(scan.warrantyText)

                val matchedCategoryId = findCategoryId(categories, scan.suggestedCategoryName)
                    ?: if (scan.title.isNotBlank() || scan.merchant.isNotBlank()) {
                        val classified = offlineLexiconRepository.classifyReceipt(
                            productTitle = scan.title,
                            itemNames = scan.items.map { it.name },
                            merchantName = scan.merchant,
                        )
                        findCategoryId(categories, classified.category)
                    } else {
                        null
                    }

                val matchedCatName = categories.firstOrNull { it.id == matchedCategoryId }?.name
                val notesSeed = buildString {
                    if (!scan.policySummary.isNullOrBlank()) append(scan.policySummary)
                }

                val mappedItems = scan.items.map { item ->
                    nextItemKey += 1
                    val info = offlineLexiconRepository.classifyProduct(item.name)
                    ItemRow(
                        key = nextItemKey,
                        name = item.name,
                        quantity = (item.quantity ?: 1).toDouble(),
                        amountText = item.totalMinor
                            ?.let { minor -> Money.formatInput(minor, scannedCurrency) }
                            .orEmpty(),
                        unitPriceMinor = item.unitPriceMinor,
                        // Only the product's own dates ride on its row; a receipt-wide policy
                        // stays at purchase level instead of being copied onto every product.
                        returnDate = item.returnBy,
                        exchangeDate = item.exchangeBy,
                        warrantyEndDate = item.warrantyEnd,
                        categoryName = item.categoryName ?: info.category.takeIf { it != "Other" },
                        modelNumber = item.modelNumber.orEmpty(),
                        serialNumber = item.serialNumber.orEmpty(),
                        suggestedWarrantyMonths = item.warrantyMonths ?: info.suggestedWarrantyMonths,
                    )
                }

                val titleHint = if (scan.title.isNotBlank()) {
                    offlineLexiconRepository.classifyProduct(scan.title, scan.merchant)
                } else {
                    null
                }

                _state.value = _state.value.copy(
                    loading = false,
                    currency = scannedCurrency,
                    categories = categories,
                    categoryId = matchedCategoryId,
                    autoSuggestedCategoryName = matchedCatName,
                    suggestedWarrantyMonths = titleHint?.suggestedWarrantyMonths
                        ?: settings.defaultWarrantyMonths.takeIf { it > 0 },
                    suggestedReturnDays = titleHint?.suggestedReturnDays
                        ?: settings.defaultReturnDays.takeIf { it > 0 },
                    title = scan.title,
                    merchant = scan.merchant,
                    amountText = scan.totalText,
                    purchaseDate = purchaseDate,
                    serialNumber = scan.serialNumber,
                    orderNumber = scan.orderNumber,
                    notes = notesSeed,
                    returnDate = scanReturnDate,
                    exchangeDate = scanExchangeDate,
                    warrantyEndDate = scanWarrantyDate,
                    items = mappedItems,
                    warnings = scan.warnings,
                    ocrText = scan.ocrText,
                )
            }
        }
    }

    fun setTitle(value: String) {
        update { it.copy(title = value, error = null) }
        refreshOfflineAssist(value, _state.value.merchant)
    }

    fun setMerchant(value: String) {
        update { it.copy(merchant = value) }
        refreshOfflineAssist(_state.value.title, value)
    }

    fun applyCatalogSuggestion(product: OfflineCatalog.CatalogProduct) {
        val current = _state.value
        val matchedId = findCategoryId(current.categories, product.category)
        val matchedName = current.categories.firstOrNull { it.id == matchedId }?.name
        val suggestedW = if (current.warrantyEndDate == null && product.defaultWarrantyMonths > 0) {
            current.purchaseDate.plusMonths(product.defaultWarrantyMonths.toLong())
        } else {
            current.warrantyEndDate
        }
        val suggestedR = if (current.returnDate == null && product.defaultReturnDays > 0) {
            current.purchaseDate.plusDays(product.defaultReturnDays.toLong())
        } else {
            current.returnDate
        }
        update {
            it.copy(
                title = product.name,
                categoryId = matchedId ?: it.categoryId,
                autoSuggestedCategoryName = matchedName ?: it.autoSuggestedCategoryName,
                suggestedWarrantyMonths = product.defaultWarrantyMonths.takeIf { m -> m > 0 },
                suggestedReturnDays = product.defaultReturnDays.takeIf { d -> d > 0 },
                warrantyEndDate = suggestedW,
                returnDate = suggestedR,
                productSuggestions = emptyList(),
                error = null,
            )
        }
    }

    fun dismissProductSuggestions() = update { it.copy(productSuggestions = emptyList()) }

    private fun refreshOfflineAssist(title: String, merchant: String) {
        viewModelScope.launch {
            val suggestions = if (title.trim().length >= 2) {
                offlineLexiconRepository.suggestProducts(title, limit = 6)
            } else {
                emptyList()
            }
            val current = _state.value
            val result = offlineLexiconRepository.classifyProduct(title, merchant)
            val catId = if (!userManuallyPickedCategory && result.category != "Other") {
                findCategoryId(current.categories, result.category)
            } else {
                current.categoryId
            }
            val catName = current.categories.firstOrNull { it.id == catId }?.name
            update {
                it.copy(
                    productSuggestions = suggestions,
                    categoryId = catId,
                    autoSuggestedCategoryName = if (!userManuallyPickedCategory) catName else it.autoSuggestedCategoryName,
                    suggestedWarrantyMonths = result.suggestedWarrantyMonths,
                    suggestedReturnDays = result.suggestedReturnDays,
                )
            }
        }
    }

    fun setAmount(value: String) = update { it.copy(amountText = value, error = null) }
    fun setCurrency(value: String) = update { it.copy(currency = value) }
    fun setCategory(value: Long?) {
        userManuallyPickedCategory = true
        update { it.copy(categoryId = value) }
    }

    fun setSerial(value: String) = update { it.copy(serialNumber = value) }
    fun setOrderNumber(value: String) = update { it.copy(orderNumber = value) }
    fun setNotes(value: String) = update { it.copy(notes = value) }
    fun setPurchaseDate(value: LocalDate) = update { it.copy(purchaseDate = value) }
    fun setReturnDate(value: LocalDate?) = update { it.copy(returnDate = value) }
    fun setExchangeDate(value: LocalDate?) = update { it.copy(exchangeDate = value) }
    fun setWarrantyEnd(value: LocalDate?) = update { it.copy(warrantyEndDate = value) }
    fun dismissProUpsell() = update { it.copy(showProUpsell = false) }

    fun addItem() {
        nextItemKey += 1
        // A product added by hand starts with no dates of its own, rather than copying the
        // receipt-wide ones and sharing them with the products already on the receipt.
        update { it.copy(items = it.items + ItemRow(key = nextItemKey)) }
    }

    fun updateItem(key: Int, name: String, amountText: String) = update { current ->
        val info = if (name.trim().length >= 2) {
            offlineLexiconRepository.classifyProduct(name)
        } else {
            null
        }
        current.copy(
            items = current.items.map {
                if (it.key == key) {
                    it.copy(
                        name = name,
                        amountText = amountText,
                        categoryName = info?.category?.takeIf { c -> c != "Other" } ?: it.categoryName,
                        suggestedWarrantyMonths = info?.suggestedWarrantyMonths ?: it.suggestedWarrantyMonths,
                    )
                } else {
                    it
                }
            },
        )
    }

    /** Sets one product's own category, so a receipt of mixed goods is not one category. */
    fun updateItemCategory(key: Int, categoryId: Long?) = update { current ->
        val name = categoryId?.let { id -> current.categories.firstOrNull { it.id == id }?.name }
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(categoryName = name) else it
            },
        )
    }

    fun updateItemQuantity(key: Int, quantity: Double) = update { current ->
        val safe = quantity.takeIf { it.isFinite() && it > 0.0 }?.coerceAtMost(9999.0) ?: 1.0
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(quantity = safe) else it
            },
        )
    }

    /** Sets one product's own model or serial number, kept with that product. */
    fun updateItemModel(key: Int, value: String) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(modelNumber = value) else it
            },
        )
    }

    fun updateItemSerial(key: Int, value: String) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(serialNumber = value) else it
            },
        )
    }

    /** Sets one product's own note, kept with that product through the save. */
    fun updateItemNotes(key: Int, value: String) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(notes = value) else it
            },
        )
    }

    fun updateItemWarranty(key: Int, warrantyEnd: LocalDate?) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(warrantyEndDate = warrantyEnd) else it
            },
        )
    }

    fun updateItemReturn(key: Int, returnDate: LocalDate?) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(returnDate = returnDate) else it
            },
        )
    }

    fun updateItemExchange(key: Int, exchangeDate: LocalDate?) = update { current ->
        current.copy(
            items = current.items.map {
                if (it.key == key) it.copy(exchangeDate = exchangeDate) else it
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

                val filteredItems = current.items.filter { it.name.isNotBlank() }
                // A missing or malformed line price must not silently become a real zero-value
                // purchase item. Enter 0 explicitly for a genuinely free item.
                val unpricedItem = filteredItems.firstOrNull {
                    Money.parseToMinor(it.amountText, current.currency) == null
                }
                if (unpricedItem != null) {
                    update {
                        it.copy(
                            saving = false,
                            error = "Enter a valid line total for \"${unpricedItem.name}\". " +
                                "Enter 0.00 only if this item was free.",
                        )
                    }
                    return@launch
                }
                val itemDrafts = filteredItems.map { item ->
                    val parsedMinor = Money.parseToMinor(item.amountText, current.currency) ?: 0L
                    val printedUnit = item.unitPriceMinor
                    val unitMinor = when {
                        // The printed unit price wins when it multiplies out; a value derived
                        // from the line total is rounded, never truncated into a wrong price.
                        printedUnit != null && printedUnit > 0 && item.quantity > 0 &&
                            abs(item.quantity * printedUnit - parsedMinor) <= item.quantity -> printedUnit
                        item.quantity > 0 && item.quantity != 1.0 ->
                            (parsedMinor / item.quantity).roundToLong()
                        else -> parsedMinor
                    }
                    PurchaseRepository.ItemDraft(
                        id = item.id,
                        name = item.name,
                        quantity = item.quantity,
                        totalMinor = parsedMinor,
                        unitPriceMinor = unitMinor,
                        categoryName = item.categoryName,
                        modelNumber = item.modelNumber,
                        serialNumber = item.serialNumber,
                        notes = item.notes,
                    )
                }

                val resolvedCategoryId = current.categoryId ?: findCategoryId(
                    current.categories,
                    offlineLexiconRepository.classifyReceipt(
                        productTitle = current.title,
                        itemNames = filteredItems.map { it.name },
                        merchantName = current.merchant,
                    ).category,
                )

                val draft = PurchaseRepository.Draft(
                    id = current.purchaseId,
                    title = current.title,
                    merchantName = current.merchant,
                    purchaseDate = current.purchaseDate,
                    totalAmountMinor = amountMinor,
                    currencyCode = current.currency,
                    categoryId = resolvedCategoryId,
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
                        current.exchangeDate?.let { due ->
                            deadlineRepository.create(id, DeadlineType.EXCHANGE, due, current.purchaseDate)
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
                        // Receipt-wide policies are stored once, at purchase level. Each product
                        // carries only a policy of its own, so one shared window is never copied
                        // onto every product as if each had stated it separately.
                        current.returnDate?.let { due ->
                            deadlineRepository.create(id, DeadlineType.RETURN, due, current.purchaseDate)
                        }
                        current.exchangeDate?.let { due ->
                            deadlineRepository.create(id, DeadlineType.EXCHANGE, due, current.purchaseDate)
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
                        savedItems.forEachIndexed { index, savedItem ->
                            val row = filteredItems.getOrNull(index)
                            val itemReturn = row?.returnDate?.takeIf { it != current.returnDate }
                            val itemExchange = row?.exchangeDate?.takeIf { it != current.exchangeDate }
                            val itemWarranty = row?.warrantyEndDate?.takeIf { it != current.warrantyEndDate }

                            itemReturn?.let { due ->
                                deadlineRepository.create(
                                    purchaseId = id,
                                    type = DeadlineType.RETURN,
                                    dueDate = due,
                                    startDate = current.purchaseDate,
                                    purchaseItemId = savedItem.id,
                                )
                            }
                            itemExchange?.let { due ->
                                deadlineRepository.create(
                                    purchaseId = id,
                                    type = DeadlineType.EXCHANGE,
                                    dueDate = due,
                                    startDate = current.purchaseDate,
                                    purchaseItemId = savedItem.id,
                                )
                            }
                            itemWarranty?.let { end ->
                                protectionRepository.addWarranty(
                                    purchaseId = id,
                                    type = WarrantyType.MANUFACTURER,
                                    provider = current.merchant,
                                    startDate = current.purchaseDate,
                                    endDate = end,
                                    partsCovered = true,
                                    labourCovered = true,
                                    terms = "",
                                    serialNumber = row?.serialNumber?.ifBlank { current.serialNumber } ?: current.serialNumber,
                                    notes = row?.notes.orEmpty(),
                                    purchaseItemId = savedItem.id,
                                )
                                deadlineRepository.create(
                                    purchaseId = id,
                                    type = DeadlineType.WARRANTY,
                                    dueDate = end,
                                    startDate = current.purchaseDate,
                                    purchaseItemId = savedItem.id,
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
        if (current.exchangeDate != initialExchangeDate) {
            val deadlines = deadlineRepository.forPurchase(purchaseId)
                .filter { it.type == DeadlineType.EXCHANGE && it.status == DeadlineStatus.ACTIVE }
            val targetDate = current.exchangeDate
            if (targetDate == null) {
                deadlines.forEach { deadlineRepository.delete(it) }
            } else if (deadlines.isEmpty()) {
                deadlineRepository.create(purchaseId, DeadlineType.EXCHANGE, targetDate, current.purchaseDate)
            } else {
                deadlineRepository.update(deadlines.first().copy(dueDate = targetDate))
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

        // Sync per-item edited warranties and returns when item IDs are present.
        val savedItems = purchaseRepository.observeItems(purchaseId).first()
        val existingDeadlines = deadlineRepository.forPurchase(purchaseId)
        val existingWarranties = protectionRepository.observeWarranties(purchaseId).first()
        current.items.filter { it.name.isNotBlank() }.forEachIndexed { index, row ->
            val targetItemId = row.id.takeIf { it > 0L } ?: savedItems.getOrNull(index)?.id ?: return@forEachIndexed
            val itemExchangeDeadline = existingDeadlines.firstOrNull {
                it.purchaseItemId == targetItemId &&
                    it.type == DeadlineType.EXCHANGE &&
                    it.status == DeadlineStatus.ACTIVE
            }
            val targetExchange = row.exchangeDate?.takeIf { it != current.exchangeDate }
            if (targetExchange == null) {
                itemExchangeDeadline?.let { deadlineRepository.delete(it) }
            } else if (itemExchangeDeadline == null) {
                deadlineRepository.create(
                    purchaseId = purchaseId,
                    type = DeadlineType.EXCHANGE,
                    dueDate = targetExchange,
                    startDate = current.purchaseDate,
                    purchaseItemId = targetItemId,
                )
            } else if (itemExchangeDeadline.dueDate != targetExchange) {
                deadlineRepository.update(itemExchangeDeadline.copy(dueDate = targetExchange))
            }
            val itemReturnDeadline = existingDeadlines.firstOrNull {
                it.purchaseItemId == targetItemId &&
                    it.type == DeadlineType.RETURN &&
                    it.status == DeadlineStatus.ACTIVE
            }
            val targetReturn = row.returnDate?.takeIf { it != current.returnDate }
            if (targetReturn == null) {
                itemReturnDeadline?.let { deadlineRepository.delete(it) }
            } else if (itemReturnDeadline == null) {
                deadlineRepository.create(
                    purchaseId = purchaseId,
                    type = DeadlineType.RETURN,
                    dueDate = targetReturn,
                    startDate = current.purchaseDate,
                    purchaseItemId = targetItemId,
                )
            } else if (itemReturnDeadline.dueDate != targetReturn) {
                deadlineRepository.update(itemReturnDeadline.copy(dueDate = targetReturn))
            }

            val itemWarranty = existingWarranties.firstOrNull { it.purchaseItemId == targetItemId }
            val itemWarrantyDeadline = existingDeadlines.firstOrNull {
                it.purchaseItemId == targetItemId &&
                    it.type == DeadlineType.WARRANTY &&
                    it.status == DeadlineStatus.ACTIVE
            }
            val targetWarrantyEnd = row.warrantyEndDate?.takeIf { it != current.warrantyEndDate }
            if (targetWarrantyEnd == null) {
                itemWarranty?.let { protectionRepository.deleteWarranty(it) }
                itemWarrantyDeadline?.let { deadlineRepository.delete(it) }
            } else {
                if (itemWarranty == null) {
                    protectionRepository.addWarranty(
                        purchaseId = purchaseId,
                        type = WarrantyType.MANUFACTURER,
                        provider = current.merchant,
                        startDate = current.purchaseDate,
                        endDate = targetWarrantyEnd,
                        partsCovered = true,
                        labourCovered = true,
                        terms = "",
                        serialNumber = row.serialNumber.ifBlank { current.serialNumber },
                        notes = row.notes,
                        purchaseItemId = targetItemId,
                    )
                } else if (itemWarranty.endDate != targetWarrantyEnd) {
                    protectionRepository.updateWarranty(
                        itemWarranty.copy(
                            endDate = targetWarrantyEnd,
                            serialNumber = row.serialNumber.ifBlank { itemWarranty.serialNumber },
                            notes = row.notes.ifBlank { itemWarranty.notes },
                        ),
                    )
                }
                if (itemWarrantyDeadline == null) {
                    deadlineRepository.create(
                        purchaseId = purchaseId,
                        type = DeadlineType.WARRANTY,
                        dueDate = targetWarrantyEnd,
                        startDate = current.purchaseDate,
                        purchaseItemId = targetItemId,
                    )
                } else if (itemWarrantyDeadline.dueDate != targetWarrantyEnd) {
                    deadlineRepository.update(itemWarrantyDeadline.copy(dueDate = targetWarrantyEnd))
                }
            }
        }
    }

    private fun findCategoryId(categories: List<CategoryEntity>, targetName: String?): Long? {
        if (targetName.isNullOrBlank()) return null
        val norm = targetName.trim().lowercase()
        val canonical = OfflineDictionaries.legacyCategoryAliases[norm] ?: targetName
        return categories.firstOrNull { it.name.equals(canonical, ignoreCase = true) }?.id
            ?: categories.firstOrNull { it.name.equals(targetName, ignoreCase = true) }?.id
    }

    private fun update(transform: (UiState) -> UiState) {
        _state.value = transform(_state.value)
    }

    private fun parseDate(text: String): LocalDate? =
        if (text.isBlank()) null else runCatching { LocalDate.parse(text) }.getOrNull()
}
