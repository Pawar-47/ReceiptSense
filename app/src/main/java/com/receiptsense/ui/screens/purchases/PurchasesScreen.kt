package com.receiptsense.ui.screens.purchases

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.model.PurchaseSummary
import com.receiptsense.ui.components.AmountText
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.OemSearchBar
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.ProtectionProgressBar
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountStyle
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun PurchasesScreen(
    onOpenPurchase: (Long) -> Unit,
    onAddPurchase: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: PurchasesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                val countLabel = buildString {
                    append(
                        if (state.total == 1) "1 protected item" else "${state.total} protected items",
                    )
                    if (state.archivedCount > 0) {
                        append(" · ${state.archivedCount} archived")
                    }
                }
                Text(
                    text = "Purchases",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RoundIconButton(
                icon = AppIcons.settings,
                label = "Settings",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("purchases_settings_button"),
            )
        }

        OemSearchBar(
            value = state.filters.query,
            onValueChange = viewModel::setQuery,
            placeholder = "Search product, store, or serial…",
            inputTestTag = "purchases_search_input",
            clearTestTag = "purchases_search_clear",
            modifier = Modifier.padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
        )

        StatusFilterChips(
            selected = state.filters.status,
            archivedCount = state.archivedCount,
            onSelect = viewModel::setStatusFilter,
        )

        if (state.categories.isNotEmpty()) {
            CategoryChips(
                categories = state.categories,
                selectedId = state.filters.categoryId,
                onSelect = viewModel::setCategory,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (state.rows.size == 1) "Showing 1 purchase" else "Showing ${state.rows.size} purchases",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SortMenu(sort = state.filters.sort, onSort = viewModel::setSort)
        }

        if (state.rows.isEmpty() && !state.loading) {
            if (state.total == 0 && state.archivedCount == 0) {
                EmptyState(
                    icon = AppIcons.purchases,
                    illustrationRes = R.drawable.img_vault_shield_1796579267878,
                    title = "No purchases yet",
                    message = "Add a receipt and ReceiptSense will watch the return window and warranty for you.",
                    actionLabel = "Add purchase",
                    onAction = onAddPurchase,
                )
            } else {
                EmptyState(
                    icon = AppIcons.search,
                    illustrationRes = R.drawable.img_empty_search_1796579267935,
                    title = "Nothing matches",
                    message = "Try a different filter, store, product or serial number.",
                    actionLabel = "Clear filters",
                    onAction = viewModel::clearFilters,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = Dimens.pageMargin,
                    end = Dimens.pageMargin,
                    top = Dimens.gutterXs,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            ) {
                items(state.rows, key = { it.purchase.id }) { row ->
                    PurchaseCard(
                        row = row,
                        today = state.today,
                        onClick = { onOpenPurchase(row.purchase.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusFilterChips(
    selected: PurchasesViewModel.StatusFilter,
    archivedCount: Int,
    onSelect: (PurchasesViewModel.StatusFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = Dimens.pageMargin, end = Dimens.pageMargin, top = Dimens.gutterXs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
    ) {
        PurchasesViewModel.StatusFilter.entries.forEach { option ->
            if (option == PurchasesViewModel.StatusFilter.Archived && archivedCount == 0 && selected != option) {
                return@forEach
            }
            val label = if (option == PurchasesViewModel.StatusFilter.Archived && archivedCount > 0) {
                "Archived ($archivedCount)"
            } else {
                option.label
            }
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(label, maxLines = 1) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("purchases_status_${option.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun CategoryChips(
    categories: List<com.receiptsense.data.db.entity.CategoryEntity>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.pageMargin),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
    ) {
        FilterChip(
            selected = selectedId == null,
            onClick = { onSelect(null) },
            label = { Text("All categories", maxLines = 1) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("purchases_category_all"),
        )
        categories.forEach { category ->
            FilterChip(
                selected = selectedId == category.id,
                onClick = { onSelect(if (selectedId == category.id) null else category.id) },
                label = { Text(category.name, maxLines = 1) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("purchases_category_${category.id}"),
            )
        }
    }
}

@Composable
private fun SortMenu(sort: PurchasesViewModel.Sort, onSort: (PurchasesViewModel.Sort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("purchases_sort_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(AppIcons.schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = when (sort) {
                        PurchasesViewModel.Sort.Newest -> "Newest first"
                        PurchasesViewModel.Sort.HighestValue -> "Highest value"
                        PurchasesViewModel.Sort.ExpiringSoon -> "Expiring soon"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PurchasesViewModel.Sort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            when (option) {
                                PurchasesViewModel.Sort.Newest -> "Newest first"
                                PurchasesViewModel.Sort.HighestValue -> "Highest value"
                                PurchasesViewModel.Sort.ExpiringSoon -> "Expiring soon"
                            },
                        )
                    },
                    onClick = {
                        onSort(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PurchaseCard(
    row: PurchaseSummary,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val purchase = row.purchase
    val returnDue = row.nextReturnDue
    val returnDays = returnDue?.let { ChronoUnit.DAYS.between(today, it) }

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
                Avatar(
                    initials = initialsOf(purchase.merchantName.ifBlank { purchase.title }),
                    seed = purchase.merchantName.ifBlank { purchase.title },
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (row.itemCount > 1 && purchase.merchantName.isNotBlank()) {
                            purchase.merchantName
                        } else {
                            purchase.title
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(purchase.merchantName, Dates.format(purchase.purchaseDate))
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.itemCount > 1) {
                        Text(
                            text = "${row.itemCount} products · ${row.itemNames.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(Dimens.gutterSm))
            AmountText(
                amountMinor = purchase.totalAmountMinor,
                currencyCode = purchase.currencyCode,
                style = DollarAmountStyle,
            )
        }

        if (returnDue != null && returnDays != null && returnDays in 0..30) {
            Spacer(Modifier.height(Dimens.gutterMd))
            ProtectionProgressBar(
                progress = (returnDays.toFloat() / 30f).coerceIn(0.06f, 1f),
                tone = deadlineTone(returnDays),
            )
        }

        Spacer(Modifier.height(Dimens.gutterMd))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        Spacer(Modifier.height(Dimens.gutterSm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                purchase.isArchived -> StatusPill(
                    text = "Archived",
                    tone = PillTone.Neutral,
                    icon = AppIcons.archive,
                )
                row.openClaims > 0 -> StatusPill(
                    text = if (row.openClaims == 1) "1 open claim" else "${row.openClaims} open claims",
                    tone = PillTone.Warning,
                    icon = AppIcons.claims,
                )
                row.warrantyEnd != null && row.warrantyEnd.isBefore(today) -> StatusPill(
                    text = "Warranty ended",
                    tone = PillTone.Neutral,
                    icon = AppIcons.verified,
                )
                row.warrantyEnd != null -> StatusPill(
                    text = "Warranty to ${Dates.formatShort(row.warrantyEnd)}",
                    tone = PillTone.Success,
                    icon = AppIcons.verified,
                )
                else -> Text(
                    text = "Receipt saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ReturnWindowLabel(due = returnDue, days = returnDays)
        }
    }
}

@Composable
private fun ReturnWindowLabel(due: LocalDate?, days: Long?) {
    if (due == null || days == null || days < 0) {
        Text(
            text = "Return closed",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        return
    }
    if (days <= 7) {
        StatusPill(text = "Return ${Dates.countdown(due)}", tone = PillTone.Warning)
    } else {
        Text(
            text = "Return ${Dates.countdown(due)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
