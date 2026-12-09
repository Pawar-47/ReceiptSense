package com.receiptsense.ui.screens.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.db.model.PurchaseSummary
import com.receiptsense.ui.components.AmountText
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.OemSearchBar
import com.receiptsense.ui.components.OneUiCollapsingHeader
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ProtectionProgressBar
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.countdownColor
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.components.oneUiCollapseProgress
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountStyle
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasesScreen(
    onOpenPurchase: (Long) -> Unit,
    onAddPurchase: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: PurchasesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filterSheetOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val collapseProgress by remember {
        derivedStateOf { listState.oneUiCollapseProgress() }
    }

    val activeCategory = remember(state.categories, state.filters.categoryId) {
        state.categories.firstOrNull { it.id == state.filters.categoryId }
    }
    val hasSheetFilter = state.filters.categoryId != null ||
        state.filters.sort != PurchasesViewModel.Sort.Newest

    // The countdown-first vault: grouped by urgency, with its own summary, whenever no
    // query or sort is reshaping the list.
    val groupedView = state.filters.query.isBlank() &&
        state.filters.sort == PurchasesViewModel.Sort.Newest &&
        state.filters.status == PurchasesViewModel.StatusFilter.Active &&
        state.rows.isNotEmpty()

    val groups = remember(state.rows, state.today) {
        buildVaultGroups(state.rows, state.today)
    }

    val countLabel = buildString {
        append(
            if (state.total == 1) "1 protected item" else "${state.total} protected items",
        )
        if (state.archivedCount > 0) {
            append(" · ${state.archivedCount} archived")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        OneUiCollapsingHeader(
            title = "Vault",
            subtitle = countLabel,
            collapseProgress = collapseProgress,
        ) {
            RoundIconButton(
                icon = AppIcons.search,
                label = "Global search",
                onClick = onOpenSearch,
                modifier = Modifier.testTag("purchases_global_search_button"),
            )
            RoundIconButton(
                icon = AppIcons.tune,
                label = "Filter and sort",
                onClick = { filterSheetOpen = true },
                tint = if (hasSheetFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                container = if (hasSheetFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.testTag("purchases_sort_button"),
            )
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
            placeholder = "Filter vault by product, store, or serial…",
            inputTestTag = "purchases_search_input",
            clearTestTag = "purchases_search_clear",
            modifier = Modifier.padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
        )

        UnifiedFilterBar(
            selectedStatus = state.filters.status,
            archivedCount = state.archivedCount,
            activeCategory = activeCategory,
            categories = state.categories,
            categoryCounts = state.categoryCounts,
            total = state.total,
            sort = state.filters.sort,
            onSelectStatus = viewModel::setStatusFilter,
            onSelectCategory = viewModel::setCategory,
            onClearCategory = { viewModel.setCategory(null) },
            onOpenFilterSheet = { filterSheetOpen = true },
        )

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
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = Dimens.pageMargin,
                    end = Dimens.pageMargin,
                    top = Dimens.gutterXs,
                    bottom = 144.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            ) {
                if (groupedView) {
                    item(key = "vault-summary") {
                        VaultSummaryCard(
                            state = state,
                            endingSoon = groups.firstOrNull { it.label == "Ending soon" }?.rows?.size ?: 0,
                        )
                    }
                    groups.forEach { group ->
                        item(key = "header-${group.label}") {
                            GroupHeader(
                                label = group.label,
                                count = group.rows.size,
                                tone = group.tone,
                                icon = group.icon,
                            )
                        }
                        items(group.rows, key = { it.purchase.id }) { row ->
                            PurchaseCard(
                                row = row,
                                today = state.today,
                                onClick = { onOpenPurchase(row.purchase.id) },
                            )
                        }
                    }
                } else {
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

    if (filterSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        VaultFilterSheet(
            categories = state.categories,
            selectedCategoryId = state.filters.categoryId,
            selectedSort = state.filters.sort,
            onSelectCategory = viewModel::setCategory,
            onSelectSort = viewModel::setSort,
            onClearAll = viewModel::clearFilters,
            onDismiss = { filterSheetOpen = false },
            sheetState = sheetState,
        )
    }
}

/** One urgency group of the vault list: its header tone and the receipts in it. */
private data class VaultGroup(
    val label: String,
    val tone: PillTone,
    val icon: ImageVector,
    val rows: List<PurchaseSummary>,
)

/** The soonest day this receipt's return window or warranty closes, whatever it is. */
private fun soonestDaysLeft(row: PurchaseSummary, today: LocalDate): Long? =
    listOfNotNull(
        row.nextReturnDue?.let { ChronoUnit.DAYS.between(today, it) },
        row.warrantyEnd?.let { ChronoUnit.DAYS.between(today, it) },
    ).minOrNull()

/** The vault read by time: what ends within a month, what is covered, what has no dates. */
private fun buildVaultGroups(rows: List<PurchaseSummary>, today: LocalDate): List<VaultGroup> {
    val ending = rows.filter { (soonestDaysLeft(it, today) ?: Long.MAX_VALUE) <= 30L }
        .sortedBy { soonestDaysLeft(it, today) ?: Long.MAX_VALUE }
    val covered = rows.filter { row ->
        val days = soonestDaysLeft(row, today)
        days != null && days > 30L
    }.sortedBy { soonestDaysLeft(it, today) ?: Long.MAX_VALUE }
    val plain = rows.filter { soonestDaysLeft(it, today) == null }
        .sortedByDescending { it.purchase.purchaseDate }
    return buildList {
        if (ending.isNotEmpty()) {
            add(VaultGroup("Ending soon", PillTone.Warning, AppIcons.warning, ending))
        }
        if (covered.isNotEmpty()) {
            add(VaultGroup("Under warranty", PillTone.Success, AppIcons.verified, covered))
        }
        if (plain.isNotEmpty()) {
            add(VaultGroup("No coverage yet", PillTone.Neutral, AppIcons.purchases, plain))
        }
    }
}

@Composable
private fun GroupHeader(
    label: String,
    count: Int,
    tone: PillTone,
    icon: ImageVector,
) {
    Row(
        modifier = Modifier.padding(start = 4.dp, top = Dimens.gutterXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OemIconBadge(
            icon = icon,
            containerColor = countdownColor(tone),
            contentColor = MaterialTheme.colorScheme.surface,
            size = 22.dp,
            isCircle = true,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VaultSummaryCard(
    state: PurchasesViewModel.UiState,
    endingSoon: Int,
) {
    ElevatedCard(onClick = null) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
            Text(
                text = "Protected value",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = Money.format(state.protectedMinor, state.currency),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                StatusPill(
                    text = if (state.total == 1) "1 item" else "${state.total} items",
                    tone = PillTone.Neutral,
                    icon = AppIcons.purchases,
                )
                if (endingSoon > 0) {
                    StatusPill(
                        text = "$endingSoon ending soon",
                        tone = PillTone.Warning,
                        icon = AppIcons.warning,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedFilterBar(
    selectedStatus: PurchasesViewModel.StatusFilter,
    archivedCount: Int,
    activeCategory: CategoryEntity?,
    categories: List<CategoryEntity>,
    categoryCounts: Map<Long, Int>,
    total: Int,
    sort: PurchasesViewModel.Sort,
    onSelectStatus: (PurchasesViewModel.StatusFilter) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClearCategory: () -> Unit,
    onOpenFilterSheet: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PurchasesViewModel.StatusFilter.entries.forEach { option ->
            if (option == PurchasesViewModel.StatusFilter.Archived && archivedCount == 0 && selectedStatus != option) {
                return@forEach
            }
            val label = when {
                option == PurchasesViewModel.StatusFilter.Active -> "All"
                option == PurchasesViewModel.StatusFilter.Archived && archivedCount > 0 ->
                    "Archived ($archivedCount)"
                else -> option.label
            }
            FilterChip(
                selected = selectedStatus == option,
                onClick = { onSelectStatus(option) },
                label = { Text(label, maxLines = 1) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("purchases_status_${option.name.lowercase()}"),
            )
        }

        // Folder chips with their counts, so the vault is browsed the way it is filed.
        Spacer(Modifier.width(2.dp))
        FilterChip(
            selected = activeCategory == null,
            onClick = onClearCategory,
            label = { Text("All $total", maxLines = 1) },
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("purchases_category_all"),
        )
        categories.forEach { category ->
            val count = categoryCounts[category.id] ?: 0
            if (count == 0 && activeCategory?.id != category.id) return@forEach
            FilterChip(
                selected = activeCategory?.id == category.id,
                onClick = { onSelectCategory(if (activeCategory?.id == category.id) null else category.id) },
                label = { Text("${category.name} $count", maxLines = 1) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("purchases_category_${category.id}"),
            )
        }

        if (sort != PurchasesViewModel.Sort.Newest) {
            FilterChip(
                selected = true,
                onClick = onOpenFilterSheet,
                label = {
                    Text(
                        text = when (sort) {
                            PurchasesViewModel.Sort.Newest -> "Newest"
                            PurchasesViewModel.Sort.HighestValue -> "Highest value"
                            PurchasesViewModel.Sort.ExpiringSoon -> "Expiring soon"
                        },
                        maxLines = 1,
                    )
                },
                shape = RoundedCornerShape(50),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VaultFilterSheet(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    selectedSort: PurchasesViewModel.Sort,
    onSelectCategory: (Long?) -> Unit,
    onSelectSort: (PurchasesViewModel.Sort) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    sheetState: androidx.compose.material3.SheetState,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutterXl, vertical = Dimens.gutterMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort & filter", style = MaterialTheme.typography.headlineSmall)
                TextButton(
                    onClick = {
                        onClearAll()
                        onDismiss()
                    },
                ) {
                    Text("Reset")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                Text(
                    text = "Sort order",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InsetGroup {
                    PurchasesViewModel.Sort.entries.forEachIndexed { index, option ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(start = Dimens.gutterLg),
                            )
                        }
                        val label = when (option) {
                            PurchasesViewModel.Sort.Newest -> "Newest first"
                            PurchasesViewModel.Sort.HighestValue -> "Highest value"
                            PurchasesViewModel.Sort.ExpiringSoon -> "Expiring soon"
                        }
                        Surface(
                            onClick = { onSelectSort(option) },
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchases_sort_${option.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterSm),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                                RadioButton(
                                    selected = selectedSort == option,
                                    onClick = { onSelectSort(option) },
                                )
                            }
                        }
                    }
                }
            }

            if (categories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All categories", maxLines = 1) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("purchases_category_all"),
                        )
                        categories.forEach { category ->
                            FilterChip(
                                selected = selectedCategoryId == category.id,
                                onClick = {
                                    onSelectCategory(if (selectedCategoryId == category.id) null else category.id)
                                },
                                label = { Text(category.name, maxLines = 1) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("purchases_category_${category.id}"),
                            )
                        }
                    }
                }
            }

            PrimaryButton(
                label = "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Dimens.gutterMd))
        }
    }
}

/**
 * A vault card reads like the warranty list does: the countdown the person cares about
 * stands at the right in its urgency colour, the price sits beneath it, and the thin
 * progress bar under the card shows how much of that window is left.
 */
@Composable
private fun PurchaseCard(
    row: PurchaseSummary,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val purchase = row.purchase
    val returnDue = row.nextReturnDue
    val returnDays = returnDue?.let { ChronoUnit.DAYS.between(today, it) }
    val warrantyEnd = row.warrantyEnd
    val warrantyDays = warrantyEnd?.let { ChronoUnit.DAYS.between(today, it) }

    // The countdown shown first: the window that closes soonest, or the cover that ended.
    val primaryLabel: String
    val primaryTone: PillTone
    when {
        returnDue != null && returnDays != null && returnDays >= 0 -> {
            primaryLabel = Dates.countdownUnits(returnDue, today)
            primaryTone = deadlineTone(returnDays)
        }
        warrantyEnd != null && warrantyDays != null && warrantyDays >= 0 -> {
            primaryLabel = Dates.countdownUnits(warrantyEnd, today)
            primaryTone = deadlineTone(warrantyDays)
        }
        returnDue != null && returnDays != null -> {
            primaryLabel = Dates.countdownUnits(returnDue, today)
            primaryTone = PillTone.Expired
        }
        warrantyEnd != null -> {
            primaryLabel = "Warranty ended"
            primaryTone = PillTone.Expired
        }
        else -> {
            primaryLabel = ""
            primaryTone = PillTone.Neutral
        }
    }

    // The bar always tells the same story the countdown does: how much of that window is left.
    val barProgress: Float?
    val barTone: PillTone
    when {
        returnDue != null && returnDays != null && returnDays >= 0 -> {
            barProgress = (returnDays.toFloat() / 30f).coerceIn(0.06f, 1f)
            barTone = deadlineTone(returnDays)
        }
        warrantyEnd != null && warrantyDays != null && warrantyDays >= 0 -> {
            val total = maxOf(1L, ChronoUnit.DAYS.between(purchase.purchaseDate, warrantyEnd))
            barProgress = (warrantyDays.toFloat() / total).coerceIn(0.06f, 1f)
            barTone = deadlineTone(warrantyDays)
        }
        warrantyEnd != null && warrantyDays != null && warrantyDays < 0 -> {
            barProgress = 0.04f
            barTone = PillTone.Expired
        }
        else -> {
            barProgress = null
            barTone = PillTone.Neutral
        }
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
            Spacer(Modifier.width(Dimens.gutterMd))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (primaryLabel.isNotBlank()) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        ),
                        color = countdownColor(primaryTone),
                    )
                }
                AmountText(
                    amountMinor = purchase.totalAmountMinor,
                    currencyCode = purchase.currencyCode,
                    style = DollarAmountStyle,
                )
            }
        }

        if (barProgress != null) {
            Spacer(Modifier.height(Dimens.gutterMd))
            ProtectionProgressBar(progress = barProgress, tone = barTone)
        }

        if (purchase.isArchived || row.openClaims > 0) {
            Spacer(Modifier.height(Dimens.gutterMd))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (purchase.isArchived) {
                    StatusPill(
                        text = "Archived",
                        tone = PillTone.Neutral,
                        icon = AppIcons.archive,
                    )
                }
                if (row.openClaims > 0) {
                    StatusPill(
                        text = if (row.openClaims == 1) "1 open claim" else "${row.openClaims} open claims",
                        tone = PillTone.Warning,
                        icon = AppIcons.claims,
                    )
                }
            }
        }
    }
}
