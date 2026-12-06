package com.receiptsense.ui.screens.warranty

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.core.util.Dates
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.domain.model.WarrantyType
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.deadlineTone
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.extended
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun WarrantyDetailsScreen(
    onBack: () -> Unit,
    onOpenPurchase: (Long) -> Unit,
    viewModel: WarrantyDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val warranty = state.warranty
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = state.itemName ?: "Warranty",
            subtitle = state.purchase?.title,
            onBack = onBack,
            actions = {
                if (warranty != null) {
                    RoundIconButton(
                        icon = AppIcons.edit,
                        label = "Edit warranty",
                        onClick = viewModel::showEdit,
                        modifier = Modifier.testTag("warranty_edit_button"),
                    )
                    RoundIconButton(
                        icon = AppIcons.delete,
                        label = "Delete warranty",
                        onClick = { confirmDelete = true },
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("warranty_delete_button"),
                    )
                }
            },
        )

        if (warranty == null && !state.loading) {
            EmptyState(
                icon = AppIcons.verified,
                title = "Warranty not found",
                message = "It may have been removed from this device.",
            )
            return@Column
        }
        if (warranty == null) return@Column

        Column(
            modifier = Modifier.padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            ElevatedCard(onClick = { onOpenPurchase(warranty.purchaseId) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconBubble(
                            icon = AppIcons.verified,
                            container = MaterialTheme.extended.successContainer,
                            content = MaterialTheme.extended.onSuccessContainer,
                        )
                        Column {
                            Text(warranty.type.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                warranty.provider.ifBlank { "No provider recorded" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val end = warranty.endDate
                    StatusPill(
                        text = when {
                            end == null -> "No end date"
                            end.isBefore(state.today) -> "Expired"
                            else -> Dates.countdown(end)
                        },
                        tone = if (end == null) {
                            PillTone.Neutral
                        } else {
                            deadlineTone(ChronoUnit.DAYS.between(state.today, end))
                        },
                        icon = AppIcons.schedule,
                    )
                }

                Spacer(Modifier.height(Dimens.gutterMd))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(Modifier.height(Dimens.gutterMd))

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Coverage starts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(Dates.format(warranty.startDate), style = MaterialTheme.typography.bodySmall)
                    }
                    DateField(
                        label = "Coverage ends",
                        date = warranty.endDate,
                        onDateChange = viewModel::setEndDate,
                        clearable = true,
                    )
                    if (warranty.serialNumber.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Serial number",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(warranty.serialNumber, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            ElevatedCard {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Text("What is covered", style = MaterialTheme.typography.titleMedium)
                    CoverageRow(label = "Parts", covered = warranty.partsCovered)
                    CoverageRow(label = "Labour", covered = warranty.labourCovered)
                }
            }

            if (warranty.terms.isNotBlank() || warranty.notes.isNotBlank()) {
                ElevatedCard {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Terms and notes", style = MaterialTheme.typography.titleMedium)
                        if (warranty.terms.isNotBlank()) {
                            Text(warranty.terms, style = MaterialTheme.typography.bodySmall)
                        }
                        if (warranty.notes.isNotBlank()) {
                            Text(
                                warranty.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text(
                "Proof of purchase is the purchase record this warranty belongs to, together with any " +
                    "receipt pages you scanned.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Dimens.section))
        }
    }

    if (state.editing && warranty != null) {
        EditWarrantyDialog(
            warranty = warranty,
            onDismiss = viewModel::hideEdit,
            onSave = viewModel::updateWarranty,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this warranty?") },
            text = { Text("This removes the warranty coverage record and its warranty reminder.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.deleteWarranty()
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditWarrantyDialog(
    warranty: WarrantyEntity,
    onDismiss: () -> Unit,
    onSave: (WarrantyType, String, LocalDate, LocalDate?, Boolean, Boolean, String, String, String) -> Unit,
) {
    var type by remember(warranty) { mutableStateOf(warranty.type) }
    var provider by remember(warranty) { mutableStateOf(warranty.provider) }
    var startDate by remember(warranty) { mutableStateOf<LocalDate?>(warranty.startDate) }
    var endDate by remember(warranty) { mutableStateOf(warranty.endDate) }
    var partsCovered by remember(warranty) { mutableStateOf(warranty.partsCovered) }
    var labourCovered by remember(warranty) { mutableStateOf(warranty.labourCovered) }
    var serialNumber by remember(warranty) { mutableStateOf(warranty.serialNumber) }
    var terms by remember(warranty) { mutableStateOf(warranty.terms) }
    var notes by remember(warranty) { mutableStateOf(warranty.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit warranty") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                ) {
                    WarrantyType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label, maxLines = 1) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = provider,
                    onValueChange = { provider = it },
                    label = { Text("Provider") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                DateField(
                    label = "Coverage starts",
                    date = startDate,
                    onDateChange = { startDate = it },
                    clearable = false,
                )
                DateField(
                    label = "Coverage ends",
                    date = endDate,
                    onDateChange = { endDate = it },
                    clearable = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = partsCovered, onCheckedChange = { partsCovered = it })
                    Text("Parts covered", style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = labourCovered, onCheckedChange = { labourCovered = it })
                    Text("Labour covered", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                    label = { Text("Serial number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = { Text("Warranty terms") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        type,
                        provider,
                        startDate ?: warranty.startDate,
                        endDate,
                        partsCovered,
                        labourCovered,
                        terms,
                        serialNumber,
                        notes,
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CoverageRow(label: String, covered: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (covered) AppIcons.check else AppIcons.close,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (covered) MaterialTheme.extended.success else MaterialTheme.colorScheme.outline,
        )
        Text(
            if (covered) "$label covered" else "$label not covered",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
