package com.receiptsense.ui.screens.pro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.billing.BillingState
import com.receiptsense.billing.ProPlan
import com.receiptsense.core.util.findActivity
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.GroupDivider
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PillTone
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
import com.receiptsense.ui.theme.extended

@Composable
fun ProScreen(
    onBack: () -> Unit,
    viewModel: ProViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()
    val isDark = LocalDarkTheme.current

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader(
            title = "ReceiptSense Pro",
            subtitle = "Unlimited offline protection",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = Dimens.pageMargin)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            val gradient = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(DarkHeroGradientStart, DarkHeroGradientEnd)
                } else {
                    listOf(HeroGradientStart, HeroGradientEnd)
                },
            )
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(gradient)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.14f),
                                radius = size.width * 0.55f,
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.14f),
                            radius = size.width * 0.55f,
                        )
                    },
            ) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Column(
                        modifier = Modifier.padding(Dimens.gutterXl),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                    ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            contentColor = Color.White,
                            modifier = Modifier.size(44.dp),
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Icon(AppIcons.pro, contentDescription = null, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column {
                            Text("Everything, kept safe", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "100% on-device vault",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                        }
                    }
                    Text(
                        "Unlock unlimited purchases, multi-warranty tracking, claim PDFs, and full attachment backups.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    }
                }
            }

            when (val billing = state.billing) {
                is BillingState.Loading -> {
                    ElevatedCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                "Checking Play Store plans…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is BillingState.Unavailable -> {
                    ElevatedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                            StatusPill(text = "Store unavailable", tone = PillTone.Neutral, icon = AppIcons.info)
                            Text(
                                "Pro plans are currently unavailable on this device. All your saved records continue working.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                billing.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is BillingState.Ready -> {
                    if (billing.entitled) {
                        ElevatedCard {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OemIconBadge(
                                    icon = AppIcons.checkCircle,
                                    containerColor = MaterialTheme.extended.successContainer,
                                    contentColor = MaterialTheme.extended.onSuccessContainer,
                                    size = 42.dp,
                                )
                                Column {
                                    Text("Pro is active", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Every record and export option is unlocked on this device.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    billing.plans.forEach { plan ->
                        PlanCard(
                            plan = plan,
                            enabled = activity != null && !billing.entitled,
                            onBuy = {
                                val host = activity ?: return@PlanCard
                                viewModel.purchase(host, plan.productId)
                            },
                        )
                    }
                    SecondaryButton(
                        label = "Restore purchases",
                        onClick = viewModel::restore,
                        icon = AppIcons.restore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pro_restore_button"),
                    )
                }
            }

            InsetGroup {
                BenefitRow(
                    icon = AppIcons.purchases,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Unlimited purchase records",
                    subtitle = "No cap on scanned receipts or items",
                )
                GroupDivider()
                BenefitRow(
                    icon = AppIcons.search,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Deep offline search",
                    subtitle = "Search OCR text, notes, brands & SKUs",
                )
                GroupDivider()
                BenefitRow(
                    icon = AppIcons.verified,
                    containerColor = MaterialTheme.extended.successContainer,
                    contentColor = MaterialTheme.extended.onSuccessContainer,
                    title = "Multi-period warranties",
                    subtitle = "Manufacturer, store & extended coverage per item",
                )
                GroupDivider()
                BenefitRow(
                    icon = AppIcons.pdf,
                    containerColor = MaterialTheme.extended.warningContainer,
                    contentColor = MaterialTheme.extended.onWarningContainer,
                    title = "Claim-ready PDF & zip backups",
                    subtitle = "Share formatted claim packets or full archives",
                )
            }

            Text(
                "Prices are shown by Google Play and may include taxes. Subscriptions renew automatically " +
                    "until cancelled in the Play Store. Existing records are never locked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.section))
        }
    }
}

@Composable
private fun BenefitRow(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterMd),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OemIconBadge(
            icon = icon,
            containerColor = containerColor,
            contentColor = contentColor,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlanCard(plan: ProPlan, enabled: Boolean, onBuy: () -> Unit) {
    val isDark = LocalDarkTheme.current
    Surface(
        onClick = onBuy,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.45f else 0.30f),
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pro_plan_${plan.productId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(Dimens.gutterLg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.gutterMd),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    plan.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = plan.price,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (plan.isSubscription) {
                    Text(
                        text = "per period",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
