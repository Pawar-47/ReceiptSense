package com.receiptsense.ui.screens.ocr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.IconLabelRow
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.MonoFamily
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@Composable
fun OcrReviewScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onManualEntry: () -> Unit,
    viewModel: OcrReviewViewModel = hiltViewModel(),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    val productsText = draft.items
        .map { item ->
            val quantity = item.quantity ?: 1
            if (quantity > 1) "$quantity × ${item.name}" else item.name
        }
        .filter { it.isNotBlank() }
        .joinToString(", ")
        .ifBlank { draft.title }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = "Check what we read",
            subtitle = when (draft.files.size) {
                0 -> "No pages"
                1 -> "1 page saved"
                else -> "${draft.files.size} pages saved"
            },
            onBack = onBack,
        )

        Column(
            modifier = Modifier.padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(Dimens.gutterLg),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AppIcons.info,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "These are suggestions, not facts. Correct anything that looks wrong — the " +
                            "original receipt image is kept exactly as captured.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (draft.duplicateOfTitle != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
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
                            "This looks like a receipt you already saved. You can still keep it as a " +
                                "separate purchase.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (draft.repaired.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.extended.warningContainer,
                    contentColor = MaterialTheme.extended.onWarningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.info, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(
                                "Checked against the receipt's own arithmetic",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        draft.repaired.forEach { repair ->
                            Text("· $repair", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text("Suggested details", style = MaterialTheme.typography.titleMedium)
                    FormField(
                        label = if (draft.items.size > 1) "Products" else "Product name",
                        value = productsText,
                        onValueChange = { },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                    )
                    FormField(
                        label = "Store",
                        value = draft.merchant,
                        onValueChange = viewModel::setMerchant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FormField(
                        label = "Date (YYYY-MM-DD)",
                        value = draft.dateText,
                        onValueChange = viewModel::setDate,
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
                        label = "Order number",
                        value = draft.orderNumber,
                        onValueChange = viewModel::setOrderNumber,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (draft.title.isBlank() && draft.merchant.isBlank() && draft.totalText.isBlank()) {
                        StatusPill(
                            text = "Nothing could be read — enter it manually",
                            tone = PillTone.Warning,
                            icon = AppIcons.warning,
                        )
                    }
                }
            }

            if (draft.items.isNotEmpty()) {
                ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Items we found", style = MaterialTheme.typography.titleMedium)
                        draft.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        AppIcons.check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.extended.success,
                                    )
                                    Text(
                                        text = if ((item.quantity ?: 1) > 1) {
                                            "${item.quantity} × ${item.name}"
                                        } else {
                                            item.name
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (item.totalMinor != null) {
                                    Text(
                                        text = Money.format(item.totalMinor, draft.currencyCode),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                        Text(
                            text = "They are filled into the purchase form, where you can change or remove them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            val returnDate = readableDate(draft.returnText)
            val warrantyDate = readableDate(draft.warrantyText)
            if (returnDate != null || warrantyDate != null) {
                ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Protection we found", style = MaterialTheme.typography.titleMedium)
                        if (returnDate != null) {
                            IconLabelRow(
                                icon = AppIcons.schedule,
                                text = "Return window ends $returnDate",
                                tint = MaterialTheme.extended.warning,
                            )
                        }
                        if (warrantyDate != null) {
                            IconLabelRow(
                                icon = AppIcons.shield,
                                text = "Warranty ends $warrantyDate",
                                tint = MaterialTheme.extended.success,
                            )
                        }
                        Text(
                            text = "They are filled into the purchase form, where you can change them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (draft.ocrText.isNotBlank()) {
                ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Text we found on the receipt", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = draft.ocrText.take(1200),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFamily,
                                fontSize = 12.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                label = "Start over without these values",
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
