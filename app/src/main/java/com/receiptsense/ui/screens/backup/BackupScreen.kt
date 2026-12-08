package com.receiptsense.ui.screens.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.ExpandableSection
import com.receiptsense.ui.components.GroupDivider
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var restoreInfoExpanded by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.restore(uri)
    }
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) viewModel.exportCsv(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader(
            title = "Backup & restore",
            subtitle = "Portable .zip archive",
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
            ElevatedCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OemIconBadge(
                        icon = AppIcons.offline,
                        containerColor = MaterialTheme.extended.successContainer,
                        contentColor = MaterialTheme.extended.onSuccessContainer,
                        size = 42.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Private & portable",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Save a single .zip file anywhere you choose. Nothing leaves this device automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            val message = state.message
            if (message != null) {
                val isDark = LocalDarkTheme.current
                Surface(
                    onClick = viewModel::dismissMessage,
                    shape = RoundedCornerShape(16.dp),
                    color = if (state.isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.extended.successContainer
                    },
                    contentColor = if (state.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.extended.onSuccessContainer
                    },
                    border = BorderStroke(
                        0.5.dp,
                        if (state.isError) {
                            MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.5f else 0.25f)
                        } else {
                            MaterialTheme.extended.success.copy(alpha = if (isDark) 0.5f else 0.25f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_message_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (state.isError) AppIcons.warning else AppIcons.checkCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            AppIcons.close,
                            contentDescription = "Dismiss message",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                PrimaryButton(
                    label = "Export backup (.zip)",
                    onClick = {
                        exportLauncher.launch("receiptsense-backup-${LocalDate.now()}.zip")
                    },
                    icon = AppIcons.upload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_button"),
                    enabled = !state.working,
                )

                SecondaryButton(
                    label = "Restore from backup",
                    onClick = {
                        importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    icon = AppIcons.restore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_restore_button"),
                    enabled = !state.working,
                )

                SecondaryButton(
                    label = "Export purchases as CSV",
                    onClick = {
                        csvLauncher.launch("receiptsense-purchases-${LocalDate.now()}.csv")
                    },
                    icon = AppIcons.share,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_csv_button"),
                    enabled = !state.working,
                )
            }

            if (state.working) {
                ElevatedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Preparing vault archive…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            InsetGroup {
                BackupContentRow(
                    icon = AppIcons.purchases,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Purchases & itemized lines",
                    subtitle = "Prices, merchants, categories & tax breakdown",
                )
                GroupDivider()
                BackupContentRow(
                    icon = AppIcons.document,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Receipt scans & attachments",
                    subtitle = "Original photos, PDFs & extracted OCR text",
                )
                GroupDivider()
                BackupContentRow(
                    icon = AppIcons.verified,
                    containerColor = MaterialTheme.extended.successContainer,
                    contentColor = MaterialTheme.extended.onSuccessContainer,
                    title = "Deadlines, warranties & claims",
                    subtitle = "Per-item return dates, coverage & repair notes",
                )
            }

            ExpandableSection(
                title = "How restore handles existing records",
                subtitle = "Safe merge without wiping current purchases",
                expanded = restoreInfoExpanded,
                onToggle = { restoreInfoExpanded = !restoreInfoExpanded },
            ) {
                Text(
                    text = "Restoring merges the backup into your current vault. Matching records are " +
                        "updated while newer local purchases stay untouched, and active reminders are " +
                        "automatically rescheduled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(Dimens.section))
        }
    }
}

@Composable
private fun BackupContentRow(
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
