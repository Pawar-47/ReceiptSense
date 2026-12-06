package com.receiptsense.ui.screens.claimdetails

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.ui.components.DateField
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.EmptyState
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.RoundIconButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import java.time.LocalDate

@Composable
fun ClaimDetailsScreen(
    onBack: () -> Unit,
    onOpenPurchase: (Long) -> Unit,
    viewModel: ClaimDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        ScreenHeader(
            title = state.claim?.type?.label?.let { "$it claim" } ?: "Claim",
            subtitle = state.purchase?.title,
            onBack = onBack,
            actions = {
                if (state.claim != null) {
                    RoundIconButton(
                        icon = AppIcons.edit,
                        label = "Edit claim",
                        onClick = viewModel::showEditClaim,
                        modifier = Modifier.testTag("claim_edit_button"),
                    )
                    RoundIconButton(
                        icon = AppIcons.delete,
                        label = "Delete claim",
                        onClick = { confirmDelete = true },
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("claim_delete_button"),
                    )
                }
            },
        )

        val claim = state.claim
        if (claim == null && !state.loading) {
            EmptyState(
                icon = AppIcons.claims,
                title = "Claim not found",
                message = "It may have been deleted from this device.",
            )
            return@Column
        }
        if (claim == null) return@Column

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            ElevatedCard(onClick = { onOpenPurchase(claim.purchaseId) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.purchase?.title ?: "Purchase",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (claim.referenceNumber.isBlank()) {
                                "Opened ${Dates.format(claim.openedDate)}"
                            } else {
                                "Ref ${claim.referenceNumber} · Opened ${Dates.format(claim.openedDate)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(Dimens.gutterSm))
                    StatusPill(
                        text = claim.status.label,
                        tone = if (claim.status.isClosed) PillTone.Success else PillTone.Warning,
                    )
                }
                if (claim.problem.isNotBlank()) {
                    Spacer(Modifier.height(Dimens.gutterMd))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(Modifier.height(Dimens.gutterMd))
                    Text(claim.problem, style = MaterialTheme.typography.bodyMedium)
                }
                if (claim.resolution.isNotBlank()) {
                    Spacer(Modifier.height(Dimens.gutterSm))
                    Text(
                        text = "Resolution: ${claim.resolution}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (claim.contactName.isNotBlank()) {
                    Spacer(Modifier.height(Dimens.gutterSm))
                    Text(
                        text = "Contact: ${claim.contactName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (claim.contactPhone.isNotBlank() || claim.contactEmail.isNotBlank()) {
                    Spacer(Modifier.height(Dimens.gutterSm))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (claim.contactPhone.isNotBlank()) {
                            AssistChip(
                                onClick = {
                                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${claim.contactPhone}"))
                                    runCatching { context.startActivity(dial) }
                                },
                                leadingIcon = {
                                    Icon(AppIcons.phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(claim.contactPhone) },
                            )
                        }
                        if (claim.contactEmail.isNotBlank()) {
                            AssistChip(
                                onClick = {
                                    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${claim.contactEmail}"))
                                    runCatching { context.startActivity(mail) }
                                },
                                leadingIcon = {
                                    Icon(AppIcons.email, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(claim.contactEmail) },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                Text("Update status", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                ) {
                    ClaimStatus.entries.forEach { status ->
                        FilterChip(
                            selected = claim.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = { Text(status.label, maxLines = 1) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Repairs", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(
                        onClick = viewModel::showAddRepair,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("claim_add_repair_button"),
                    ) {
                        Icon(AppIcons.add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Dimens.gutterXs))
                        Text("Add")
                    }
                }
                if (state.repairs.isEmpty()) {
                    ElevatedCard {
                        Text(
                            "No repairs recorded yet. Add one when a technician or courier touches this product.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    InsetGroup {
                        state.repairs.forEachIndexed { index, repair ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(start = Dimens.gutterLg),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = Dimens.gutterLg, top = Dimens.gutterMd, bottom = Dimens.gutterMd, end = Dimens.gutterXs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(repair.description, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        listOf(
                                            Dates.format(repair.serviceDate),
                                            repair.provider.ifBlank { "No provider" },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    Money.format(repair.costMinor, repair.currencyCode),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                IconButton(onClick = { viewModel.deleteRepair(repair) }) {
                                    Icon(
                                        AppIcons.delete,
                                        contentDescription = "Delete repair",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.activity.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Text("Claim timeline", style = MaterialTheme.typography.titleMedium)
                    InsetGroup {
                        state.activity.forEachIndexed { index, event ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(start = Dimens.gutterLg),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Dimens.gutterLg),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(event.title, style = MaterialTheme.typography.bodyMedium)
                                    if (event.detail.isNotBlank()) {
                                        Text(
                                            event.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    Dates.formatShort(Dates.toLocalDate(event.occurredAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Dimens.section))
        }
    }

    if (state.addingRepair) {
        AddRepairDialog(
            currencyCode = state.claim?.currencyCode ?: "USD",
            defaultDate = state.today,
            onDismiss = viewModel::hideAddRepair,
            onAdd = viewModel::addRepair,
        )
    }

    if (state.editingClaim) {
        state.claim?.let { current ->
            EditClaimDialog(
                claim = current,
                onDismiss = viewModel::hideEditClaim,
                onSave = viewModel::updateClaim,
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this claim?") },
            text = { Text("The claim record and its timeline entries will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.deleteClaim()
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun EditClaimDialog(
    claim: ClaimEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit,
) {
    var problem by remember(claim) { mutableStateOf(claim.problem) }
    var reference by remember(claim) { mutableStateOf(claim.referenceNumber) }
    var contactName by remember(claim) { mutableStateOf(claim.contactName) }
    var contactPhone by remember(claim) { mutableStateOf(claim.contactPhone) }
    var contactEmail by remember(claim) { mutableStateOf(claim.contactEmail) }
    var resolution by remember(claim) { mutableStateOf(claim.resolution) }
    var notes by remember(claim) { mutableStateOf(claim.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit claim") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                OutlinedTextField(
                    value = problem,
                    onValueChange = { problem = it },
                    label = { Text("What happened?") },
                    isError = problem.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Reference number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("Contact person") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text("Support phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = contactEmail,
                    onValueChange = { contactEmail = it },
                    label = { Text("Support email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = resolution,
                    onValueChange = { resolution = it },
                    label = { Text("Resolution") },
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
                    onSave(problem, reference, contactName, contactPhone, contactEmail, resolution, notes)
                },
                enabled = problem.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddRepairDialog(
    currencyCode: String,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onAdd: (String, String, Long, LocalDate) -> Unit,
) {
    var description by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var date by remember { mutableStateOf<LocalDate?>(defaultDate) }
    val costInvalid = cost.isNotBlank() && Money.parseToMinor(cost, currencyCode) == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record a repair") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("What was done *") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = provider,
                    onValueChange = { provider = it },
                    label = { Text("Shop or technician") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Cost ($currencyCode)") },
                    isError = costInvalid,
                    supportingText = if (costInvalid) {
                        { Text("Enter a valid non-negative amount") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                DateField(
                    label = "Service date",
                    date = date,
                    onDateChange = { date = it },
                    clearable = false,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minor = if (cost.isBlank()) 0L else (Money.parseToMinor(cost, currencyCode) ?: return@TextButton)
                    onAdd(description, provider, minor, date ?: defaultDate)
                },
                enabled = description.isNotBlank() && !costInvalid,
            ) { Text("Save repair") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
