package com.receiptsense.ui.screens.claims

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.domain.model.ClaimType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ClaimsViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val purchaseRepository: PurchaseRepository,
    private val claimStartRequest: ClaimStartRequest,
    private val clock: Clock,
) : ViewModel() {

    data class Card(
        val claim: ClaimEntity,
        val purchaseTitle: String,
        val purchaseId: Long,
    )

    data class UiState(
        val loading: Boolean = true,
        val open: List<Card> = emptyList(),
        val resolved: List<Card> = emptyList(),
        val purchases: List<PurchaseEntity> = emptyList(),
        val sheetOpen: Boolean = false,
        val preselectedPurchaseId: Long? = null,
    )

    private val sheetOpen = MutableStateFlow(false)
    private val preselectedPurchaseId = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch {
            claimStartRequest.current.collect { requested ->
                if (requested != null) {
                    val purchaseId = claimStartRequest.take()
                    preselectedPurchaseId.value = purchaseId
                    sheetOpen.value = true
                }
            }
        }
    }

    private val data = combine(
        protectionRepository.observeAllClaims(),
        purchaseRepository.observeAll(),
    ) { claims, purchases -> claims to purchases }

    val state: StateFlow<UiState> = combine(
        data,
        sheetOpen,
        preselectedPurchaseId,
    ) { (claims, purchases), isSheetOpen, preselected ->
        val cards = claims.map { row ->
            Card(
                claim = row.claim,
                purchaseTitle = row.purchase?.title ?: "Purchase",
                purchaseId = row.claim.purchaseId,
            )
        }
        UiState(
            loading = false,
            open = cards.filterNot { it.claim.status.isClosed },
            resolved = cards.filter { it.claim.status.isClosed },
            purchases = purchases,
            sheetOpen = isSheetOpen,
            preselectedPurchaseId = preselected,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun openSheet(purchaseId: Long? = null) {
        preselectedPurchaseId.value = purchaseId
        sheetOpen.value = true
    }

    /** The products of the chosen receipt, so a claim can name one. */
    suspend fun itemsFor(purchaseId: Long): List<com.receiptsense.data.db.entity.PurchaseItemEntity> =
        purchaseRepository.getItemsOnce(purchaseId)

    fun closeSheet() {
        sheetOpen.value = false
        preselectedPurchaseId.value = null
    }

    fun createClaim(
        purchaseId: Long,
        purchaseItemId: Long?,
        type: ClaimType,
        problem: String,
        reference: String,
        contactName: String,
        contactPhone: String,
        contactEmail: String,
        currencyCode: String,
    ) {
        if (purchaseId <= 0L || problem.isBlank()) return
        viewModelScope.launch {
            protectionRepository.createClaim(
                purchaseId = purchaseId,
                purchaseItemId = purchaseItemId,
                type = type,
                problem = problem,
                referenceNumber = reference,
                contactName = contactName,
                contactPhone = contactPhone,
                contactEmail = contactEmail,
                openedDate = LocalDate.now(clock),
                currencyCode = currencyCode,
            )
            sheetOpen.value = false
            preselectedPurchaseId.value = null
        }
    }
}
