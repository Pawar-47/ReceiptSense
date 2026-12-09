package com.receiptsense.ui.screens.purchases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.db.model.PurchaseSummary
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PurchasesViewModel @Inject constructor(
    purchaseRepository: PurchaseRepository,
    categoryDao: CategoryDao,
    settingsRepository: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {

    enum class Sort { Newest, HighestValue, ExpiringSoon }

    enum class StatusFilter(val label: String) {
        Active("Active"),
        ReturnOpen("Return open"),
        UnderWarranty("Under warranty"),
        OpenClaims("Open claims"),
        Archived("Archived"),
    }

    data class Filters(
        val query: String = "",
        val categoryId: Long? = null,
        val status: StatusFilter = StatusFilter.Active,
        val sort: Sort = Sort.Newest,
    )

    data class UiState(
        val loading: Boolean = true,
        val filters: Filters = Filters(),
        val rows: List<PurchaseSummary> = emptyList(),
        val total: Int = 0,
        val archivedCount: Int = 0,
        val categories: List<CategoryEntity> = emptyList(),
        /** Purchases per category, so the folder chips carry their counts. */
        val categoryCounts: Map<Long, Int> = emptyMap(),
        /** The vault's protected value in the default currency, for the summary strip. */
        val protectedMinor: Long = 0,
        val currency: String = "USD",
        val today: LocalDate = LocalDate.now(),
    )

    private val filters = MutableStateFlow(Filters())

    private val data = combine(
        purchaseRepository.observeAllSummaries(),
        categoryDao.observeAll(),
        settingsRepository.settings,
    ) { summaries, categories, settings ->
        Triple(summaries, categories, settings.defaultCurrency)
    }

    val state: StateFlow<UiState> = combine(data, filters) { (summaries, categories, currency), activeFilters ->
        val today = LocalDate.now(clock)
        val activeTotal = summaries.count { !it.purchase.isArchived }
        val archivedCount = summaries.count { it.purchase.isArchived }
        val active = summaries.filter { !it.purchase.isArchived }
        UiState(
            loading = false,
            filters = activeFilters,
            rows = applyFilters(summaries, activeFilters, today),
            total = activeTotal,
            archivedCount = archivedCount,
            categories = categories,
            categoryCounts = active
                .groupBy { it.purchase.categoryId }
                .filterKeys { it != null }
                .mapKeys { (key, _) -> requireNotNull(key) }
                .mapValues { it.value.size },
            protectedMinor = active
                .filter { it.purchase.currencyCode == currency }
                .sumOf { it.purchase.totalAmountMinor },
            currency = currency,
            today = today,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(today = LocalDate.now(clock)),
    )

    fun setQuery(value: String) {
        filters.value = filters.value.copy(query = value)
    }

    fun setCategory(id: Long?) {
        filters.value = filters.value.copy(categoryId = id)
    }

    fun setStatusFilter(status: StatusFilter) {
        filters.value = filters.value.copy(status = status)
    }

    fun setSort(sort: Sort) {
        filters.value = filters.value.copy(sort = sort)
    }

    fun clearFilters() {
        filters.value = Filters(sort = filters.value.sort)
    }

    private fun applyFilters(
        rows: List<PurchaseSummary>,
        filters: Filters,
        today: LocalDate,
    ): List<PurchaseSummary> {
        val query = filters.query.trim().lowercase()
        val filtered = rows.filter { row ->
            val matchesStatus = when (filters.status) {
                StatusFilter.Active -> !row.purchase.isArchived
                StatusFilter.ReturnOpen -> !row.purchase.isArchived &&
                    row.nextReturnDue != null && !row.nextReturnDue.isBefore(today)
                StatusFilter.UnderWarranty -> !row.purchase.isArchived &&
                    row.warrantyEnd != null && !row.warrantyEnd.isBefore(today)
                StatusFilter.OpenClaims -> !row.purchase.isArchived && row.openClaims > 0
                StatusFilter.Archived -> row.purchase.isArchived
            }
            val matchesCategory = filters.categoryId == null || row.purchase.categoryId == filters.categoryId
            val matchesQuery = query.isEmpty() || listOf(
                row.purchase.title,
                row.purchase.merchantName,
                row.purchase.notes,
                row.purchase.serialNumber,
                row.purchase.orderNumber,
                row.purchase.ocrText,
                row.purchase.itemsText,
            ).any { it.lowercase().contains(query) }
            matchesStatus && matchesCategory && matchesQuery
        }
        return when (filters.sort) {
            Sort.Newest -> filtered.sortedByDescending { it.purchase.purchaseDate }
            Sort.HighestValue -> filtered.sortedByDescending { it.purchase.totalAmountMinor }
            Sort.ExpiringSoon -> filtered.sortedWith(
                compareBy<PurchaseSummary> { row ->
                    val due = row.nextReturnDue
                    if (due == null || due.isBefore(today)) Long.MAX_VALUE else due.toEpochDay()
                }.thenByDescending { it.purchase.purchaseDate },
            )
        }
    }
}
