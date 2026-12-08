package com.receiptsense.ui.screens.deadlines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.PurchaseWithItems
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DeadlinesViewModel @Inject constructor(
    private val deadlineRepository: DeadlineRepository,
    purchaseRepository: PurchaseRepository,
    private val filterRequest: DeadlineFilterRequest,
    private val clock: Clock,
) : ViewModel() {

    enum class StatusTab(val label: String) {
        Active("Active"),
        Handled("Handled"),
    }

    enum class Filter(val label: String) {
        All("All"),
        Returns("Returns"),
        Warranties("Warranties"),
        Repairs("Repairs"),
        Subscriptions("Subscriptions"),
        Custom("Custom"),
    }

    data class Item(
        val deadline: DeadlineEntity,
        val purchaseId: Long,
        val title: String,
        val merchant: String,
        val days: Long,
    )

    data class Group(val label: String, val items: List<Item>, val overdue: Boolean)

    data class UiState(
        val loading: Boolean = true,
        val statusTab: StatusTab = StatusTab.Active,
        val filter: Filter = Filter.All,
        val groups: List<Group> = emptyList(),
        val activeCount: Int = 0,
        val handledCount: Int = 0,
        val purchases: List<PurchaseWithItems> = emptyList(),
        val sheetOpen: Boolean = false,
        val defaultDueDate: LocalDate = LocalDate.now().plusDays(14),
    )

    private val statusTab = MutableStateFlow(StatusTab.Active)
    private val filter = MutableStateFlow(Filter.All)
    private val sheetOpen = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            filterRequest.current.collect { requested ->
                if (requested != null) {
                    val consumed = filterRequest.take()
                    val target = Filter.entries.firstOrNull {
                        it.name.equals(consumed, ignoreCase = true)
                    } ?: Filter.All
                    statusTab.value = StatusTab.Active
                    filter.value = target
                }
            }
        }
    }

    private val data = combine(
        deadlineRepository.observeAll(),
        purchaseRepository.observePurchasesWithItems(),
    ) { deadlines, receipts -> deadlines to receipts }

    val state: StateFlow<UiState> = combine(
        data,
        statusTab,
        filter,
        sheetOpen,
    ) { (deadlines, receipts), activeStatusTab, activeFilter, isSheetOpen ->
        val itemsById: Map<Long, PurchaseItemEntity> = receipts.flatMap { it.items }.associateBy { it.id }
        val today = LocalDate.now(clock)

        val activeList = deadlines.filter { it.deadline.status == DeadlineStatus.ACTIVE }
        val handledList = deadlines.filter { it.deadline.status == DeadlineStatus.HANDLED }
        val sourceList = if (activeStatusTab == StatusTab.Active) activeList else handledList

        val items = sourceList
            .mapNotNull { row ->
                val purchase = row.purchase ?: return@mapNotNull null
                val productName = row.deadline.purchaseItemId
                    ?.let { itemsById[it]?.name }
                    ?.takeIf { it.isNotBlank() }
                Item(
                    deadline = row.deadline,
                    purchaseId = purchase.id,
                    title = productName ?: purchase.title,
                    merchant = purchase.merchantName,
                    days = ChronoUnit.DAYS.between(today, row.deadline.dueDate),
                )
            }
            .filter { item -> matches(item.deadline.type, activeFilter) }

        val groups = if (activeStatusTab == StatusTab.Active) {
            bucket(items)
        } else {
            if (items.isEmpty()) emptyList()
            else listOf(Group("Handled", items.sortedByDescending { it.deadline.updatedAt }, overdue = false))
        }

        UiState(
            loading = false,
            statusTab = activeStatusTab,
            filter = activeFilter,
            groups = groups,
            activeCount = activeList.size,
            handledCount = handledList.size,
            purchases = receipts,
            sheetOpen = isSheetOpen,
            defaultDueDate = today.plusDays(14),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(defaultDueDate = LocalDate.now(clock).plusDays(14)),
    )

    fun setStatusTab(tab: StatusTab) {
        statusTab.value = tab
    }

    fun setFilter(value: Filter) {
        filter.value = value
    }

    fun openSheet() {
        sheetOpen.value = true
    }

    fun closeSheet() {
        sheetOpen.value = false
    }

    fun markHandled(deadlineId: Long) {
        viewModelScope.launch { deadlineRepository.markHandled(deadlineId) }
    }

    fun reopen(deadlineId: Long) {
        viewModelScope.launch { deadlineRepository.reopen(deadlineId) }
    }

    fun snooze(deadlineId: Long, days: Long) {
        viewModelScope.launch { deadlineRepository.snooze(deadlineId, days) }
    }

    fun deleteDeadline(deadline: DeadlineEntity) {
        viewModelScope.launch { deadlineRepository.delete(deadline) }
    }

    fun createDeadline(
        purchaseId: Long,
        purchaseItemId: Long?,
        type: DeadlineType,
        dueDate: LocalDate,
        notes: String,
    ) {
        if (purchaseId <= 0L) return
        viewModelScope.launch {
            deadlineRepository.create(
                purchaseId = purchaseId,
                type = type,
                dueDate = dueDate,
                startDate = LocalDate.now(clock),
                notes = notes,
                purchaseItemId = purchaseItemId,
            )
            sheetOpen.value = false
        }
    }

    private fun matches(type: DeadlineType, filter: Filter): Boolean = when (filter) {
        Filter.All -> true
        Filter.Returns -> type == DeadlineType.RETURN || type == DeadlineType.EXCHANGE
        Filter.Warranties -> type == DeadlineType.WARRANTY || type == DeadlineType.EXTENDED_WARRANTY
        Filter.Repairs -> type == DeadlineType.REPAIR || type == DeadlineType.MAINTENANCE
        Filter.Subscriptions -> type == DeadlineType.SUBSCRIPTION_RENEWAL
        Filter.Custom -> type == DeadlineType.CUSTOM || type == DeadlineType.REPLACEMENT
    }

    private fun bucket(items: List<Item>): List<Group> {
        val overdue = items.filter { it.days < 0 }.sortedBy { it.days }
        val today = items.filter { it.days == 0L }
        val week = items.filter { it.days in 1..7 }.sortedBy { it.days }
        val month = items.filter { it.days in 8..30 }.sortedBy { it.days }
        val later = items.filter { it.days > 30 }.sortedBy { it.days }
        return buildList {
            if (overdue.isNotEmpty()) add(Group("Overdue", overdue, overdue = true))
            if (today.isNotEmpty()) add(Group("Today", today, overdue = false))
            if (week.isNotEmpty()) add(Group("Next 7 days", week, overdue = false))
            if (month.isNotEmpty()) add(Group("Next 30 days", month, overdue = false))
            if (later.isNotEmpty()) add(Group("Later", later, overdue = false))
        }
    }
}
