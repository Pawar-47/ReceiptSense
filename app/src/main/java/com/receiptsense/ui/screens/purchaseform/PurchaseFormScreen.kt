package com.receiptsense.ui.screens.purchaseform

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.core.util.Dates
import com.receiptsense.ui.components.CURRENCY_CHOICES
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.ExpandableSection
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchaseFormScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenPurchase: (Long) -> Unit,
    onOpenPro: () -> Unit,
    viewModel: PurchaseFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasOptionalFields = state.serialNumber.isNotBlank() ||
        state.orderNumber.isNotBlank() ||
        state.notes.isNotBlank() ||
        state.exchangeDate != null
    var showOptional by remember(state.isEditing) { mutableStateOf(hasOptionalFields) }
    var expandedItemKey by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.savedId) {
        state.savedId?.let(onSaved)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        ScreenHeader(
            title = if (state.isEditing) "Edit purchase" else "Add purchase",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            if (state.error != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.warning, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(state.error ?: "", style = MaterialTheme.typography.bodySmall)
                        }
                        if (state.showProUpsell) {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.dismissProUpsell()
                                    onOpenPro()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("purchase_form_upgrade_pro"),
                            ) {
                                Text("View ReceiptSense Pro")
                            }
                        }
                    }
                }
            }

            // Core Purchase Details + Offline Catalog Autocomplete
            ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text("Purchase details", style = MaterialTheme.typography.titleMedium)
                    FormField(
                        label = "Product name",
                        value = state.title,
                        onValueChange = viewModel::setTitle,
                        placeholder = "Sony WH-1000XM5",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_form_title"),
                    )

                    if (state.productSuggestions.isNotEmpty() && !state.isEditing) {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
                            Text(
                                text = "Offline catalog suggestions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                            ) {
                                state.productSuggestions.forEach { product ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.applyCatalogSuggestion(product) },
                                        label = {
                                            Text(
                                                text = product.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                }
                            }
                        }
                    }

                    FormField(
                        label = "Store",
                        value = state.merchant,
                        onValueChange = viewModel::setMerchant,
                        placeholder = "Best Buy",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_form_merchant"),
                    )
                    DateField(
                        label = "Purchase date",
                        date = state.purchaseDate,
                        onDateChange = { it?.let(viewModel::setPurchaseDate) },
                        clearable = false,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        FormField(
                            label = "Amount",
                            value = state.amountText,
                            onValueChange = viewModel::setAmount,
                            placeholder = "349.99",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_form_amount"),
                        )
                        CurrencyPicker(
                            currency = state.currency,
                            onCurrency = viewModel::setCurrency,
                        )
                    }
                    CategoryPicker(
                        categories = state.categories,
                        selectedId = state.categoryId,
                        autoSuggestedName = state.autoSuggestedCategoryName,
                        onSelect = viewModel::setCategory,
                    )
                }
            }

            // Values the receipt contradicts: shown, not silently forced to agree.
            if (state.warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.extended.warningContainer,
                    contentColor = MaterialTheme.extended.onWarningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    ) {
                        Text("Please check these values", style = MaterialTheme.typography.labelLarge)
                        state.warnings.forEach { warning ->
                            Text("· $warning", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Protection & Quick Duration Chips
            ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Return & warranty", style = MaterialTheme.typography.titleMedium)
                        state.suggestedWarrantyMonths?.let { months ->
                            if (state.warrantyEndDate == null) {
                                TextButton(
                                    onClick = {
                                        viewModel.setWarrantyEnd(state.purchaseDate.plusMonths(months.toLong()))
                                    },
                                ) {
                                    Text(
                                        text = if (months % 12 == 0) "Use ${months / 12}y warranty" else "Use ${months}m warranty",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }

                    DateField(
                        label = "Return window ends",
                        date = state.returnDate,
                        onDateChange = viewModel::setReturnDate,
                        clearable = true,
                    )
                    QuickDayChips(
                        selectedDate = state.returnDate,
                        baseDate = state.purchaseDate,
                        options = listOf(7, 14, 30, 60),
                        onSelect = viewModel::setReturnDate,
                    )

                    DateField(
                        label = "Warranty ends",
                        date = state.warrantyEndDate,
                        onDateChange = viewModel::setWarrantyEnd,
                        clearable = true,
                    )
                    QuickMonthChips(
                        selectedDate = state.warrantyEndDate,
                        baseDate = state.purchaseDate,
                        options = listOf(6, 12, 24, 36, 60),
                        onSelect = viewModel::setWarrantyEnd,
                    )
                }
            }

            // Multi-item tracking with per-item Warranty & Return controls
            ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Items (${state.items.size})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Each product can track its own return & warranty dates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    state.items.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            )
                        }
                        val isExpanded = expandedItemKey == item.key
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                FormField(
                                    label = "Item",
                                    value = item.name,
                                    onValueChange = { viewModel.updateItem(item.key, it, item.amountText) },
                                    modifier = Modifier.weight(1f),
                                )
                                FormField(
                                    label = "Qty",
                                    value = if (item.quantity % 1.0 == 0.0) {
                                        item.quantity.toInt().toString()
                                    } else {
                                        item.quantity.toString()
                                    },
                                    onValueChange = { raw ->
                                        viewModel.updateItemQuantity(
                                            item.key,
                                            raw.replace(',', '.').toDoubleOrNull() ?: 1.0,
                                        )
                                    },
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.width(64.dp),
                                )
                                FormField(
                                    label = "Price",
                                    value = item.amountText,
                                    onValueChange = { viewModel.updateItem(item.key, item.name, it) },
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.width(100.dp),
                                )
                                IconButton(
                                    onClick = { viewModel.removeItem(item.key) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(AppIcons.delete, contentDescription = "Remove item")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    item.categoryName?.let { cat ->
                                        StatusPill(text = cat, tone = PillTone.Neutral)
                                    }
                                    item.warrantyEndDate?.let { w ->
                                        StatusPill(
                                            text = "Warranty ${Dates.formatShort(w)}",
                                            tone = PillTone.Success,
                                        )
                                    }
                                    item.returnDate?.let { r ->
                                        StatusPill(
                                            text = "Return ${Dates.formatShort(r)}",
                                            tone = PillTone.Warning,
                                        )
                                    }
                                    item.exchangeDate?.let { x ->
                                        StatusPill(
                                            text = "Exchange ${Dates.formatShort(x)}",
                                            tone = PillTone.Accent,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        expandedItemKey = if (isExpanded) null else item.key
                                    },
                                ) {
                                    Text(
                                        text = if (isExpanded) "Hide dates" else "Item dates",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }

                            if (isExpanded) {
                                // Each product carries its own category, so one receipt of mixed
                                // goods is not filed under a single category.
                                CategoryPicker(
                                    categories = state.categories,
                                    selectedId = state.categories
                                        .firstOrNull { it.name == item.categoryName }
                                        ?.id,
                                    autoSuggestedName = item.categoryName,
                                    onSelect = { viewModel.updateItemCategory(item.key, it) },
                                )
                                // Identity printed for this product alone: an electronics
                                // receipt names a model and sometimes a serial or IMEI.
                                FormField(
                                    label = "Model number",
                                    value = item.modelNumber,
                                    onValueChange = { viewModel.updateItemModel(item.key, it) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FormField(
                                    label = "Serial number or IMEI",
                                    value = item.serialNumber,
                                    onValueChange = { viewModel.updateItemSerial(item.key, it) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FormField(
                                    label = "Item note",
                                    value = item.notes,
                                    onValueChange = { viewModel.updateItemNotes(item.key, it) },
                                    placeholder = "Colour, size, batch number…",
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                DateField(
                                    label = "Item warranty ends",
                                    date = item.warrantyEndDate,
                                    onDateChange = { viewModel.updateItemWarranty(item.key, it) },
                                    clearable = true,
                                )
                                QuickMonthChips(
                                    selectedDate = item.warrantyEndDate,
                                    baseDate = state.purchaseDate,
                                    options = listOf(6, 12, 24, 36),
                                    onSelect = { viewModel.updateItemWarranty(item.key, it) },
                                )
                                DateField(
                                    label = "Item return ends",
                                    date = item.returnDate,
                                    onDateChange = { viewModel.updateItemReturn(item.key, it) },
                                    clearable = true,
                                )
                                DateField(
                                    label = "Item exchange ends",
                                    date = item.exchangeDate,
                                    onDateChange = { viewModel.updateItemExchange(item.key, it) },
                                    clearable = true,
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = viewModel::addItem,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("purchase_form_add_item"),
                    ) {
                        Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Dimens.gutterXs))
                        Text("Add item")
                    }
                }
            }

            // Progressive Disclosure: Optional Details (Exchange, Serial, Order, Notes)
            ExpandableSection(
                title = "More details",
                subtitle = "Exchange window, serial number, order ID, notes",
                expanded = showOptional,
                onToggle = { showOptional = !showOptional },
            ) {
                DateField(
                    label = "Exchange window ends",
                    date = state.exchangeDate,
                    onDateChange = viewModel::setExchangeDate,
                    clearable = true,
                )
                FormField(
                    label = "Serial number",
                    value = state.serialNumber,
                    onValueChange = viewModel::setSerial,
                    modifier = Modifier.fillMaxWidth(),
                )
                FormField(
                    label = "Order number",
                    value = state.orderNumber,
                    onValueChange = viewModel::setOrderNumber,
                    modifier = Modifier.fillMaxWidth(),
                )
                FormField(
                    label = "Notes",
                    value = state.notes,
                    onValueChange = viewModel::setNotes,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            }

            if (state.duplicateOfId != null) {
                ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBubble(
                                icon = AppIcons.verified,
                                container = MaterialTheme.extended.warningContainer,
                                content = MaterialTheme.extended.onWarningContainer,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
                                Text("Already in your vault", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Matches \"${state.duplicateTitle.orEmpty()}\". Nothing new has been saved yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        PrimaryButton(
                            label = "Open the saved receipt",
                            onClick = { state.duplicateOfId?.let(onOpenPurchase) },
                            icon = AppIcons.chevronRight,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                            SecondaryButton(
                                label = "Save it anyway",
                                onClick = viewModel::saveDuplicateAnyway,
                                modifier = Modifier.weight(1f),
                            )
                            SecondaryButton(
                                label = "Don't add it",
                                onClick = viewModel::dismissDuplicate,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            PrimaryButton(
                label = if (state.isEditing) "Save changes" else "Save purchase",
                onClick = viewModel::requestSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_form_save_button"),
                icon = AppIcons.save,
                enabled = !state.saving,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.lock,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(Dimens.gutterXs))
                Text(
                    text = "Saved locally on this device only",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(Dimens.section))
        }
    }
}

@Composable
private fun QuickDayChips(
    selectedDate: LocalDate?,
    baseDate: LocalDate,
    options: List<Int>,
    onSelect: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        options.forEach { days ->
            val target = baseDate.plusDays(days.toLong())
            FilterChip(
                selected = selectedDate == target,
                onClick = { onSelect(target) },
                label = { Text("${days}d", style = MaterialTheme.typography.labelMedium) },
                shape = RoundedCornerShape(10.dp),
            )
        }
    }
}

@Composable
private fun QuickMonthChips(
    selectedDate: LocalDate?,
    baseDate: LocalDate,
    options: List<Int>,
    onSelect: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        options.forEach { months ->
            val target = baseDate.plusMonths(months.toLong())
            val label = if (months % 12 == 0) "${months / 12}y" else "${months}m"
            FilterChip(
                selected = selectedDate == target,
                onClick = { onSelect(target) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                shape = RoundedCornerShape(10.dp),
            )
        }
    }
}

@Composable
private fun CurrencyPicker(currency: String, onCurrency: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val isDark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.width(96.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        Text(
            text = "Currency",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) scheme.surfaceContainer else scheme.surfaceContainerLow,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Dimens.gutterMd),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(currency, style = MaterialTheme.typography.bodyMedium)
                    Icon(
                        AppIcons.expandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                CURRENCY_CHOICES.forEach { code ->
                    DropdownMenuItem(
                        text = { Text(code) },
                        onClick = {
                            onCurrency(code)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPicker(
    categories: List<com.receiptsense.data.db.entity.CategoryEntity>,
    selectedId: Long?,
    autoSuggestedName: String?,
    onSelect: (Long?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == selectedId }
    val isDark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            if (autoSuggestedName != null && selected?.name == autoSuggestedName) {
                Text(
                    text = "Auto-matched offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                )
            }
        }
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) scheme.surfaceContainer else scheme.surfaceContainerLow,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Dimens.gutterLg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selected?.name ?: "No category",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        AppIcons.expandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("No category") },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    },
                )
                HorizontalDivider()
                categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.name) },
                        onClick = {
                            onSelect(category.id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
