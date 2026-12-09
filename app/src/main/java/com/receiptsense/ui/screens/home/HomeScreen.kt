package com.receiptsense.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.R
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.ui.components.AmountText
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.CircularCheckButton
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.OneUiCollapsingHeader
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.ProtectionProgressBar
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.SectionHeader
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.components.oneUiCollapseProgress
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.DarkHeroGradientEnd
import com.receiptsense.ui.theme.DarkHeroGradientStart
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountStyle
import com.receiptsense.ui.theme.HeroAmountStyle
import com.receiptsense.ui.theme.HeroGradientEnd
import com.receiptsense.ui.theme.HeroGradientStart
import com.receiptsense.ui.theme.LocalComfortableMode
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.LocalHighContrast
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@Composable
fun HomeScreen(
    onAddPurchase: () -> Unit,
    onOpenPurchase: (Long) -> Unit,
    onOpenPurchases: () -> Unit,
    onOpenDeadlines: (String?) -> Unit,
    onOpenClaims: () -> Unit,
    onOpenClaim: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latest = state.recent.firstOrNull()?.purchase
    val comfortable = LocalComfortableMode.current
    val sectionGap = if (comfortable) Dimens.gutterXl else Dimens.gutterLg
    val scrollState = rememberScrollState()
    val collapseProgress by remember {
        derivedStateOf { scrollState.oneUiCollapseProgress() }
    }

    val statusSubtitle = when {
        state.purchaseCount == 0 -> "Private offline vault · On this device"
        state.attentionCount == 0 -> "All clear · ${state.purchaseCount} protected offline"
        state.attentionCount == 1 -> "1 deadline closing soon · Stored offline"
        else -> "${state.attentionCount} deadlines closing soon · Stored offline"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        OneUiCollapsingHeader(
            title = state.greeting,
            subtitle = statusSubtitle,
            collapseProgress = collapseProgress,
        ) {
            RoundIconButton(
                icon = AppIcons.search,
                label = "Search vault",
                onClick = onOpenSearch,
                modifier = Modifier.testTag("home_search_button"),
            )
            RoundIconButton(
                icon = AppIcons.settings,
                label = "Settings",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("home_settings_button"),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            if (state.isEmpty && !state.loading) {
                EmptyState(
                    icon = AppIcons.shield,
                    illustrationRes = R.drawable.img_vault_shield_1796579267878,
                    title = "Your protection vault is ready",
                    message = "Scan a receipt or import a PDF to track return windows, warranties, and claims offline.",
                    actionLabel = "Scan first receipt",
                    onAction = onAddPurchase,
                )
            } else {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(
                            start = Dimens.pageMargin,
                            end = Dimens.pageMargin,
                            top = Dimens.gutterSm,
                            bottom = 144.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                ) {
                    QuickSearchTrigger(onClick = onOpenSearch)

                    VaultHeroPass(
                        state = state,
                        latest = latest,
                        onScanReceipt = onAddPurchase,
                        onOpenLatest = { latest?.let { onOpenPurchase(it.id) } },
                        onOpenVault = onOpenPurchases,
                    )

                    QuickSummaryStrip(
                        state = state,
                        onOpenPurchases = onOpenPurchases,
                        onOpenDeadlines = onOpenDeadlines,
                        onOpenClaims = onOpenClaims,
                    )

                    NeedsAttentionSection(
                        items = state.attention,
                        count = state.attentionCount,
                        onOpenPurchase = onOpenPurchase,
                        onMarkHandled = viewModel::markDeadlineHandled,
                        onOpenAll = { onOpenDeadlines(null) },
                    )

                    if (state.activeClaims.isNotEmpty()) {
                        ActiveClaimsSection(
                            claims = state.activeClaims,
                            totalOpen = state.openClaimCount,
                            onOpenClaim = onOpenClaim,
                            onOpenAll = onOpenClaims,
                        )
                    }

                    RecentPurchases(
                        purchases = state.recent,
                        count = state.purchaseCount,
                        onOpenPurchase = onOpenPurchase,
                        onOpenAll = onOpenPurchases,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSearchTrigger(onClick: () -> Unit) {
    val highContrast = LocalHighContrast.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (highContrast) {
            BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("home_search_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = AppIcons.search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Search receipts, products, or serials…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VaultHeroPass(
    state: HomeViewModel.UiState,
    latest: PurchaseEntity?,
    onScanReceipt: () -> Unit,
    onOpenLatest: () -> Unit,
    onOpenVault: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val gradient = Brush.linearGradient(
        colors = if (isDark) {
            listOf(DarkHeroGradientStart, DarkHeroGradientEnd)
        } else {
            listOf(HeroGradientStart, HeroGradientEnd)
        },
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(gradient)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.width * 0.62f,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = size.width * 0.62f,
                )
            }
            .clickable(onClick = onOpenVault),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(
                modifier = Modifier.padding(Dimens.gutterXl),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                AppIcons.shieldFilled,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "Protected vault",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.94f),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.warrantyCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF7CF7B0)),
                                )
                                Text(
                                    text = "${state.warrantyCount} active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (state.attentionCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFC53D)),
                                )
                                Text(
                                    text = "${state.attentionCount} ending soon",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Icon(
                        AppIcons.chevronRight,
                        contentDescription = "Open vault",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = Money.format(state.protectedMinor, state.currency),
                    style = HeroAmountStyle,
                    color = Color.White,
                )
                if (state.mixedCurrencies && state.otherCurrencySummary.isNotBlank()) {
                    Text(
                        text = "Also tracking ${state.otherCurrencySummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onScanReceipt,
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    contentColor = HeroGradientStart,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("home_scan_cta"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(AppIcons.camera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Scan receipt",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }
                if (latest != null) {
                    Surface(
                        onClick = onOpenLatest,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_latest_receipt_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(AppIcons.purchases, contentDescription = null, modifier = Modifier.size(17.dp))
                            Text(
                                text = latest.merchantName.ifBlank { latest.title },
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
private fun QuickSummaryStrip(
    state: HomeViewModel.UiState,
    onOpenPurchases: () -> Unit,
    onOpenDeadlines: (String?) -> Unit,
    onOpenClaims: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
            SummaryTile(
                value = "${state.purchaseCount}",
                label = if (state.purchaseCount == 1) "Purchase" else "Purchases",
                icon = AppIcons.purchasesFilled,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_purchases"),
                onClick = onOpenPurchases,
            )
            SummaryTile(
                value = "${state.warrantyCount}",
                label = if (state.warrantyCount == 1) "Warranty" else "Warranties",
                icon = AppIcons.verifiedFilled,
                iconContainer = MaterialTheme.extended.successContainer,
                iconTint = MaterialTheme.extended.success,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_warranties"),
                onClick = { onOpenDeadlines("WARRANTIES") },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
            SummaryTile(
                value = "${state.returnCount}",
                label = if (state.returnCount == 1) "Return open" else "Returns open",
                icon = AppIcons.deadlinesFilled,
                iconContainer = MaterialTheme.extended.warningContainer,
                iconTint = MaterialTheme.extended.warning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_returns"),
                onClick = { onOpenDeadlines("RETURNS") },
            )
            SummaryTile(
                value = "${state.openClaimCount}",
                label = if (state.openClaimCount == 1) "Open claim" else "Open claims",
                icon = AppIcons.claimsFilled,
                iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_claims"),
                onClick = onOpenClaims,
            )
        }
    }
}

@Composable
private fun SummaryTile(
    value: String,
    label: String,
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OemIconBadge(
                icon = icon,
                containerColor = iconContainer,
                contentColor = iconTint,
                size = 38.dp,
                isCircle = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                AppIcons.chevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun NeedsAttentionSection(
    items: List<HomeViewModel.AttentionItem>,
    count: Int,
    onOpenPurchase: (Long) -> Unit,
    onMarkHandled: (Long) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Needs attention",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (items.isEmpty()) {
                StatusPill(
                    text = "All clear",
                    tone = PillTone.Success,
                    icon = AppIcons.checkCircle,
                )
            } else {
                TextButton(
                    onClick = onOpenAll,
                    modifier = Modifier.testTag("home_see_all_deadlines"),
                ) {
                    Text(
                        text = if (count == 1) "See 1 item" else "See all ($count)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (items.isEmpty()) {
            ElevatedCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                ) {
                    OemIconBadge(
                        icon = AppIcons.checkCircle,
                        containerColor = MaterialTheme.extended.successContainer,
                        contentColor = MaterialTheme.extended.onSuccessContainer,
                        size = 40.dp,
                        isCircle = true,
                    )
                    Column {
                        Text("Nothing urgent", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "No deadlines are closing in the next 45 days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items.forEach { item ->
                AttentionCard(
                    item = item,
                    onOpenPurchase = { onOpenPurchase(item.purchaseId) },
                    onMarkHandled = onMarkHandled,
                )
            }
        }
    }
}

@Composable
private fun ActiveClaimsSection(
    claims: List<ClaimEntity>,
    totalOpen: Int,
    onOpenClaim: (Long) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
        SectionHeader(
            title = "Open claims",
            trailing = "See all ($totalOpen)",
            onTrailingClick = onOpenAll,
        )
        InsetGroup {
            claims.forEachIndexed { index, claim ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(start = 72.dp),
                    )
                }
                Surface(
                    onClick = { onOpenClaim(claim.id) },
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
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OemIconBadge(
                                icon = AppIcons.claims,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                size = 40.dp,
                                isCircle = true,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = claim.problem.ifBlank { claim.type.label },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${claim.type.label} · Opened ${Dates.formatShort(claim.openedDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(Dimens.gutterSm))
                        StatusPill(
                            text = claim.status.label,
                            tone = PillTone.Warning,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttentionCard(
    item: HomeViewModel.AttentionItem,
    onOpenPurchase: () -> Unit,
    onMarkHandled: (Long) -> Unit,
) {
    val activeProducts = item.products.filter { it.returnDate != null || it.warrantyDate != null }
        .ifEmpty { item.products.take(1) }

    ElevatedCard(onClick = onOpenPurchase) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(
                initials = initialsOf(item.merchant.ifBlank { item.title }),
                seed = item.merchant.ifBlank { item.title },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.merchant.ifBlank { item.title },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        Dates.format(item.purchaseDate),
                        item.reference.takeIf { it.isNotBlank() }?.let { "#$it" }.orEmpty(),
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                AppIcons.chevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(Dimens.gutterMd))

        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
            activeProducts.forEachIndexed { index, product ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
                ProductDeadlineRow(
                    product = product,
                    onMarkHandled = onMarkHandled,
                )
            }
        }
    }
}

@Composable
private fun ProductDeadlineRow(
    product: HomeViewModel.ProductDeadline,
    onMarkHandled: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
        Text(
            text = product.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (product.returnDate != null && product.returnDays != null) {
            DeadlineMeterRow(
                label = "Return window",
                date = product.returnDate,
                days = product.returnDays,
                windowDays = 30f,
                deadlineId = product.returnDeadlineId,
                onMarkHandled = onMarkHandled,
            )
        }
        if (product.warrantyDate != null && product.warrantyDays != null) {
            DeadlineMeterRow(
                label = "Warranty",
                date = product.warrantyDate,
                days = product.warrantyDays,
                windowDays = 90f,
                deadlineId = product.warrantyDeadlineId,
                onMarkHandled = onMarkHandled,
            )
        }
    }
}

@Composable
private fun DeadlineMeterRow(
    label: String,
    date: LocalDate,
    days: Long,
    windowDays: Float,
    deadlineId: Long?,
    onMarkHandled: (Long) -> Unit,
) {
    val tone = deadlineTone(days)
    val progress = if (days <= 0L) 0.04f else (days.toFloat() / windowDays).coerceIn(0.06f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        if (deadlineId != null) {
            CircularCheckButton(
                checked = false,
                contentDescription = "Mark $label done",
                onClick = { onMarkHandled(deadlineId) },
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$label · ${Dates.formatShort(date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Dimens.gutterSm))
                StatusPill(
                    text = if (days < 0) "Passed" else Dates.countdownUnits(date),
                    tone = tone,
                )
            }
            ProtectionProgressBar(progress = progress, tone = tone)
        }
    }
}

@Composable
private fun RecentPurchases(
    purchases: List<HomeViewModel.RecentPurchase>,
    count: Int,
    onOpenPurchase: (Long) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
        SectionHeader(
            title = "Recent purchases",
            trailing = "See all ($count)",
            onTrailingClick = onOpenAll,
        )

        InsetGroup {
            purchases.forEachIndexed { index, purchase ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(start = 76.dp),
                    )
                }
                RecentPurchaseRow(
                    purchase = purchase.purchase,
                    products = purchase.products,
                    onClick = { onOpenPurchase(purchase.purchase.id) },
                )
            }
        }
    }
}

@Composable
private fun RecentPurchaseRow(
    purchase: PurchaseEntity,
    products: List<HomeViewModel.ProductLine>,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(
                    initials = initialsOf(purchase.merchantName.ifBlank { purchase.title }),
                    seed = purchase.merchantName.ifBlank { purchase.title },
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (products.size > 1 && purchase.merchantName.isNotBlank()) {
                            purchase.merchantName
                        } else {
                            purchase.title
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(
                            if (products.size > 1) "${products.size} products" else "",
                            purchase.merchantName,
                            Dates.format(purchase.purchaseDate),
                        ).filter { it.isNotBlank() }.joinToString(" · "),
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
                    style = DollarAmountStyle,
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
