package com.receiptsense.ui.screens.purchasedetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.WarrantyType
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.CircularCheckButton
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.ExpandableSection
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.ProtectionProgressBar
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.CardShape
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountStyle
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.MonoFamily
import com.receiptsense.ui.theme.UiFamily
import com.receiptsense.ui.theme.extended
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun PurchaseDetailsScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenClaim: (Long) -> Unit,
    onStartClaim: (Long) -> Unit,
    onOpenWarranty: (Long) -> Unit,
    onAddReceipt: (Long) -> Unit,
    viewModel: PurchaseDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val filesDir = context.filesDir
    val snackbarHostState = remember { SnackbarHostState() }

    var confirmDelete by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var editingDeadline by remember { mutableStateOf<PurchaseDetailsViewModel.DeadlineRow?>(null) }
    var showWarrantyDialog by remember { mutableStateOf(false) }
    var previewDocument by remember { mutableStateOf<ReceiptDocumentEntity?>(null) }
    var docsExpanded by remember(state.documents.size, state.attachments.size) {
        mutableStateOf(state.documents.isNotEmpty() || state.attachments.isNotEmpty())
    }
    var timelineExpanded by remember { mutableStateOf(false) }
    var ocrExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeActionMessage()
        }
    }

    val reportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri -> if (uri != null) viewModel.exportClaimReport(uri) }

    val attachLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = resolveFileName(context, uri)
            viewModel.attachFile(uri, name)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = state.purchase?.let { purchase ->
                    if (state.items.size > 1) {
                        purchase.merchantName.ifBlank { purchase.title }
                    } else {
                        purchase.title.takeIf { it.isNotBlank() }
                    }
                } ?: "Purchase",
                subtitle = state.purchase?.let { purchase ->
                    if (state.items.size > 1) {
                        "${state.items.size} products · ${Dates.format(purchase.purchaseDate)}"
                    } else {
                        purchase.merchantName.takeIf { it.isNotBlank() }
                    }
                },
                onBack = onBack,
                actions = {
                    if (state.purchase != null) {
                        RoundIconButton(
                            icon = AppIcons.edit,
                            label = "Edit purchase",
                            onClick = { onEdit(viewModel.purchaseId) },
                            modifier = Modifier.testTag("purchase_edit_button"),
                        )
                        Box {
                            RoundIconButton(
                                icon = AppIcons.more,
                                label = "More options",
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("purchase_more_button"),
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                val archived = state.purchase?.isArchived == true
                                DropdownMenuItem(
                                    text = { Text(if (archived) "Restore from archive" else "Archive purchase") },
                                    leadingIcon = {
                                        Icon(
                                            if (archived) AppIcons.unarchive else AppIcons.archive,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.archive(!archived)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete purchase", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            AppIcons.delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        confirmDelete = true
                                    },
                                )
                            }
                        }
                    }
                },
            )

            if (state.purchase == null && !state.loading) {
                EmptyState(
                    icon = AppIcons.purchases,
                    title = "Purchase not found",
                    message = "It may have been deleted from this device.",
                )
                return@Column
            }

            val purchase = state.purchase ?: return@Column

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.pageMargin),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
            ) {
                ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(initials = initialsOf(purchase.title), seed = purchase.title)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = Money.format(purchase.totalAmountMinor, purchase.currencyCode),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = UiFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = listOfNotNull(
                                    purchase.merchantName.takeIf { it.isNotBlank() },
                                    Dates.format(purchase.purchaseDate),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (purchase.isArchived) {
                            StatusPill(
                                text = "Archived",
                                tone = PillTone.Neutral,
                                icon = AppIcons.archive,
                            )
                        } else if (!state.categoryName.isNullOrBlank()) {
                            StatusPill(
                                text = state.categoryName!!,
                                tone = PillTone.Accent,
                            )
                        }
                    }
                    if (purchase.serialNumber.isNotBlank() ||
                        purchase.orderNumber.isNotBlank() ||
                        state.repairsSpendMinor > 0L
                    ) {
                        Spacer(Modifier.height(Dimens.gutterMd))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Spacer(Modifier.height(Dimens.gutterMd))
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                            if (purchase.serialNumber.isNotBlank()) {
                                DetailRow("Serial number", purchase.serialNumber, mono = true)
                            }
                            if (purchase.orderNumber.isNotBlank()) {
                                DetailRow("Order number", purchase.orderNumber, mono = true)
                            }
                            if (state.repairsSpendMinor > 0L) {
                                DetailRow(
                                    "Total repair spend",
                                    Money.format(state.repairsSpendMinor, purchase.currencyCode),
                                    mono = true,
                                )
                            }
                        }
                    }
                    if (purchase.notes.isNotBlank()) {
                        Spacer(Modifier.height(Dimens.gutterMd))
                        Text(
                            text = purchase.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.items.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (state.items.size == 1) "Product" else "Products",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${state.items.size} on this receipt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InsetGroup {
                            state.items.forEachIndexed { index, item ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.padding(start = Dimens.gutterLg),
                                    )
                                }
                                val itemDeadlines = state.deadlines.filter { it.deadline.purchaseItemId == item.id }
                                val itemWarranty = state.warranties
                                    .filter { it.purchaseItemId == item.id }
                                    .maxByOrNull { it.endDate ?: LocalDate.MIN }
                                val returnRow = itemDeadlines.firstOrNull {
                                    it.deadline.type == DeadlineType.RETURN || it.deadline.type == DeadlineType.EXCHANGE
                                }
                                val warrantyRow = itemDeadlines.firstOrNull {
                                    it.deadline.type == DeadlineType.WARRANTY || it.deadline.type == DeadlineType.EXTENDED_WARRANTY
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Dimens.gutterLg),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                                    ) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.quantity != 1.0) {
                                            Text(
                                                text = "Quantity ${quantityText(item.quantity)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        // A model and a serial number belong to the product they
                                        // were printed for, never to the receipt as a whole.
                                        val identity = listOfNotNull(
                                            item.modelNumber.takeIf { it.isNotBlank() }?.let { "Model $it" },
                                            item.serialNumber.takeIf { it.isNotBlank() }?.let { "S/N $it" },
                                        ).joinToString(" · ")
                                        if (identity.isNotEmpty()) {
                                            Text(
                                                text = identity,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        val warrantyEnd = warrantyRow?.deadline?.dueDate ?: itemWarranty?.endDate
                                        if (returnRow != null || warrantyEnd != null) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (returnRow != null) {
                                                    StatusPill(
                                                        text = "Return ${Dates.countdownShort(returnRow.deadline.dueDate)}",
                                                        tone = deadlineTone(returnRow.days),
                                                    )
                                                }
                                                if (warrantyEnd != null) {
                                                    val wDays = ChronoUnit.DAYS.between(state.today, warrantyEnd)
                                                    StatusPill(
                                                        text = if (wDays < 0) "Warranty ended" else "Warranty ${Dates.formatShort(warrantyEnd)}",
                                                        tone = if (wDays < 0) PillTone.Neutral else deadlineTone(wDays),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(Dimens.gutterMd))
                                    Text(
                                        text = Money.format(
                                            itemAmountMinor(item),
                                            purchase.currencyCode,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    ) {
                        QuickActionTile(
                            label = "Scan",
                            icon = AppIcons.camera,
                            badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                            badgeContent = MaterialTheme.colorScheme.primary,
                            onClick = { onAddReceipt(viewModel.purchaseId) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_add_receipt_button"),
                        )
                        QuickActionTile(
                            label = "Attach",
                            icon = AppIcons.document,
                            badgeContainer = MaterialTheme.colorScheme.surfaceContainer,
                            badgeContent = MaterialTheme.colorScheme.onSurface,
                            onClick = { attachLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_attach_file_button"),
                        )
                        QuickActionTile(
                            label = "Warranty",
                            icon = AppIcons.verified,
                            badgeContainer = MaterialTheme.extended.successContainer,
                            badgeContent = MaterialTheme.extended.onSuccessContainer,
                            onClick = { showWarrantyDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_add_warranty_button"),
                        )
                        QuickActionTile(
                            label = "Claim",
                            icon = AppIcons.claims,
                            badgeContainer = MaterialTheme.extended.warningContainer,
                            badgeContent = MaterialTheme.extended.onWarningContainer,
                            onClick = { onStartClaim(viewModel.purchaseId) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_start_claim_button"),
                        )
                    }

                    ElevatedCard(
                        onClick = {
                            val safeName = purchase.title
                                .replace(Regex("[^A-Za-z0-9 \\-]"), "")
                                .trim()
                                .replace(' ', '-')
                                .ifBlank { "purchase" }
                            reportLauncher.launch("receiptsense-$safeName-report.pdf")
                        },
                        contentPadding = PaddingValues(horizontal = Dimens.gutterLg, vertical = Dimens.gutterMd),
                        modifier = Modifier.testTag("purchase_export_pdf_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OemIconBadge(
                                icon = AppIcons.pdf,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.tertiary,
                                size = 36.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Export claim-ready PDF", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Receipt, serial number & timeline summary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                AppIcons.chevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (state.deadlines.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Deadlines", style = MaterialTheme.typography.titleMedium)
                        InsetGroup {
                            state.deadlines.forEachIndexed { index, row ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        modifier = Modifier.padding(start = Dimens.gutterLg),
                                    )
                                }
                                val tone = deadlineTone(row.days)
                                val windowDays = ChronoUnit.DAYS
                                    .between(purchase.purchaseDate, row.deadline.dueDate)
                                    .coerceAtLeast(30L)
                                    .toFloat()
                                val progress = if (row.days <= 0L) {
                                    0.04f
                                } else {
                                    (row.days.toFloat() / windowDays).coerceIn(0.06f, 1f)
                                }
                                Surface(
                                    onClick = { editingDeadline = row },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 6.dp, top = Dimens.gutterMd, bottom = Dimens.gutterMd, end = Dimens.gutterLg),
                                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CircularCheckButton(
                                                checked = false,
                                                contentDescription = "Mark handled",
                                                onClick = { viewModel.markDeadlineHandled(row.deadline.id) },
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = state.items
                                                        .firstOrNull { it.id == row.deadline.purchaseItemId }
                                                        ?.name
                                                        ?: row.deadline.type.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = listOf(
                                                        row.deadline.type.label,
                                                        Dates.format(row.deadline.dueDate),
                                                    ).joinToString(" · "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(Modifier.width(Dimens.gutterSm))
                                            StatusPill(
                                                text = Dates.countdownShort(row.deadline.dueDate),
                                                tone = tone,
                                            )
                                        }
                                        ProtectionProgressBar(
                                            progress = progress,
                                            tone = tone,
                                            modifier = Modifier.padding(start = 48.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.warranties.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Warranty coverage", style = MaterialTheme.typography.titleMedium)
                        InsetGroup {
                            state.warranties.forEachIndexed { index, warranty ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        modifier = Modifier.padding(start = Dimens.gutterLg),
                                    )
                                }
                                val itemName = warranty.purchaseItemId?.let { id ->
                                    state.items.firstOrNull { it.id == id }?.name
                                }
                                val endDate = warranty.endDate
                                val daysLeft = endDate?.let { ChronoUnit.DAYS.between(state.today, it) }
                                val warrantyTone = daysLeft?.let { deadlineTone(it) } ?: PillTone.Success
                                Surface(
                                    onClick = { onOpenWarranty(warranty.id) },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(Dimens.gutterLg),
                                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                OemIconBadge(
                                                    icon = AppIcons.verified,
                                                    containerColor = MaterialTheme.extended.successContainer,
                                                    contentColor = MaterialTheme.extended.onSuccessContainer,
                                                    size = 38.dp,
                                                )
                                                Column {
                                                    Text(
                                                        text = itemName?.let { "${warranty.type.label} · $it" }
                                                            ?: warranty.type.label,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        endDate?.let { "Until ${Dates.format(it)}" } ?: "No end date",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            Icon(
                                                AppIcons.chevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.outline,
                                            )
                                        }
                                        if (endDate != null && daysLeft != null) {
                                            val totalDays = ChronoUnit.DAYS
                                                .between(warranty.startDate, endDate)
                                                .coerceAtLeast(30L)
                                                .toFloat()
                                            val progress = if (daysLeft <= 0L) {
                                                0.04f
                                            } else {
                                                (daysLeft.toFloat() / totalDays).coerceIn(0.06f, 1f)
                                            }
                                            ProtectionProgressBar(progress = progress, tone = warrantyTone)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.claims.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Claims", style = MaterialTheme.typography.titleMedium)
                        InsetGroup {
                            state.claims.forEachIndexed { index, claim ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        modifier = Modifier.padding(start = Dimens.gutterLg),
                                    )
                                }
                                Surface(
                                    onClick = { onOpenClaim(claim.id) },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(Dimens.gutterLg),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(claim.type.label, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                if (claim.referenceNumber.isBlank()) {
                                                    Dates.format(claim.openedDate)
                                                } else {
                                                    "Ref ${claim.referenceNumber}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusPill(
                                            text = claim.status.label,
                                            tone = if (claim.status == ClaimStatus.RESOLVED) {
                                                PillTone.Success
                                            } else {
                                                PillTone.Warning
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val docsSummary = listOfNotNull(
                    state.documents.size.takeIf { it > 0 }?.let { count(it, "receipt page") },
                    state.attachments.size.takeIf { it > 0 }?.let { count(it, "attachment") },
                ).joinToString(" · ").ifEmpty { "None attached" }

                ExpandableSection(
                    title = "Receipt pages & files",
                    subtitle = docsSummary,
                    expanded = docsExpanded,
                    onToggle = { docsExpanded = !docsExpanded },
                ) {
                    if (state.documents.isEmpty() && state.attachments.isEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBubble(
                                icon = AppIcons.document,
                                container = MaterialTheme.colorScheme.surfaceContainer,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                            Column {
                                Text("No receipt attached", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Scan the receipt or attach a warranty PDF so the original stays here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
                            state.documents.forEachIndexed { index, document ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    )
                                }
                                val isImage = document.mimeType.startsWith("image/")
                                Surface(
                                    onClick = {
                                        if (isImage) {
                                            previewDocument = document
                                        } else {
                                            openStoredFile(
                                                context = context,
                                                relativePath = document.storagePath,
                                                mimeType = document.mimeType,
                                                onError = viewModel::showMessage,
                                            )
                                        }
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = Dimens.gutterSm),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (isImage) {
                                                AsyncImage(
                                                    model = File(filesDir, document.storagePath),
                                                    contentDescription = "Receipt page ${document.pageIndex + 1}",
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(RoundedCornerShape(8.dp)),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            } else {
                                                IconBubble(
                                                    icon = AppIcons.pdf,
                                                    container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                                                    content = MaterialTheme.colorScheme.tertiary,
                                                    size = 52.dp,
                                                )
                                            }
                                            Column {
                                                Text(
                                                    "Receipt page ${document.pageIndex + 1}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                Text(
                                                    "${if (isImage) "Tap to preview" else "Tap to open"} · ${maxOf(1L, document.byteSize / 1024)} KB",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteDocument(document) }) {
                                            Icon(
                                                AppIcons.delete,
                                                contentDescription = "Remove receipt page",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            state.attachments.forEachIndexed { index, attachment ->
                                if (index > 0 || state.documents.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    )
                                }
                                Surface(
                                    onClick = {
                                        openStoredFile(
                                            context = context,
                                            relativePath = attachment.storagePath,
                                            mimeType = attachment.mimeType,
                                            onError = viewModel::showMessage,
                                        )
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = Dimens.gutterSm),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            IconBubble(
                                                icon = if (attachment.mimeType == "application/pdf") AppIcons.pdf else AppIcons.document,
                                                container = MaterialTheme.colorScheme.surfaceContainer,
                                                content = MaterialTheme.colorScheme.primary,
                                            )
                                            Column {
                                                Text(
                                                    attachment.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    "Tap to open · ${maxOf(1L, attachment.byteSize / 1024)} KB",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteAttachment(attachment) }) {
                                            Icon(
                                                AppIcons.delete,
                                                contentDescription = "Remove attachment",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (purchase.ocrText.isNotBlank()) {
                    ExpandableSection(
                        title = "Extracted receipt text",
                        subtitle = "Offline OCR scan text",
                        expanded = ocrExpanded,
                        onToggle = { ocrExpanded = !ocrExpanded },
                    ) {
                        Text(
                            text = purchase.ocrText.trim(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.activity.isNotEmpty()) {
                    ExpandableSection(
                        title = "Activity timeline",
                        subtitle = count(state.activity.size, "event"),
                        expanded = timelineExpanded,
                        onToggle = { timelineExpanded = !timelineExpanded },
                    ) {
                        LongTimeline(events = state.activity)
                    }
                }

                Spacer(Modifier.height(Dimens.section))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(Dimens.pageMargin),
        )
    }

    val previewDoc = previewDocument
    if (previewDoc != null) {
        ReceiptImageViewerDialog(
            file = File(filesDir, previewDoc.storagePath),
            title = "Receipt page ${previewDoc.pageIndex + 1}",
            onDismiss = { previewDocument = null },
        )
    }

    if (showWarrantyDialog) {
        AddWarrantyDialog(
            defaultStartDate = state.purchase?.purchaseDate ?: state.today,
            items = state.items,
            onDismiss = { showWarrantyDialog = false },
            onAdd = { type, provider, start, end, itemId ->
                viewModel.addWarranty(type, provider, start, end, itemId)
                showWarrantyDialog = false
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete this purchase?") },
            text = {
                Text(
                    text = buildString {
                        append("This deletes \"${state.purchase?.title.orEmpty()}\"")
                        val also = deletionSummary(state)
                        if (also.isNotEmpty()) append(", together with $also")
                        append(". This cannot be undone.")
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete(onBack)
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }

    val editing = editingDeadline
    if (editing != null) {
        var date by remember(editing.deadline.id) {
            mutableStateOf<LocalDate?>(editing.deadline.dueDate)
        }
        AlertDialog(
            onDismissRequest = { editingDeadline = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Edit deadline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text(
                        text = "This date belongs to one deadline on the receipt. Changing it " +
                            "never moves another product's date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DateField(
                        label = editing.deadline.type.label,
                        date = date,
                        onDateChange = { date = it },
                        clearable = false,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        date?.let { viewModel.setDeadlineDate(editing.deadline.id, it) }
                        editingDeadline = null
                    },
                ) { Text("Save date") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            viewModel.deleteDeadline(editing.deadline)
                            editingDeadline = null
                        },
                    ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editingDeadline = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun ReceiptImageViewerDialog(
    file: File,
    title: String,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = file,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                offset = if (newScale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.pageMargin)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    RoundIconButton(
                        icon = AppIcons.close,
                        label = "Close preview",
                        onClick = onDismiss,
                        container = Color.Black.copy(alpha = 0.6f),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

private fun openStoredFile(
    context: Context,
    relativePath: String,
    mimeType: String,
    onError: (String) -> Unit,
) {
    val file = File(context.filesDir, relativePath)
    if (!file.exists()) {
        onError("That file is no longer stored on this device.")
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("No app installed on this device can open this file type.")
    }
}

private fun resolveFileName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) {
                val name = cursor.getString(index)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Attachment"
}

private fun deletionSummary(state: PurchaseDetailsViewModel.UiState): String = buildList {
    if (state.documents.isNotEmpty()) add(count(state.documents.size, "receipt page"))
    if (state.attachments.isNotEmpty()) add(count(state.attachments.size, "attachment"))
    if (state.deadlines.isNotEmpty()) add(count(state.deadlines.size, "deadline"))
    if (state.warranties.isNotEmpty()) add(count(state.warranties.size, "warranty", "warranties"))
    if (state.claims.isNotEmpty()) add(count(state.claims.size, "claim"))
}.joinToString(", ")

private fun count(value: Int, singular: String, plural: String = "${singular}s"): String =
    if (value == 1) "$value $singular" else "$value $plural"

private fun itemAmountMinor(item: PurchaseItemEntity): Long =
    if (item.totalMinor != 0L) item.totalMinor else (item.unitPriceMinor * item.quantity).toLong()

private fun quantityText(quantity: Double): String =
    if (quantity % 1.0 == 0.0) quantity.toLong().toString() else quantity.toString()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWarrantyDialog(
    defaultStartDate: LocalDate,
    items: List<PurchaseItemEntity>,
    onDismiss: () -> Unit,
    onAdd: (WarrantyType, String, LocalDate, LocalDate?, Long?) -> Unit,
) {
    var type by remember { mutableStateOf(WarrantyType.MANUFACTURER) }
    var selectedItemId by remember { mutableStateOf<Long?>(null) }
    var provider by remember { mutableStateOf("") }
    var start by remember { mutableStateOf<LocalDate?>(defaultStartDate) }
    var end by remember { mutableStateOf<LocalDate?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Add warranty coverage") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                ) {
                    WarrantyType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label, maxLines = 1) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
                if (items.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    ) {
                        FilterChip(
                            selected = selectedItemId == null,
                            onClick = { selectedItemId = null },
                            label = { Text("Whole purchase", maxLines = 1) },
                        )
                        items.forEach { item ->
                            FilterChip(
                                selected = selectedItemId == item.id,
                                onClick = { selectedItemId = item.id },
                                label = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
                FormField(
                    label = "Provider",
                    value = provider,
                    onValueChange = { provider = it },
                    placeholder = "e.g., AppleCare, Samsung Care+",
                    modifier = Modifier.fillMaxWidth(),
                )
                DateField(
                    label = "Coverage starts",
                    date = start,
                    onDateChange = { start = it },
                    clearable = false,
                )
                DateField(
                    label = "Coverage ends",
                    date = end,
                    onDateChange = { end = it },
                    clearable = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(type, provider, start ?: defaultStartDate, end, selectedItemId) },
            ) { Text("Add cover") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily, fontSize = 13.sp)
            } else {
                MaterialTheme.typography.bodySmall
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    badgeContainer: Color,
    badgeContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highContrast = com.receiptsense.ui.theme.LocalHighContrast.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (highContrast) {
            BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        shadowElevation = 0.dp,
        modifier = modifier.heightIn(min = 78.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.gutterMd, horizontal = Dimens.gutterXs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            OemIconBadge(
                icon = icon,
                containerColor = badgeContainer,
                contentColor = badgeContent,
                size = 38.dp,
                isCircle = true,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LongTimeline(events: List<ActivityEventEntity>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        events.forEachIndexed { index, event ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.padding(top = 5.dp),
                    ) {
                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(9.dp),
                        ) {}
                    }
                    if (index != events.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(34.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .height(34.dp),
                            ) {}
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (index == events.lastIndex) 0.dp else Dimens.gutterMd),
                ) {
                    Text(event.title, style = MaterialTheme.typography.titleSmall)
                    if (event.detail.isNotBlank()) {
                        Text(
                            event.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        Dates.format(Dates.toLocalDate(event.occurredAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}
