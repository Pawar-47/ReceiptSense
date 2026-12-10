package com.receiptsense.ui.screens.ocr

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.ExpandableSection
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.GroupDivider
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.DarkHeroGradientEnd
import com.receiptsense.ui.theme.DarkHeroGradientStart
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.HeroGradientEnd
import com.receiptsense.ui.theme.HeroGradientStart
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.MonoFamily
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcrReviewScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onManualEntry: () -> Unit,
    viewModel: OcrReviewViewModel = hiltViewModel(),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val isDark = LocalDarkTheme.current
    var showRawText by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }

    val heroBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(DarkHeroGradientStart, DarkHeroGradientEnd)
        } else {
            listOf(HeroGradientStart, HeroGradientEnd)
        },
    )

    val parsedTotalMinor = Money.parseToMinor(draft.totalText, draft.currencyCode)
    val parsedDate = readableDate(draft.dateText)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = "Review scan",
            subtitle = when (draft.files.size) {
                0 -> "No pages"
                1 -> "1 page captured"
                else -> "${draft.files.size} pages captured"
            },
            onBack = onBack,
        )

        Column(
            modifier = Modifier.padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            // OEM Extraction Summary Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(heroBrush)
                    .padding(Dimens.gutterXl),
            ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = draft.merchant.ifBlank { "Store not detected" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(
                                        parsedDate,
                                        draft.orderNumber.takeIf { it.isNotBlank() }?.let { "Ref $it" },
                                    ).joinToString(" · ").ifBlank { "Editable below" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                            if (parsedTotalMinor != null) {
                                Text(
                                    text = Money.format(parsedTotalMinor, draft.currencyCode),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                )
                            }
                        }

                        Box {
                            Surface(
                                onClick = { showCategoryMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(AppIcons.category, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = draft.suggestedCategoryName ?: "Assign category",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Icon(AppIcons.expandMore, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false },
                            ) {
                                viewModel.categoryOptions.forEach { catName ->
                                    DropdownMenuItem(
                                        text = { Text(catName) },
                                        onClick = {
                                            viewModel.setCategoryName(catName)
                                            showCategoryMenu = false
                                        },
                                    )
                                }
                            }
                    }
                }
            }

            if (draft.duplicateOfTitle != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.extended.warningContainer,
                    contentColor = MaterialTheme.extended.onWarningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.warning, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            "Matches \"${draft.duplicateOfTitle}\". You can still save this separately.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (draft.repaired.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.extended.accentSurface,
                    contentColor = MaterialTheme.extended.onAccentSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    ) {
                        Text("Verified receipt math", style = MaterialTheme.typography.labelLarge)
                        draft.repaired.forEach { repair ->
                            Text("· $repair", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // A value the receipt contradicts is flagged, never guessed into agreement.
            if (draft.warnings.isNotEmpty()) {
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
                        draft.warnings.forEach { warning ->
                            Text("· $warning", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Detected Policies
            val returnDate = readableDate(draft.returnText)
            val exchangeDate = readableDate(draft.exchangeText)
            val warrantyDate = readableDate(draft.warrantyText)
            if (returnDate != null || exchangeDate != null || warrantyDate != null || draft.noReturns || draft.exchangeOnly) {
                ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Detected coverage & policies", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        ) {
                            if (draft.noReturns) {
                                StatusPill(text = "No returns / Final sale", tone = PillTone.Urgent, icon = AppIcons.warning)
                            }
                            if (returnDate != null) {
                                StatusPill(text = "Return by $returnDate", tone = PillTone.Warning, icon = AppIcons.schedule)
                            }
                            if (exchangeDate != null) {
                                StatusPill(
                                    text = if (draft.exchangeOnly) "Exchange only by $exchangeDate" else "Exchange by $exchangeDate",
                                    tone = PillTone.Accent,
                                    icon = AppIcons.restore,
                                )
                            }
                            if (warrantyDate != null) {
                                StatusPill(text = "Warranty until $warrantyDate", tone = PillTone.Success, icon = AppIcons.shield)
                            }
                        }
                    }
                }
            }

            // Editable Summary Fields
            ElevatedCard(contentPadding = PaddingValues(Dimens.gutterLg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text("Receipt details", style = MaterialTheme.typography.titleMedium)
                    FormField(
                        label = "Product title",
                        value = draft.title,
                        onValueChange = viewModel::setTitle,
                        placeholder = "Main product name",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FormField(
                        label = "Store",
                        value = draft.merchant,
                        onValueChange = viewModel::setMerchant,
                        placeholder = "Merchant name",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FormField(
                        label = "Purchase date (YYYY-MM-DD)",
                        value = draft.dateText,
                        onValueChange = viewModel::setDate,
                        placeholder = "2026-12-26",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        FormField(
                            label = "Total",
                            value = draft.totalText,
                            onValueChange = viewModel::setTotal,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        FormField(
                            label = "Currency",
                            value = draft.currencyCode,
                            onValueChange = viewModel::setCurrency,
                            modifier = Modifier.width(96.dp),
                        )
                    }
                    FormField(
                        label = "Order or receipt number",
                        value = draft.orderNumber,
                        onValueChange = viewModel::setOrderNumber,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (draft.title.isBlank() && draft.merchant.isBlank() && draft.totalText.isBlank()) {
                        StatusPill(
                            text = "Nothing could be read — fill in manually",
                            tone = PillTone.Warning,
                            icon = AppIcons.warning,
                        )
                    }
                }
            }

            // Multi-item list with per-item category & warranty pills
            if (draft.items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Text("Detected items (${draft.items.size})", style = MaterialTheme.typography.titleMedium)
                    InsetGroup {
                        draft.items.forEachIndexed { index, item ->
                            if (index > 0) GroupDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterMd),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OemIconBadge(
                                        icon = AppIcons.verified,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        size = 32.dp,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FormField(
                                            label = "Item name",
                                            value = item.name,
                                            onValueChange = { viewModel.updateItemName(index, it) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FormField(
                                            label = "Quantity",
                                            value = item.quantity?.toString().orEmpty(),
                                            onValueChange = { viewModel.updateItemQuantity(index, it) },
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FormField(
                                            label = "Line total",
                                            value = item.totalMinor?.let { Money.formatInput(it, draft.currencyCode) }.orEmpty(),
                                            onValueChange = { viewModel.updateItemTotal(index, it) },
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FormField(
                                            label = "Warranty end (YYYY-MM-DD)",
                                            value = item.warrantyEnd?.toString().orEmpty(),
                                            onValueChange = { viewModel.updateItemWarrantyEnd(index, it) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FormField(
                                            label = "Return by (YYYY-MM-DD)",
                                            value = item.returnBy?.toString().orEmpty(),
                                            onValueChange = { viewModel.updateItemReturnBy(index, it) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        FormField(
                                            label = "Exchange by (YYYY-MM-DD)",
                                            value = item.exchangeBy?.toString().orEmpty(),
                                            onValueChange = { viewModel.updateItemExchangeBy(index, it) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            item.brand?.let { brand ->
                                                StatusPill(text = brand, tone = PillTone.Accent)
                                            }
                                            item.categoryName?.let { cat ->
                                                StatusPill(text = cat, tone = PillTone.Neutral)
                                            }
                                            item.warrantyEnd?.let { wEnd ->
                                                StatusPill(
                                                    text = "Warranty ${Dates.formatShort(wEnd)}",
                                                    tone = PillTone.Success,
                                                )
                                            }
                                            item.returnBy?.let { rEnd ->
                                                StatusPill(
                                                    text = "Return ${Dates.formatShort(rEnd)}",
                                                    tone = PillTone.Warning,
                                                )
                                            }
                                            item.exchangeBy?.let { xEnd ->
                                                StatusPill(
                                                    text = "Exchange ${Dates.formatShort(xEnd)}",
                                                    tone = PillTone.Accent,
                                                )
                                            }
                                        }
                                        // The line the product was read from, so a wrong mapping
                                        // can be traced to the receipt's own wording.
                                        item.sourceLine?.let { source ->
                                            Text(
                                                text = source,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = MonoFamily,
                                                    fontSize = 11.sp,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                item.unitPriceMinor?.takeIf { it > 0 }?.let { unit ->
                                    Text(
                                        text = "${Money.format(unit, draft.currencyCode)} each",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (draft.ocrText.isNotBlank()) {
                ExpandableSection(
                    title = "Recognized receipt text",
                    subtitle = "Tap to inspect raw OCR output",
                    expanded = showRawText,
                    onToggle = { showRawText = !showRawText },
                ) {
                    Text(
                        text = draft.ocrText.take(1500),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = MonoFamily,
                            fontSize = 12.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            PrimaryButton(
                label = "Continue to details",
                onClick = onContinue,
                icon = AppIcons.chevronRight,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ocr_continue_button"),
            )
            SecondaryButton(
                label = "Start over manually",
                onClick = {
                    viewModel.discard()
                    onManualEntry()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ocr_manual_button"),
            )
            Spacer(Modifier.height(Dimens.section))
        }
    }
}

private fun readableDate(text: String): String? {
    if (text.isBlank()) return null
    return runCatching { Dates.format(LocalDate.parse(text)) }.getOrDefault(text)
}
