package com.receiptsense.ui.screens.pro

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.billing.BillingState
import com.receiptsense.billing.ProPlan
import com.receiptsense.core.util.findActivity
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.CardShape
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.extended

@Composable
fun ProScreen(
    onBack: () -> Unit,
    viewModel: ProViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(title = "ReceiptSense Pro", onBack = onBack)

        Column(
            modifier = Modifier
                .padding(horizontal = Dimens.pageMargin)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.gutterXl),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.pro, contentDescription = null, modifier = Modifier.size(28.dp))
                        Text("Everything, kept safe", style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(
                        "Pro removes the limits so every purchase you own stays protected for as long as you own it.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            when (val billing = state.billing) {
                is BillingState.Loading -> {
                    ElevatedCard {
                        Text("Checking the Play Store…", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                is BillingState.Unavailable -> {
                    ElevatedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                            StatusPill(text = "Coming soon", tone = PillTone.Neutral, icon = AppIcons.info)
                            Text(
                                "ReceiptSense Pro is not open yet. Nothing here can charge you, and " +
                                    "everything you have already saved keeps working.",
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
                                IconBubble(
                                    icon = AppIcons.checkCircle,
                                    container = MaterialTheme.extended.successContainer,
                                    content = MaterialTheme.extended.onSuccessContainer,
                                )
                                Column {
                                    Text("Pro is active", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Thank you. Every record is unlocked on this device.",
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

            ElevatedCard {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text("What Pro includes", style = MaterialTheme.typography.titleMedium)
                    Benefit("Unlimited purchase records")
                    Benefit("Advanced receipt search across notes and OCR text")
                    Benefit("Multiple warranty periods per product")
                    Benefit("Claim-ready PDF reports")
                    Benefit("Full backup and restore, including attachments")
                    Benefit("Advanced reminder schedules")
                }
            }

            Text(
                "Prices are shown by Google Play and may include taxes. Subscriptions renew automatically " +
                    "until cancelled in the Play Store. Existing records are never locked, even if Pro ends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.section))
        }
    }
}

@Composable
private fun Benefit(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AppIcons.check,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.extended.success,
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PlanCard(plan: ProPlan, enabled: Boolean, onBuy: () -> Unit) {
    Surface(
        onClick = onBuy,
        enabled = enabled,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pro_plan_${plan.productId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(Dimens.gutterLg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    plan.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(plan.price, style = MaterialTheme.typography.titleMedium)
                if (plan.isSubscription) {
                    Text(
                        "per period",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

// Activity lookup for the Pro screen lives in core/util/ContextExtensions.kt.
