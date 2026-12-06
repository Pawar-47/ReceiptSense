package com.receiptsense.ui.screens.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.IconBubble
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.components.ScreenHeader
import com.receiptsense.ui.components.SecondaryButton
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.extended
import java.time.LocalDate

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(title = "Backup & restore", onBack = onBack)

        Column(
            modifier = Modifier
                .padding(horizontal = Dimens.pageMargin)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
        ) {
            ElevatedCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBubble(
                        icon = AppIcons.offline,
                        container = MaterialTheme.extended.successContainer,
                        content = MaterialTheme.extended.onSuccessContainer,
                    )
                    Column {
                        Text("You choose the destination", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "A backup is a single .zip file you keep yourself — in Files, on a drive, or " +
                                "anywhere else. Nothing is uploaded automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            ElevatedCard {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    Text("What a backup contains", style = MaterialTheme.typography.titleMedium)
                    listOf(
                        "Purchases, items and categories",
                        "Receipt images and attached documents",
                        "Deadlines and warranty coverage",
                        "Claims, repairs and the activity timeline",
                        "Your settings and reminder schedule",
                    ).forEach { line ->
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
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            PrimaryButton(
                label = "Export backup",
                onClick = {
                    val name = "receiptsense-backup-${LocalDate.now()}.zip"
                    exportLauncher.launch(name)
                },
                icon = AppIcons.upload,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_export_button"),
                enabled = !state.working,
            )

            SecondaryButton(
                label = "Restore from a backup",
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                icon = AppIcons.restore,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_restore_button"),
                enabled = !state.working,
            )

            SecondaryButton(
                label = "Export purchases as CSV",
                onClick = { csvLauncher.launch("receiptsense-purchases-${LocalDate.now()}.csv") },
                icon = AppIcons.share,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_csv_button"),
                enabled = !state.working,
            )

            if (state.working) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(Dimens.gutterSm))
                    Text("Working…", style = MaterialTheme.typography.bodySmall)
                }
            }

            val message = state.message
            if (message != null) {
                Surface(
                    onClick = viewModel::dismissMessage,
                    shape = MaterialTheme.shapes.medium,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_message_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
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
                    }
                }
            }

            ElevatedCard {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm)) {
                    StatusPill(text = "Restore is additive", tone = PillTone.Neutral, icon = AppIcons.info)
                    Text(
                        "Restoring merges the backup into what is already here. Records with the same " +
                            "identifier are replaced, everything else is kept. Reminders are rebuilt from " +
                            "the restored deadlines so no stale alarm can fire.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(Dimens.section))
        }
    }
}
