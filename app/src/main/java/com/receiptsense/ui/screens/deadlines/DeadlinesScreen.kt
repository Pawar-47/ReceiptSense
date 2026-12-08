package com.receiptsense.ui.screens.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.entity.PurchaseWithItems
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.ui.components.CircularCheckButton
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OneUiCollapsingHeader
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.components.oneUiCollapseProgress
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalHighContrast
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

private enum class UrgencyBucket { OVERDUE, WEEK, LATER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeadlinesScreen(
    onOpenPurchase: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DeadlinesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var urgencyFilter by remember { mutableStateOf<UrgencyBucket?>(null) }
    val listState = rememberLazyListState()
    val collapseProgress by remember {
        derivedStateOf { listState.oneUiCollapseProgress() }
    }

    val allActive = remember(state.groups, state.statusTab) {
        if (state.statusTab == DeadlinesViewModel.StatusTab.Active) {
            state.groups.flatMap { it.items }
        } else {
            emptyList()
        }
    }
    val overdueCount = remember(allActive) { allActive.count { it.days < 0 } }
    val weekCount = remember(allActive) { allActive.count { it.days in 0..7 } }
    val laterCount = remember(allActive) { allActive.count { it.days > 7 } }

    val displayedGroups = remember(state.groups, state.statusTab, urgencyFilter) {
        val bucket = urgencyFilter
        if (state.statusTab != DeadlinesViewModel.StatusTab.Active || bucket == null) {
            state.groups
        } else {
            state.groups.mapNotNull { group ->
                val filteredItems = group.items.filter { item ->
                    when (bucket) {
                        UrgencyBucket.OVERDUE -> item.days < 0
                        UrgencyBucket.WEEK -> item.days in 0..7
                        UrgencyBucket.LATER -> item.days > 7
                    }
                }
                if (filteredItems.isEmpty()) null else group.copy(items = filteredItems)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        OneUiCollapsingHeader(
            title = "Deadlines",
            subtitle = if (state.activeCount == 1) "1 active deadline" else "${state.activeCount} active deadlines",
            collapseProgress = collapseProgress,
        ) {
            FilledTonalButton(
                onClick = viewModel::openSheet,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("deadlines_new_button"),
            ) {
                Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Dimens.gutterXs))
                Text("New")
            }
            RoundIconButton(
                icon = AppIcons.search,
                label = "Search vault",
                onClick = onOpenSearch,
                modifier = Modifier.testTag("deadlines_search_button"),
            )
            RoundIconButton(
                icon = AppIcons.settings,
                label = "Settings",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("deadlines_settings_button"),
            )
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
        ) {
            DeadlinesViewModel.StatusTab.entries.forEachIndexed { index, tab ->
                val count = if (tab == DeadlinesViewModel.StatusTab.Active) {
                    state.activeCount
                } else {
                    state.handledCount
                }
                SegmentedButton(
                    selected = state.statusTab == tab,
                    onClick = {
                        urgencyFilter = null
                        viewModel.setStatusTab(tab)
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = DeadlinesViewModel.StatusTab.entries.size,
                    ),
                    modifier = Modifier.testTag("deadlines_tab_${tab.name.lowercase()}"),
                ) {
                    Text("${tab.label} ($count)", maxLines = 1)
                }
            }
        }

        if (state.statusTab == DeadlinesViewModel.StatusTab.Active && state.groups.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                UrgencyFilterTile(
                    count = overdueCount,
                    label = "Overdue",
                    selected = urgencyFilter == UrgencyBucket.OVERDUE,
                    container = if (overdueCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                    content = if (overdueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        urgencyFilter = if (urgencyFilter == UrgencyBucket.OVERDUE) null else UrgencyBucket.OVERDUE
                    },
                    modifier = Modifier.weight(1f),
                )
                UrgencyFilterTile(
                    count = weekCount,
                    label = "Next 7 days",
                    selected = urgencyFilter == UrgencyBucket.WEEK,
                    container = if (weekCount > 0) MaterialTheme.extended.warningContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                    content = if (weekCount > 0) MaterialTheme.extended.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        urgencyFilter = if (urgencyFilter == UrgencyBucket.WEEK) null else UrgencyBucket.WEEK
                    },
                    modifier = Modifier.weight(1f),
                )
                UrgencyFilterTile(
                    count = laterCount,
                    label = "Upcoming",
                    selected = urgencyFilter == UrgencyBucket.LATER,
                    container = MaterialTheme.extended.successContainer,
                    content = MaterialTheme.extended.onSuccessContainer,
                    onClick = {
                        urgencyFilter = if (urgencyFilter == UrgencyBucket.LATER) null else UrgencyBucket.LATER
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
        ) {
            DeadlinesViewModel.Filter.entries.forEach { option ->
                FilterChip(
                    selected = state.filter == option,
                    onClick = { viewModel.setFilter(option) },
                    label = { Text(option.label, maxLines = 1) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("deadlines_filter_${option.name.lowercase()}"),
                )
            }
        }

        if (displayedGroups.isEmpty() && !state.loading) {
            val isHandled = state.statusTab == DeadlinesViewModel.StatusTab.Handled
            EmptyState(
                icon = AppIcons.deadlines,
                illustrationRes = if (isHandled || urgencyFilter != null) null else R.drawable.img_vault_shield_1796579267878,
                title = when {
                    urgencyFilter != null -> "None in this window"
                    isHandled -> "No handled deadlines"
                    else -> "No deadlines to watch"
                },
                message = when {
                    urgencyFilter != null -> "Tap the summary card again or show all deadlines."
                    isHandled -> "Deadlines you mark as done move here so you can reopen or remove them later."
                    else -> "Add a purchase with a return window or warranty and it will show up here."
                },
                actionLabel = when {
                    urgencyFilter != null -> "Show all"
                    isHandled -> null
                    else -> "Add a deadline"
                },
                onAction = when {
                    urgencyFilter != null -> ({ urgencyFilter = null })
                    isHandled -> null
                    else -> viewModel::openSheet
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
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
            ) {
                displayedGroups.forEach { group ->
                    item(key = "group-${group.label}") {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (group.overdue) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            InsetGroup {
                                group.items.forEachIndexed { index, item ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
                                            modifier = Modifier.padding(start = 60.dp),
                                        )
                                    }
                                    DeadlineRow(
                                        item = item,
                                        onClick = { onOpenPurchase(item.purchaseId) },
                                        onHandled = { viewModel.markHandled(item.deadline.id) },
                                        onReopen = { viewModel.reopen(item.deadline.id) },
                                        onSnooze = { days -> viewModel.snooze(item.deadline.id, days) },
                                        onDelete = { viewModel.deleteDeadline(item.deadline) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.sheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        NewDeadlineSheet(
            purchases = state.purchases,
            defaultDueDate = state.defaultDueDate,
            onDismiss = viewModel::closeSheet,
            onCreate = viewModel::createDeadline,
            sheetState = sheetState,
        )
    }
}

@Composable
private fun UrgencyFilterTile(
    count: Int,
    label: String,
    selected: Boolean,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highContrast = LocalHighContrast.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = container,
        contentColor = content,
        border = when {
            selected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            highContrast -> BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeadlineRow(
    item: DeadlinesViewModel.Item,
    onClick: () -> Unit,
    onHandled: () -> Unit,
    onReopen: () -> Unit,
    onSnooze: (Long) -> Unit,
    onDelete: () -> Unit,
) {
    val isHandled = item.deadline.status == DeadlineStatus.HANDLED
    val tone = if (isHandled) PillTone.Neutral else deadlineTone(item.days)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularCheckButton(
                checked = isHandled,
                contentDescription = if (isHandled) "Reopen deadline" else "Mark handled",
                onClick = if (isHandled) onReopen else onHandled,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.gutterSm),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        item.merchant,
                        item.deadline.type.label,
                        Dates.formatShort(item.deadline.dueDate),
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            StatusPill(
                text = if (isHandled) "Handled" else Dates.countdownShort(item.deadline.dueDate),
                tone = tone,
            )

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        AppIcons.more,
                        contentDescription = "Deadline actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Open purchase") },
                        onClick = {
                            menuExpanded = false
                            onClick()
                        },
                    )
                    if (!isHandled) {
                        DropdownMenuItem(
                            text = { Text("Snooze 3 days") },
                            onClick = {
                                menuExpanded = false
                                onSnooze(3L)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Snooze 7 days") },
                            onClick = {
                                menuExpanded = false
                                onSnooze(7L)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Mark handled") },
                            onClick = {
                                menuExpanded = false
                                onHandled()
                            },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Reopen") },
                            onClick = {
                                menuExpanded = false
                                onReopen()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewDeadlineSheet(
    purchases: List<PurchaseWithItems>,
    defaultDueDate: LocalDate,
    onDismiss: () -> Unit,
    onCreate: (Long, Long?, DeadlineType, LocalDate, String) -> Unit,
    sheetState: androidx.compose.material3.SheetState,
) {
    var selectedPurchase by remember(purchases) { mutableStateOf(purchases.firstOrNull()) }
    var selectedItemId by remember(selectedPurchase) { mutableStateOf<Long?>(null) }
    var type by remember { mutableStateOf(DeadlineType.CUSTOM) }
    var dueDate by remember { mutableStateOf<LocalDate?>(defaultDueDate) }
    var notes by remember { mutableStateOf("") }
    var purchaseMenu by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }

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
            Text("New deadline", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Deadlines belong to a purchase so reminders can name it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PickerRow(
                label = "Purchase",
                value = selectedPurchase?.purchase?.let {
                    if (it.merchantName.isNotBlank()) "${it.title} · ${it.merchantName}" else it.title
                } ?: "Choose a purchase",
                expanded = purchaseMenu,
                onExpand = { purchaseMenu = true },
                onDismiss = { purchaseMenu = false },
                options = purchases.map { it.purchase.id to it.purchase.title },
                onSelect = { id ->
                    selectedPurchase = purchases.firstOrNull { it.purchase.id == id }
                    selectedItemId = null
                },
            )

            val items = selectedPurchase?.items.orEmpty()
            if (items.size > 1) {
                val itemOptions = listOf<Pair<Any, String>>(0L to "Entire receipt") +
                    items.map { it.id to it.name }
                val selectedItemName = selectedItemId?.let { id ->
                    items.firstOrNull { it.id == id }?.name
                } ?: "Entire receipt"
                PickerRow(
                    label = "Product item",
                    value = selectedItemName,
                    expanded = itemMenu,
                    onExpand = { itemMenu = true },
                    onDismiss = { itemMenu = false },
                    options = itemOptions,
                    onSelect = { id ->
                        val itemId = id as Long
                        selectedItemId = itemId.takeIf { it > 0L }
                    },
                )
            }

            PickerRow(
                label = "Type",
                value = type.label,
                expanded = typeMenu,
                onExpand = { typeMenu = true },
                onDismiss = { typeMenu = false },
                options = DeadlineType.entries.map { it.name to it.label },
                onSelect = { name -> type = DeadlineType.entries.first { it.name == name } },
            )

            DateField(
                label = "Due date",
                date = dueDate,
                onDateChange = { dueDate = it },
                clearable = false,
            )

            FormField(
                label = "Notes",
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Optional reminder detail",
                modifier = Modifier.fillMaxWidth(),
            )

            PrimaryButton(
                label = "Save deadline",
                onClick = {
                    val purchase = selectedPurchase ?: return@PrimaryButton
                    val date = dueDate ?: return@PrimaryButton
                    onCreate(purchase.purchase.id, selectedItemId, type, date, notes)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_deadline_button"),
                enabled = selectedPurchase != null && dueDate != null,
            )
            Spacer(Modifier.height(Dimens.gutterLg))
        }
    }
}

@Composable
private fun PickerRow(
    label: String,
    value: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    options: List<Pair<Any, String>>,
    onSelect: (Any) -> Unit,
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
                options.forEach { (key, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            onSelect(key)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}
