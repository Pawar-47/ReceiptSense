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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.ClaimType
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.initialsOf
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
    viewModel: ClaimsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filterTab by remember { mutableStateOf(ClaimsFilterTab.All) }

    val showOpen = filterTab == ClaimsFilterTab.All || filterTab == ClaimsFilterTab.Open
    val showResolved = filterTab == ClaimsFilterTab.All || filterTab == ClaimsFilterTab.Resolved
    val hasAnyClaims = state.open.isNotEmpty() || state.resolved.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Claims & repairs", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${state.open.size} active · ${state.resolved.size} resolved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = { viewModel.openSheet() },
                shape = RoundedCornerShape(12.dp),
                enabled = state.purchases.isNotEmpty(),
                modifier = Modifier.testTag("claims_new_button"),
            ) {
                Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Dimens.gutterXs))
                Text("New claim")
            }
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = Dimens.pageMargin,
                    end = Dimens.pageMargin,
                    top = Dimens.gutterSm,
                    bottom = 96.dp,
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
            onDismiss = viewModel::closeSheet,
            onCreate = viewModel::createClaim,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = Dimens.gutterXs),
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
                            "${card.claim.type.label} · ${Dates.format(card.claim.openedDate)}"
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (step in 1..3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (step <= activeStep) stepColor
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                )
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
    onDismiss: () -> Unit,
    onCreate: (Long, ClaimType, String, String, String, String, String, String) -> Unit,
) {
    var purchase by remember(purchases, preselectedPurchaseId) {
        mutableStateOf(
            purchases.firstOrNull { it.id == preselectedPurchaseId } ?: purchases.firstOrNull(),
        )
    }
    var type by remember { mutableStateOf(ClaimType.REPAIR) }
    var problem by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var purchaseMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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

            OutlinedTextField(
                value = problem,
                onValueChange = { problem = it },
                label = { Text("What happened?") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it },
                label = { Text("Reference / ticket number") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text("Support contact or agent") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Support phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Support email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )

            PrimaryButton(
                label = "Save claim record",
                onClick = {
                    onCreate(
                        purchase?.id ?: 0L,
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
                shape = MaterialTheme.shapes.medium,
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
