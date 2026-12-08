package com.receiptsense.ui.screens.addpurchase

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.scanner.rememberDocumentScanner
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.screens.scanner.ScannerViewModel
import com.receiptsense.ui.theme.DarkHeroGradientEnd
import com.receiptsense.ui.theme.DarkHeroGradientStart
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.HeroGradientEnd
import com.receiptsense.ui.theme.HeroGradientStart
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.extended

/**
 * The one place a purchase is added or a new receipt page is attached to an existing purchase.
 */
@Composable
fun AddPurchaseScreen(
    onBack: () -> Unit,
    onOpenPurchase: (Long) -> Unit,
    onAttached: () -> Unit,
    onReady: () -> Unit,
    onManualEntry: () -> Unit,
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attachingExisting = state.attachToPurchaseId > 0L

    LaunchedEffect(state.ready) {
        if (state.ready) onReady()
    }
    LaunchedEffect(state.attached) {
        if (state.attached) onAttached()
    }

    val scanner = rememberDocumentScanner(
        onPages = viewModel::process,
        onUnavailable = viewModel::reportUnavailable,
    )

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5),
    ) { uris -> viewModel.process(uris) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.process(listOf(it)) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = if (attachingExisting) "Add receipt" else "Add purchase",
            subtitle = if (attachingExisting) {
                state.targetPurchaseTitle?.let { "Attach pages or PDFs to $it" }
                    ?: "Attach pages or PDFs to this purchase"
            } else {
                "Scan it, import it, or type it in"
            },
            onBack = onBack,
        )

        Column(
            modifier = Modifier.padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            ScanReceiptCard(
                attachingExisting = attachingExisting,
                onClick = scanner,
            )

            if (state.busy) {
                ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterMd)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(Dimens.gutterMd))
                        Text(
                            if (attachingExisting) "Saving receipt pages…" else "Reading receipt offline…",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            if (state.duplicateOfId != null) {
                AlreadySavedCard(
                    state = state,
                    onOpenPurchase = onOpenPurchase,
                    onSaveAnyway = viewModel::saveAnyway,
                    onCancel = viewModel::cancelDuplicate,
                )
            }

            if (state.message != null && state.duplicateOfId == null) {
                Surface(
                    onClick = viewModel::dismissMessage,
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
                        Text(state.message ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                Text(
                    text = if (attachingExisting) "Other ways to attach" else "Other ways to add",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.gutterSm),
                )
                InsetGroup {
                    OptionRow(
                        icon = AppIcons.gallery,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.primary,
                        title = "Import from gallery",
                        subtitle = "Select screenshots or saved photos",
                        modifier = Modifier.testTag("add_import_gallery"),
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(start = 66.dp),
                    )
                    OptionRow(
                        icon = AppIcons.pdf,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.tertiary,
                        title = "Import PDF receipt",
                        subtitle = "Email confirmations or digital invoices",
                        modifier = Modifier.testTag("add_import_pdf"),
                        onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    )
                    if (!attachingExisting) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(start = 66.dp),
                        )
                        OptionRow(
                            icon = AppIcons.edit,
                            container = MaterialTheme.extended.successContainer,
                            content = MaterialTheme.extended.onSuccessContainer,
                            title = "Enter details manually",
                            subtitle = "Type the store, date, and warranty terms",
                            modifier = Modifier.testTag("add_manual_entry"),
                            onClick = onManualEntry,
                        )
                    }
                }
            }

            if (!attachingExisting) {
                OcrCapabilitiesCard()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.gutterXs, bottom = Dimens.section),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.offline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Text is read on this phone. Receipts are never uploaded to a server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Dimens.gutterXl))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScanReceiptCard(
    attachingExisting: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val gradient = Brush.linearGradient(
        colors = if (isDark) {
            listOf(DarkHeroGradientStart, DarkHeroGradientEnd)
        } else {
            listOf(HeroGradientStart, HeroGradientEnd)
        },
    )
    val heroShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.15f),
                        radius = size.width * 0.55f,
                    ),
                    center = Offset(size.width * 0.9f, size.height * 0.15f),
                    radius = size.width * 0.55f,
                )
            }
            .clickable(onClick = onClick)
            .testTag("add_scan_receipt"),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(
                modifier = Modifier.padding(Dimens.gutterXl),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            OemIconBadge(
                icon = AppIcons.camera,
                containerColor = Color.White.copy(alpha = 0.18f),
                contentColor = Color.White,
                size = 50.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                ) {
                    Text(
                        text = "Scan a receipt",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    RecommendedBadge()
                }
                Text(
                    text = if (attachingExisting) {
                        "Camera scan — add extra pages to this receipt."
                    } else {
                        "Auto-reads store, products, totals, and return dates."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
                Icon(
                    AppIcons.chevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun RecommendedBadge() {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.2f),
        contentColor = Color.White,
    ) {
        Text(
            text = "Recommended",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Dimens.gutterSm, vertical = 3.dp),
        )
    }
}

@Composable
private fun OcrCapabilitiesCard() {
    ElevatedCard(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
            Text(
                text = "Reads automatically",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                CapabilityPill(
                    icon = AppIcons.store,
                    label = "Merchant",
                    modifier = Modifier.weight(1f),
                )
                CapabilityPill(
                    icon = AppIcons.purchases,
                    label = "Totals & items",
                    modifier = Modifier.weight(1f),
                )
                CapabilityPill(
                    icon = AppIcons.deadlines,
                    label = "Deadlines",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CapabilityPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = Dimens.gutterSm, horizontal = Dimens.gutterXs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AlreadySavedCard(
    state: ScannerViewModel.UiState,
    onOpenPurchase: (Long) -> Unit,
    onSaveAnyway: () -> Unit,
    onCancel: () -> Unit,
) {
    ElevatedCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg)) {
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
                        text = state.message ?: "This receipt has been saved before.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            PrimaryButton(
                label = "Open saved receipt",
                onClick = { state.duplicateOfId?.let(onOpenPurchase) },
                icon = AppIcons.chevronRight,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                SecondaryButton(
                    label = "Save anyway",
                    onClick = onSaveAnyway,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    label = "Don't add",
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    container: Color,
    content: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth(),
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
                OemIconBadge(icon = icon, containerColor = container, contentColor = content, size = 38.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                AppIcons.chevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
