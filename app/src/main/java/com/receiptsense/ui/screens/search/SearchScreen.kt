package com.receiptsense.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.ui.components.AmountText
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemSearchBar
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SectionHeader
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountSmallStyle

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenPurchase: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        ScreenHeader(
            title = "Search vault",
            subtitle = "Receipts, notes, serials & items",
            onBack = onBack,
        )

        OemSearchBar(
            value = query,
            onValueChange = { value ->
                query = value
                viewModel.setQuery(value)
            },
            placeholder = "Search product, store, serial, or receipt text…",
            inputTestTag = "vault_search_input",
            clearTestTag = "vault_search_clear",
            modifier = Modifier.padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterXs),
        )

        when {
            query.isBlank() -> {
                if (state.recent.isEmpty()) {
                    EmptyState(
                        icon = AppIcons.search,
                        illustrationRes = R.drawable.img_empty_search_1796579267935,
                        title = "Search your vault",
                        message = "Try a store, a product, a serial number, or a word from a receipt.",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = Dimens.pageMargin,
                            end = Dimens.pageMargin,
                            top = Dimens.gutterMd,
                            bottom = 32.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                    ) {
                        if (state.quickMerchants.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs)) {
                                    Text(
                                        text = "Quick stores",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                                    ) {
                                        state.quickMerchants.forEach { merchant ->
                                            AssistChip(
                                                onClick = {
                                                    query = merchant
                                                    viewModel.setQuery(merchant)
                                                },
                                                label = { Text(merchant, maxLines = 1) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            SectionHeader(title = "Recent receipts")
                        }
                        item {
                            InsetGroup {
                                state.recent.forEachIndexed { index, purchase ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.padding(start = Dimens.gutterLg),
                                        )
                                    }
                                    SearchResultRow(
                                        purchase = purchase,
                                        onClick = { onOpenPurchase(purchase.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            state.results.isEmpty() -> {
                EmptyState(
                    icon = AppIcons.search,
                    illustrationRes = R.drawable.img_empty_search_1796579267935,
                    title = "Nothing found",
                    message = "No purchase matches \"$query\". Check the spelling or try a shorter word.",
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = Dimens.pageMargin,
                        end = Dimens.pageMargin,
                        top = Dimens.gutterMd,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                ) {
                    item {
                        SectionHeader(
                            title = if (state.results.size == 1) "1 result" else "${state.results.size} results",
                        )
                    }
                    item {
                        InsetGroup {
                            state.results.forEachIndexed { index, purchase ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(start = Dimens.gutterLg),
                                    )
                                }
                                SearchResultRow(
                                    purchase = purchase,
                                    onClick = { onOpenPurchase(purchase.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(purchase: PurchaseEntity, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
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
                        text = purchase.title,
                        style = MaterialTheme.typography.titleSmall,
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
                }
            }
            Spacer(Modifier.width(Dimens.gutterSm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
            ) {
                AmountText(
                    amountMinor = purchase.totalAmountMinor,
                    currencyCode = purchase.currencyCode,
                    style = DollarAmountSmallStyle,
                )
                Icon(
                    AppIcons.chevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
