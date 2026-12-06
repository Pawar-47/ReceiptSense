package com.receiptsense.ui.screens.warranty

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.WarrantyType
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
class WarrantyDetailsViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val purchaseRepository: PurchaseRepository,
    private val deadlineRepository: DeadlineRepository,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {

    private val warrantyId: Long = savedStateHandle.get<Long>(Routes.ARG_WARRANTY_ID) ?: 0L

    data class UiState(
        val loading: Boolean = true,
        val warranty: WarrantyEntity? = null,
        val purchase: PurchaseEntity? = null,
        val itemName: String? = null,
        val editing: Boolean = false,
        val deleted: Boolean = false,
        val today: LocalDate = LocalDate.now(),
    )

    private val _state = MutableStateFlow(UiState(today = LocalDate.now(clock)))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val warranty = protectionRepository.getWarranty(warrantyId)
            val purchase = warranty?.let { purchaseRepository.getPurchase(it.purchaseId) }
            val itemName = warranty?.purchaseItemId?.let { itemId ->
                purchaseRepository.observeItems(warranty.purchaseId).first()
                    .firstOrNull { it.id == itemId }?.name
            }
            _state.value = UiState(
                loading = false,
                warranty = warranty,
                purchase = purchase,
                itemName = itemName,
                today = LocalDate.now(clock),
            )
        }
    }

    fun showEdit() {
        _state.value = _state.value.copy(editing = true)
    }

    fun hideEdit() {
        _state.value = _state.value.copy(editing = false)
    }

    fun setEndDate(date: LocalDate?) {
        val warranty = _state.value.warranty ?: return
        viewModelScope.launch {
            val updated = warranty.copy(endDate = date)
            protectionRepository.updateWarranty(updated)
            syncWarrantyDeadline(updated)
            _state.value = _state.value.copy(warranty = updated)
        }
    }

    fun updateWarranty(
        type: WarrantyType,
        provider: String,
        startDate: LocalDate,
        endDate: LocalDate?,
        partsCovered: Boolean,
        labourCovered: Boolean,
        terms: String,
        serialNumber: String,
        notes: String,
    ) {
        val current = _state.value.warranty ?: return
        viewModelScope.launch {
            val updated = current.copy(
                type = type,
                provider = provider.trim(),
                startDate = startDate,
                endDate = endDate,
                partsCovered = partsCovered,
                labourCovered = labourCovered,
                terms = terms.trim(),
                serialNumber = serialNumber.trim(),
                notes = notes.trim(),
            )
            protectionRepository.updateWarranty(updated)
            syncWarrantyDeadline(updated)
            _state.value = _state.value.copy(warranty = updated, editing = false)
        }
    }

    fun deleteWarranty() {
        val current = _state.value.warranty ?: return
        viewModelScope.launch {
            val deadline = deadlineRepository.forPurchase(current.purchaseId).firstOrNull { row ->
                row.type == DeadlineType.WARRANTY && row.purchaseItemId == current.purchaseItemId
            }
            if (deadline != null) {
                deadlineRepository.delete(deadline)
            }
            protectionRepository.deleteWarranty(current)
            _state.value = _state.value.copy(deleted = true)
        }
    }

    private suspend fun syncWarrantyDeadline(warranty: WarrantyEntity) {
        val deadline = deadlineRepository.forPurchase(warranty.purchaseId).firstOrNull { row ->
            row.type == DeadlineType.WARRANTY &&
                row.purchaseItemId == warranty.purchaseItemId
        }
        val newDate = warranty.endDate
        when {
            newDate == null && deadline != null -> deadlineRepository.delete(deadline)
            newDate == null -> Unit
            deadline == null -> deadlineRepository.create(
                purchaseId = warranty.purchaseId,
                type = DeadlineType.WARRANTY,
                dueDate = newDate,
                startDate = warranty.startDate,
                purchaseItemId = warranty.purchaseItemId,
            )
            else -> deadlineRepository.update(deadline.copy(dueDate = newDate, startDate = warranty.startDate))
        }
    }
}
