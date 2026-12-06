package com.receiptsense.ui.screens.purchasedetails

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.AttachmentEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.data.export.ExportManager
import com.receiptsense.data.export.ExportResult
import com.receiptsense.data.repository.DeadlineRepository
import com.receiptsense.data.repository.ProtectionRepository
import com.receiptsense.data.repository.PurchaseRepository
import com.receiptsense.domain.model.ActivityType
import com.receiptsense.domain.model.AttachmentKind
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.WarrantyType
import com.receiptsense.scanner.ReceiptFileStore
import com.receiptsense.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PurchaseDetailsViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository,
    private val deadlineRepository: DeadlineRepository,
    private val protectionRepository: ProtectionRepository,
    private val categoryDao: CategoryDao,
    private val exportManager: ExportManager,
    private val fileStore: ReceiptFileStore,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {

    val purchaseId: Long = savedStateHandle.get<Long>(Routes.ARG_PURCHASE_ID) ?: 0L

    data class DeadlineRow(val deadline: DeadlineEntity, val days: Long)

    data class UiState(
        val loading: Boolean = true,
        val purchase: PurchaseEntity? = null,
        val categoryName: String? = null,
        val items: List<PurchaseItemEntity> = emptyList(),
        val deadlines: List<DeadlineRow> = emptyList(),
        val warranties: List<WarrantyEntity> = emptyList(),
        val claims: List<ClaimEntity> = emptyList(),
        val repairsSpendMinor: Long = 0,
        val documents: List<ReceiptDocumentEntity> = emptyList(),
        val attachments: List<AttachmentEntity> = emptyList(),
        val activity: List<ActivityEventEntity> = emptyList(),
        val today: LocalDate = LocalDate.now(),
        val deleted: Boolean = false,
    )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val timeline = combine(
        protectionRepository.observeActivity(purchaseId),
        protectionRepository.observeClaimsForPurchase(purchaseId),
        protectionRepository.observeRepairSpend(purchaseId),
    ) { activity, claims, repairSpend -> Triple(activity, claims, repairSpend) }

    private val protection = combine(
        deadlineRepository.observeForPurchase(purchaseId),
        protectionRepository.observeWarranties(purchaseId),
        purchaseRepository.observeDocuments(purchaseId),
        purchaseRepository.observeAttachments(purchaseId),
        purchaseRepository.observeItems(purchaseId),
    ) { deadlines, warranties, documents, attachments, items ->
        ProtectionLists(deadlines, warranties, documents, attachments, items)
    }

    private data class ProtectionLists(
        val deadlines: List<DeadlineEntity>,
        val warranties: List<WarrantyEntity>,
        val documents: List<ReceiptDocumentEntity>,
        val attachments: List<AttachmentEntity>,
        val items: List<PurchaseItemEntity>,
    )

    val state: StateFlow<UiState> = combine(
        purchaseRepository.observePurchase(purchaseId),
        categoryDao.observeAll(),
        protection,
        timeline,
    ) { purchase, categories, lists, (activity, claims, repairSpend) ->
        val today = LocalDate.now(clock)
        val categoryName = purchase?.categoryId?.let { id ->
            categories.firstOrNull { it.id == id }?.name
        }
        UiState(
            loading = false,
            purchase = purchase,
            categoryName = categoryName,
            items = lists.items.sortedBy { it.position },
            deadlines = lists.deadlines
                .filter { it.status == DeadlineStatus.ACTIVE }
                .sortedBy { it.dueDate }
                .map { DeadlineRow(it, ChronoUnit.DAYS.between(today, it.dueDate)) },
            warranties = lists.warranties,
            claims = claims,
            repairsSpendMinor = repairSpend,
            documents = lists.documents,
            attachments = lists.attachments,
            activity = activity,
            today = today,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(today = LocalDate.now(clock)),
    )

    fun consumeActionMessage() {
        _actionMessage.value = null
    }

    fun showMessage(message: String) {
        _actionMessage.value = message
    }

    fun markDeadlineHandled(deadlineId: Long) {
        viewModelScope.launch { deadlineRepository.markHandled(deadlineId) }
    }

    fun setDeadlineDate(deadlineId: Long, dueDate: LocalDate) {
        viewModelScope.launch {
            val deadline = deadlineRepository.get(deadlineId) ?: return@launch
            deadlineRepository.update(deadline.copy(dueDate = dueDate))
        }
    }

    fun deleteDeadline(deadline: DeadlineEntity) {
        viewModelScope.launch { deadlineRepository.delete(deadline) }
    }

    fun archive(archived: Boolean) {
        viewModelScope.launch {
            purchaseRepository.setArchived(purchaseId, archived)
            _actionMessage.value = if (archived) {
                "Moved to archived purchases."
            } else {
                "Restored to active purchases."
            }
        }
    }

    fun addNote(note: String) {
        if (note.isBlank()) return
        viewModelScope.launch { protectionRepository.addNote(purchaseId, note) }
    }

    fun addWarranty(
        type: WarrantyType,
        provider: String,
        startDate: LocalDate,
        endDate: LocalDate?,
        purchaseItemId: Long? = null,
    ) {
        viewModelScope.launch {
            protectionRepository.addWarranty(
                purchaseId = purchaseId,
                type = type,
                provider = provider,
                startDate = startDate,
                endDate = endDate,
                partsCovered = true,
                labourCovered = true,
                terms = "",
                serialNumber = state.value.purchase?.serialNumber.orEmpty(),
                notes = "",
                purchaseItemId = purchaseItemId,
            )
            if (endDate != null) {
                deadlineRepository.create(
                    purchaseId = purchaseId,
                    type = DeadlineType.WARRANTY,
                    dueDate = endDate,
                    startDate = startDate,
                    purchaseItemId = purchaseItemId,
                )
            }
        }
    }

    fun attachFile(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val pageIndex = purchaseRepository.nextPageIndex(purchaseId)
            val saved = fileStore.save(uri, pageIndex)
            if (saved == null) {
                _actionMessage.value = "Could not import that file."
                return@launch
            }
            val name = displayName.ifBlank { "Attachment" }
            val kind = if (saved.mimeType == "application/pdf") {
                AttachmentKind.WARRANTY_DOCUMENT
            } else {
                AttachmentKind.OTHER
            }
            purchaseRepository.addAttachment(
                AttachmentEntity(
                    purchaseId = purchaseId,
                    kind = kind,
                    displayName = name,
                    storagePath = saved.relativePath,
                    mimeType = saved.mimeType,
                    byteSize = saved.byteSize,
                    createdAt = Instant.now(clock),
                ),
            )
            purchaseRepository.recordActivity(
                purchaseId = purchaseId,
                type = ActivityType.DOCUMENT_ADDED,
                title = "Attachment added",
                detail = name,
            )
            _actionMessage.value = "Attached \"$name\"."
        }
    }

    fun deleteDocument(document: ReceiptDocumentEntity) {
        viewModelScope.launch {
            purchaseRepository.deleteDocument(document.id)
            fileStore.delete(document.storagePath)
            _actionMessage.value = "Receipt page removed."
        }
    }

    fun deleteAttachment(attachment: AttachmentEntity) {
        viewModelScope.launch {
            purchaseRepository.deleteAttachment(attachment.id)
            fileStore.delete(attachment.storagePath)
            _actionMessage.value = "Attachment removed."
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val documents = state.value.documents
            val attachments = state.value.attachments
            purchaseRepository.delete(purchaseId)
            documents.forEach { document -> fileStore.delete(document.storagePath) }
            attachments.forEach { attachment -> fileStore.delete(attachment.storagePath) }
            onDeleted()
        }
    }

    fun exportClaimReport(uri: Uri) {
        viewModelScope.launch {
            when (val result = exportManager.exportClaimReport(uri, purchaseId)) {
                is ExportResult.Success -> _actionMessage.value = "Claim-ready PDF saved."
                is ExportResult.Failure -> _actionMessage.value = result.message
            }
        }
    }
}
