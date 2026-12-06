package com.receiptsense.ui.screens.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeadlinesScreen(
    onOpenPurchase: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DeadlinesViewModel = hiltViewModel(),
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
            Column(modifier = Modifier.weight(1f)) {
                Text("Deadlines", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (state.activeCount == 1) "1 active deadline" else "${state.activeCount} active deadlines",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = viewModel::openSheet,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("deadlines_new_button"),
                ) {
                    Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Dimens.gutterXs))
                    Text("New")
                }
                RoundIconButton(
                    icon = AppIcons.settings,
                    label = "Settings",
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("deadlines_settings_button"),
                )
            }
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
                    onClick = { viewModel.setStatusTab(tab) },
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
            val allActive = state.groups.flatMap { it.items }
            val overdueCount = allActive.count { it.days < 0 }
            val weekCount = allActive.count { it.days in 0..7 }
            val laterCount = allActive.count { it.days > 7 }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                UrgencySummaryTile(
                    count = overdueCount,
                    label = "Overdue",
                    container = if (overdueCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
                    content = if (overdueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                UrgencySummaryTile(
                    count = weekCount,
                    label = "Next 7 days",
                    container = if (weekCount > 0) MaterialTheme.extended.warningContainer else MaterialTheme.colorScheme.surfaceContainer,
                    content = if (weekCount > 0) MaterialTheme.extended.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                UrgencySummaryTile(
                    count = laterCount,
                    label = "Upcoming",
                    container = MaterialTheme.extended.successContainer,
                    content = MaterialTheme.extended.onSuccessContainer,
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
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("deadlines_filter_${option.name.lowercase()}"),
                )
            }
        }

        if (state.groups.isEmpty() && !state.loading) {
            val isHandled = state.statusTab == DeadlinesViewModel.StatusTab.Handled
            EmptyState(
                icon = AppIcons.deadlines,
                illustrationRes = if (isHandled) null else R.drawable.img_vault_shield_1796579267878,
                title = if (isHandled) "No handled deadlines" else "No deadlines to watch",
                message = if (isHandled) {
                    "Deadlines you mark as done move here so you can reopen or remove them later."
                } else {
                    "Add a purchase with a return window or warranty and it will show up here."
                },
                actionLabel = if (isHandled) null else "Add a deadline",
                onAction = if (isHandled) null else viewModel::openSheet,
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
                state.groups.forEach { group ->
                    item(key = "header-${group.label}") {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (group.overdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(top = Dimens.gutterXs),
                        )
                    }
                    items(group.items, key = { it.deadline.id }) { item ->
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
private fun UrgencySummaryTile(
    count: Int,
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
    val accentColor = when (tone) {
        PillTone.Expired, PillTone.Urgent -> MaterialTheme.colorScheme.error
        PillTone.Attention -> MaterialTheme.extended.attention
        PillTone.Warning -> MaterialTheme.extended.warning
        PillTone.Success -> MaterialTheme.extended.success
        PillTone.Accent -> MaterialTheme.colorScheme.primary
        PillTone.Neutral -> MaterialTheme.colorScheme.outlineVariant
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val isDark = LocalDarkTheme.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            0.5.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.6f else 0.35f),
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Dimens.gutterMd, top = Dimens.gutterMd, bottom = Dimens.gutterMd, end = Dimens.gutterXs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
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
                            Dates.format(item.deadline.dueDate),
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Dimens.gutterSm))
                StatusPill(
                    text = if (isHandled) "Handled" else Dates.countdown(item.deadline.dueDate),
                    tone = tone,
                )
                if (isHandled) {
                    IconButton(onClick = onReopen) {
                        Icon(
                            AppIcons.restore,
                            contentDescription = "Reopen deadline",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    IconButton(onClick = onHandled) {
                        Icon(
                            AppIcons.check,
                            contentDescription = "Mark handled",
                            tint = MaterialTheme.extended.success,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            AppIcons.more,
                            contentDescription = "Deadline actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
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

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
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
