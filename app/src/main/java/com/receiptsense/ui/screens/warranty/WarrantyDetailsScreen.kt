package com.receiptsense.ui.screens.warranty

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.GroupDivider
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.ProtectionProgressBar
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
            .background(MaterialTheme.colorScheme.background)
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

        val end = warranty.endDate
        val tone = if (end == null) {
            PillTone.Neutral
        } else {
            deadlineTone(ChronoUnit.DAYS.between(state.today, end))
        }

        Column(
            modifier = Modifier.padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            ElevatedCard(onClick = { onOpenPurchase(warranty.purchaseId) }) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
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
                            OemIconBadge(
                                icon = AppIcons.verified,
                                containerColor = MaterialTheme.extended.successContainer,
                                contentColor = MaterialTheme.extended.onSuccessContainer,
                                size = 40.dp,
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
                        StatusPill(
                            text = when {
                                end == null -> "No end date"
                                end.isBefore(state.today) -> "Expired"
                                else -> Dates.countdownUnits(end, state.today)
                            },
                            tone = tone,
                            icon = AppIcons.schedule,
                        )
                    }

                    if (end != null) {
                        val totalDays = ChronoUnit.DAYS.between(warranty.startDate, end).coerceAtLeast(1L)
                        val remaining = ChronoUnit.DAYS.between(state.today, end).coerceIn(0L, totalDays)
                        ProtectionProgressBar(
                            progress = remaining.toFloat() / totalDays.toFloat(),
                            tone = tone,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Started ${Dates.format(warranty.startDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (warranty.serialNumber.isNotBlank()) {
                            Text(
                                "S/N ${warranty.serialNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    DateField(
                        label = "Coverage ends",
                        date = warranty.endDate,
                        onDateChange = viewModel::setEndDate,
                        clearable = true,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                Text("Coverage", style = MaterialTheme.typography.titleMedium)
                InsetGroup {
                    CoverageRow(label = "Parts replacement", covered = warranty.partsCovered)
                    GroupDivider()
                    CoverageRow(label = "Labour & service", covered = warranty.labourCovered)
                }
            }

            if (warranty.terms.isNotBlank() || warranty.notes.isNotBlank()) {
                ElevatedCard {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                        Text("Terms and notes", style = MaterialTheme.typography.titleMedium)
                        if (warranty.terms.isNotBlank()) {
                            Text(warranty.terms, style = MaterialTheme.typography.bodyMedium)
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                FormField(
                    label = "Provider",
                    value = provider,
                    onValueChange = { provider = it },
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
                FormField(
                    label = "Serial number",
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                )
                FormField(
                    label = "Warranty terms",
                    value = terms,
                    onValueChange = { terms = it },
                    maxLines = 3,
                )
                FormField(
                    label = "Notes",
                    value = notes,
                    onValueChange = { notes = it },
                    maxLines = 3,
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterMd),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OemIconBadge(
            icon = if (covered) AppIcons.check else AppIcons.close,
            containerColor = if (covered) {
                MaterialTheme.extended.successContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = if (covered) {
                MaterialTheme.extended.onSuccessContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            size = 28.dp,
        )
        Text(
            text = if (covered) "$label covered" else "$label not covered",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
