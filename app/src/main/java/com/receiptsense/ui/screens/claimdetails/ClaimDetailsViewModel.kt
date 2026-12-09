package com.receiptsense.ui.screens.claimdetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.RepairStatus
import com.receiptsense.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ClaimDetailsViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    purchaseRepository: PurchaseRepository,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {

    private val claimId: Long = savedStateHandle.get<Long>(Routes.ARG_CLAIM_ID) ?: 0L

    data class UiState(
        val loading: Boolean = true,
        val claim: ClaimEntity? = null,
        val purchase: PurchaseEntity? = null,
        /** The product the claim is about, when the receipt named one. */
        val item: com.receiptsense.data.db.entity.PurchaseItemEntity? = null,
        val repairs: List<RepairRecordEntity> = emptyList(),
        val activity: List<ActivityEventEntity> = emptyList(),
        val addingRepair: Boolean = false,
        val editingClaim: Boolean = false,
        val deleted: Boolean = false,
        val today: LocalDate = LocalDate.now(),
    )

    private val addingRepair = MutableStateFlow(false)
    private val editingClaim = MutableStateFlow(false)
    private val deleted = MutableStateFlow(false)

    private val claimFlow = protectionRepository.observeClaim(claimId)
    private val purchaseFlow = claimFlow.flatMapLatest { claim ->
        if (claim == null) flowOf(null) else purchaseRepository.observePurchase(claim.purchaseId)
    }
    private val itemFlow = claimFlow.flatMapLatest { claim ->
        val itemId = claim?.purchaseItemId
        if (itemId == null || itemId <= 0L) {
            flowOf(null)
        } else {
            purchaseRepository.observeItems(claim.purchaseId).map { items ->
                items.firstOrNull { item -> item.id == itemId }
            }
        }
    }

    private val data = combine(
        claimFlow,
        purchaseFlow,
        itemFlow,
        protectionRepository.observeRepairsForClaim(claimId),
        protectionRepository.observeActivityForClaim(claimId),
    ) { claim, purchase, item, repairs, activity ->
        DataSnapshot(claim, purchase, item, repairs, activity)
    }

    private data class DataSnapshot(
        val claim: ClaimEntity?,
        val purchase: PurchaseEntity?,
        val item: com.receiptsense.data.db.entity.PurchaseItemEntity?,
        val repairs: List<RepairRecordEntity>,
        val activity: List<ActivityEventEntity>,
    )

    val state: StateFlow<UiState> = combine(
        data,
        addingRepair,
        editingClaim,
        deleted,
    ) { snapshot, repairSheet, editDialog, isDeleted ->
        UiState(
            loading = false,
            claim = snapshot.claim,
            purchase = snapshot.purchase,
            item = snapshot.item,
            repairs = snapshot.repairs,
            activity = snapshot.activity,
            addingRepair = repairSheet,
            editingClaim = editDialog,
            deleted = isDeleted,
            today = LocalDate.now(clock),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(today = LocalDate.now(clock)),
    )

    fun setStatus(status: ClaimStatus) {
        viewModelScope.launch { protectionRepository.updateClaimStatus(claimId, status) }
    }

    fun showAddRepair() {
        addingRepair.value = true
    }

    fun hideAddRepair() {
        addingRepair.value = false
    }

    fun showEditClaim() {
        editingClaim.value = true
    }

    fun hideEditClaim() {
        editingClaim.value = false
    }

    fun updateClaim(
        problem: String,
        reference: String,
        contactName: String,
        contactPhone: String,
        contactEmail: String,
        resolution: String,
        notes: String,
    ) {
        val current = state.value.claim ?: return
        viewModelScope.launch {
            protectionRepository.updateClaim(
                current.copy(
                    problem = problem.trim(),
                    referenceNumber = reference.trim(),
                    contactName = contactName.trim(),
                    contactPhone = contactPhone.trim(),
                    contactEmail = contactEmail.trim(),
                    resolution = resolution.trim(),
                    notes = notes.trim(),
                ),
            )
            editingClaim.value = false
        }
    }

    fun deleteClaim() {
        val current = state.value.claim ?: return
        viewModelScope.launch {
            protectionRepository.deleteClaim(current)
            deleted.value = true
        }
    }

    fun addRepair(description: String, provider: String, costMinor: Long, serviceDate: LocalDate) {
        val claim = state.value.claim ?: return
        if (description.isBlank()) return
        viewModelScope.launch {
            protectionRepository.addRepair(
                purchaseId = claim.purchaseId,
                claimId = claimId,
                serviceDate = serviceDate,
                description = description,
                provider = provider,
                costMinor = costMinor,
                currencyCode = claim.currencyCode,
                status = RepairStatus.COMPLETED,
                notes = "",
            )
            addingRepair.value = false
        }
    }

    fun deleteRepair(repair: RepairRecordEntity) {
        viewModelScope.launch { protectionRepository.deleteRepair(repair) }
    }
}
