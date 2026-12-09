package com.receiptsense.ui.screens.claims

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.ClaimType
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.OneUiCollapsingHeader
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.components.oneUiCollapseProgress
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.extended

private enum class ClaimsFilterTab(val label: String) {
    All("All"),
    Open("Open"),
    Resolved("Resolved"),
}

@Composable
fun ClaimsScreen(
    onOpenClaim: (Long) -> Unit,
    onAddPurchase: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ClaimsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filterTab by remember { mutableStateOf(ClaimsFilterTab.All) }
    val listState = rememberLazyListState()
    val collapseProgress by remember {
        derivedStateOf { listState.oneUiCollapseProgress() }
    }

    val showOpen = filterTab == ClaimsFilterTab.All || filterTab == ClaimsFilterTab.Open
    val showResolved = filterTab == ClaimsFilterTab.All || filterTab == ClaimsFilterTab.Resolved
    val hasAnyClaims = state.open.isNotEmpty() || state.resolved.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        OneUiCollapsingHeader(
            title = "Claims",
            subtitle = "${state.open.size} active · ${state.resolved.size} resolved",
            collapseProgress = collapseProgress,
        ) {
            FilledTonalButton(
                onClick = { viewModel.openSheet() },
                shape = RoundedCornerShape(50),
                enabled = state.purchases.isNotEmpty(),
                modifier = Modifier.testTag("claims_new_button"),
            ) {
                Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Dimens.gutterXs))
                Text("New claim")
            }
            RoundIconButton(
                icon = AppIcons.search,
                label = "Search vault",
                onClick = onOpenSearch,
                modifier = Modifier.testTag("claims_search_button"),
            )
            RoundIconButton(
                icon = AppIcons.settings,
                label = "Settings",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("claims_settings_button"),
            )
        }

        if (hasAnyClaims) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
            ) {
                ClaimsFilterTab.entries.forEachIndexed { index, tab ->
                    val label = when (tab) {
                        ClaimsFilterTab.All -> "All (${state.open.size + state.resolved.size})"
                        ClaimsFilterTab.Open -> "Open (${state.open.size})"
                        ClaimsFilterTab.Resolved -> "Resolved (${state.resolved.size})"
                    }
                    SegmentedButton(
                        selected = filterTab == tab,
                        onClick = { filterTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ClaimsFilterTab.entries.size,
                        ),
                        modifier = Modifier.testTag("claims_tab_${tab.name.lowercase()}"),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (!hasAnyClaims && !state.loading) {
            EmptyState(
                icon = AppIcons.claims,
                illustrationRes = R.drawable.img_vault_shield_1796579267878,
                title = "No claims yet",
                message = "If something breaks, record the claim here and keep every call, ticket and repair in one place.",
                actionLabel = if (state.purchases.isEmpty()) "Add a purchase first" else "Start a claim",
                onAction = {
                    if (state.purchases.isEmpty()) onAddPurchase() else viewModel.openSheet()
                },
            )
        } else if (
            (filterTab == ClaimsFilterTab.Open && state.open.isEmpty()) ||
            (filterTab == ClaimsFilterTab.Resolved && state.resolved.isEmpty())
        ) {
            EmptyState(
                icon = AppIcons.claims,
                title = if (filterTab == ClaimsFilterTab.Open) "No open claims" else "No resolved claims",
                message = if (filterTab == ClaimsFilterTab.Open) {
                    "Everything you have claimed is already resolved."
                } else {
                    "Resolved or rejected claims will appear here."
                },
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = Dimens.pageMargin,
                    end = Dimens.pageMargin,
                    top = Dimens.gutterSm,
                    bottom = 144.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            ) {
                if (showOpen && state.open.isNotEmpty()) {
                    if (filterTab == ClaimsFilterTab.All) {
                        item { SectionLabel("Open") }
                    }
                    items(state.open, key = { "open-${it.claim.id}" }) { card ->
                        ClaimCard(card = card, onClick = { onOpenClaim(card.claim.id) })
                    }
                }
                if (showResolved && state.resolved.isNotEmpty()) {
                    if (filterTab == ClaimsFilterTab.All) {
                        item { SectionLabel("Resolved") }
                    }
                    items(state.resolved, key = { "resolved-${it.claim.id}" }) { card ->
                        ClaimCard(card = card, onClick = { onOpenClaim(card.claim.id) })
                    }
                }
            }
        }
    }

    if (state.sheetOpen) {
        NewClaimSheet(
            purchases = state.purchases,
            preselectedPurchaseId = state.preselectedPurchaseId,
            onLoadItems = viewModel::itemsFor,
            onDismiss = viewModel::closeSheet,
            onCreate = viewModel::createClaim,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Dimens.gutterXs, start = 6.dp),
    )
}

@Composable
private fun ClaimCard(card: ClaimsViewModel.Card, onClick: () -> Unit) {
    val activeStep = when (card.claim.status) {
        ClaimStatus.OPEN -> 1
        ClaimStatus.AWAITING_RESPONSE, ClaimStatus.IN_PROGRESS -> 2
        ClaimStatus.RESOLVED, ClaimStatus.REJECTED -> 3
    }
    val stepColor = when (card.claim.status) {
        ClaimStatus.RESOLVED -> MaterialTheme.extended.success
        ClaimStatus.REJECTED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val stageLabels = listOf(
        "Opened",
        "In review",
        if (card.claim.status == ClaimStatus.REJECTED) "Rejected" else "Resolved",
    )

    ElevatedCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Avatar(initials = initialsOf(card.purchaseTitle), seed = card.purchaseTitle)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = card.purchaseTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (card.claim.referenceNumber.isBlank()) {
                            "${card.claim.type.label} · ${Dates.formatShort(card.claim.openedDate)}"
                        } else {
                            "Ref ${card.claim.referenceNumber} · ${card.claim.type.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(Dimens.gutterSm))
            StatusPill(
                text = card.claim.status.label,
                tone = when (card.claim.status) {
                    ClaimStatus.RESOLVED -> PillTone.Success
                    ClaimStatus.REJECTED -> PillTone.Expired
                    else -> PillTone.Warning
                },
            )
        }

        Spacer(Modifier.height(Dimens.gutterMd))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (step in 1..3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (step <= activeStep) stepColor
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                stageLabels.forEachIndexed { idx, stage ->
                    val reached = (idx + 1) <= activeStep
                    Text(
                        text = stage,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if ((idx + 1) == activeStep) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (reached) stepColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (card.claim.problem.isNotBlank()) {
            Spacer(Modifier.height(Dimens.gutterMd))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Spacer(Modifier.height(Dimens.gutterSm))
            Text(
                text = card.claim.problem,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewClaimSheet(
    purchases: List<PurchaseEntity>,
    preselectedPurchaseId: Long?,
    onLoadItems: suspend (Long) -> List<PurchaseItemEntity>,
    onDismiss: () -> Unit,
    onCreate: (Long, Long?, ClaimType, String, String, String, String, String, String) -> Unit,
) {
    var purchase by remember(purchases, preselectedPurchaseId) {
        mutableStateOf(
            purchases.firstOrNull { it.id == preselectedPurchaseId } ?: purchases.firstOrNull(),
        )
    }
    var items by remember(purchase?.id) { mutableStateOf<List<PurchaseItemEntity>>(emptyList()) }
    var item by remember(purchase?.id) { mutableStateOf<PurchaseItemEntity?>(null) }
    LaunchedEffect(purchase?.id) {
        items = purchase?.id?.let { onLoadItems(it) } ?: emptyList()
    }
    var type by remember { mutableStateOf(ClaimType.REPAIR) }
    var problem by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var purchaseMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutterXl, vertical = Dimens.gutterMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
        ) {
            Text("Start a claim", style = MaterialTheme.typography.headlineSmall)

            PickerField(
                label = "Purchase",
                value = purchase?.title ?: "Choose a purchase",
                expanded = purchaseMenu,
                onExpand = { purchaseMenu = true },
                onDismiss = { purchaseMenu = false },
            ) {
                purchases.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.title) },
                        onClick = {
                            purchase = option
                            purchaseMenu = false
                        },
                    )
                }
            }

            // A receipt can hold several products: the claim names the one it is about.
            if (items.isNotEmpty()) {
                PickerField(
                    label = "Product on the receipt",
                    value = item?.name ?: "Whole purchase",
                    expanded = itemMenu,
                    onExpand = { itemMenu = true },
                    onDismiss = { itemMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Whole purchase") },
                        onClick = {
                            item = null
                            itemMenu = false
                        },
                    )
                    HorizontalDivider()
                    items.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            onClick = {
                                item = option
                                itemMenu = false
                            },
                        )
                    }
                }
            }

            PickerField(
                label = "Claim type",
                value = type.label,
                expanded = typeMenu,
                onExpand = { typeMenu = true },
                onDismiss = { typeMenu = false },
            ) {
                ClaimType.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            type = option
                            typeMenu = false
                        },
                    )
                }
            }

            FormField(
                label = "What happened?",
                value = problem,
                onValueChange = { problem = it },
                placeholder = "Describe the defect, damage, or issue",
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            FormField(
                label = "Reference / ticket number",
                value = reference,
                onValueChange = { reference = it },
                placeholder = "Optional case ID",
                modifier = Modifier.fillMaxWidth(),
            )
            FormField(
                label = "Support contact or agent",
                value = contactName,
                onValueChange = { contactName = it },
                placeholder = "Optional name",
                modifier = Modifier.fillMaxWidth(),
            )
            FormField(
                label = "Support phone",
                value = phone,
                onValueChange = { phone = it },
                keyboardType = KeyboardType.Phone,
                modifier = Modifier.fillMaxWidth(),
            )
            FormField(
                label = "Support email",
                value = email,
                onValueChange = { email = it },
                keyboardType = KeyboardType.Email,
                modifier = Modifier.fillMaxWidth(),
            )

            PrimaryButton(
                label = "Save claim record",
                onClick = {
                    onCreate(
                        purchase?.id ?: 0L,
                        item?.id,
                        type,
                        problem,
                        reference,
                        contactName,
                        phone,
                        email,
                        purchase?.currencyCode ?: "USD",
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_claim_button"),
                enabled = purchase != null && problem.isNotBlank(),
            )
            Spacer(Modifier.height(Dimens.gutterLg))
        }
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            Surface(
                onClick = onExpand,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(Dimens.gutterLg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(AppIcons.chevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
                content()
            }
        }
    }
}
