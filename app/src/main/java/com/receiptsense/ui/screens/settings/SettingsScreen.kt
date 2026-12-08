package com.receiptsense.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.receiptsense.BuildConfig
import com.receiptsense.core.util.Dates
import com.receiptsense.domain.model.ThemeMode
import com.receiptsense.ui.components.Avatar
import com.receiptsense.ui.components.CURRENCY_CHOICES
import com.receiptsense.ui.components.ElevatedCard
import com.receiptsense.ui.components.FormField
import com.receiptsense.ui.components.InsetGroup
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.OneUiCollapsingHeader
import com.receiptsense.ui.components.PillTone
import com.receiptsense.ui.components.SelectablePill
import com.receiptsense.ui.components.StatusPill
import com.receiptsense.ui.components.initialsOf
import com.receiptsense.ui.components.oneUiCollapseProgress
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.OneUiCardRadius
import com.receiptsense.ui.theme.extended

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPro: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appLock by viewModel.appLock.collectAsStateWithLifecycle()
    val systemAccess by viewModel.systemAccess.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var nameDraft by remember { mutableStateOf(settings.userName) }
    var nameFocused by remember { mutableStateOf(false) }
    var showCustomDays by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val collapseProgress by remember {
        derivedStateOf { scrollState.oneUiCollapseProgress() }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshSystemAccess()
        if (granted) {
            viewModel.setNotificationsEnabled(true)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemAccess()
    }

    LaunchedEffect(settings.userName) {
        if (!nameFocused) {
            nameDraft = settings.userName
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.commitUserName(nameDraft)
        }
    }

    LaunchedEffect(feedbackMessage) {
        val message = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            OneUiCollapsingHeader(
                title = "Settings",
                collapseProgress = collapseProgress,
                onBack = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = Dimens.pageMargin)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
            ) {
                Spacer(Modifier.height(2.dp))
                ElevatedCard(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val avatarSeed = nameDraft.ifBlank { "ReceiptSense" }
                        Avatar(
                            initials = initialsOf(avatarSeed),
                            seed = avatarSeed,
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            NameField(
                                value = nameDraft,
                                onValueChange = {
                                    nameDraft = it
                                    viewModel.saveUserNameDraft(it)
                                },
                                onFocusChanged = { focused ->
                                    val wasFocused = nameFocused
                                    nameFocused = focused
                                    if (wasFocused && !focused) {
                                        viewModel.commitUserName(nameDraft)
                                    }
                                },
                                onDone = {
                                    viewModel.commitUserName(nameDraft)
                                    focusManager.clearFocus()
                                },
                            )
                        }
                        StatusPill(
                            text = if (settings.proEntitled) "Pro" else "Free",
                            tone = if (settings.proEntitled) PillTone.Success else PillTone.Neutral,
                            icon = if (settings.proEntitled) AppIcons.pro else null,
                        )
                    }
                }

                SectionLabel("Appearance & accessibility")
                InsetGroup {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.gutterLg),
                    ) {
                        val modes = ThemeMode.entries
                        modes.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.LIGHT -> "Light"
                                            ThemeMode.DARK -> "Dark"
                                        },
                                    )
                                },
                            )
                        }
                    }
                    GroupInsetDivider()
                    SwitchRow(
                        icon = AppIcons.shield,
                        badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                        badgeContent = MaterialTheme.colorScheme.primary,
                        title = "High-contrast outlines",
                        subtitle = "Crisper card borders and deeper OLED contrast",
                        checked = settings.highContrast,
                        switchTestTag = "settings_high_contrast_switch",
                        onCheckedChange = viewModel::setHighContrast,
                    )
                    GroupInsetDivider()
                    SwitchRow(
                        icon = AppIcons.tune,
                        badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
                        badgeContent = MaterialTheme.colorScheme.secondary,
                        title = "Comfortable touch targets",
                        subtitle = "Larger buttons and extra spacing for one-handed use",
                        checked = settings.comfortableSpacing,
                        switchTestTag = "settings_comfortable_switch",
                        onCheckedChange = viewModel::setComfortableSpacing,
                    )
                }

                SectionLabel("Receipt defaults & currency")
                InsetGroup {
                    Box {
                        var currencyMenu by remember { mutableStateOf(false) }
                        RowItem(
                            icon = AppIcons.store,
                            badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                            badgeContent = MaterialTheme.colorScheme.primary,
                            title = "Default currency",
                            subtitle = "New totals and scans use ${settings.defaultCurrency}",
                            onClick = { currencyMenu = true },
                            testTag = "settings_currency_row",
                        )
                        DropdownMenu(
                            expanded = currencyMenu,
                            onDismissRequest = { currencyMenu = false },
                        ) {
                            CURRENCY_CHOICES.forEach { code ->
                                DropdownMenuItem(
                                    text = { Text(code) },
                                    onClick = {
                                        viewModel.setCurrency(code)
                                        currencyMenu = false
                                    },
                                )
                            }
                        }
                    }
                    GroupInsetDivider()
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OemIconBadge(
                                icon = AppIcons.schedule,
                                containerColor = MaterialTheme.extended.warningContainer,
                                contentColor = MaterialTheme.extended.onWarningContainer,
                                size = 36.dp,
                            )
                            Column {
                                Text("Default return window", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (settings.defaultReturnDays == 0) {
                                        "Not set automatically"
                                    } else {
                                        "${settings.defaultReturnDays} days from purchase"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                        ) {
                            listOf(14 to "14 days", 30 to "30 days", 60 to "60 days", 0 to "None").forEach { (days, label) ->
                                SelectablePill(
                                    label = label,
                                    selected = settings.defaultReturnDays == days,
                                    onClick = { viewModel.setDefaultReturnDays(days) },
                                )
                            }
                        }
                    }
                    GroupInsetDivider()
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OemIconBadge(
                                icon = AppIcons.verified,
                                containerColor = MaterialTheme.extended.successContainer,
                                contentColor = MaterialTheme.extended.onSuccessContainer,
                                size = 36.dp,
                            )
                            Column {
                                Text("Default warranty", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when (settings.defaultWarrantyMonths) {
                                        0 -> "Not set automatically"
                                        12 -> "1 year from purchase"
                                        else -> "${settings.defaultWarrantyMonths} months from purchase"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                        ) {
                            listOf(0 to "None", 12 to "1 year", 24 to "2 years", 36 to "3 years").forEach { (months, label) ->
                                SelectablePill(
                                    label = label,
                                    selected = settings.defaultWarrantyMonths == months,
                                    onClick = { viewModel.setDefaultWarrantyMonths(months) },
                                )
                            }
                        }
                    }
                }

                SectionLabel("Reminders")
                InsetGroup {
                    SwitchRow(
                        icon = AppIcons.notifications,
                        badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                        badgeContent = MaterialTheme.colorScheme.primary,
                        title = "Deadline reminders",
                        subtitle = "Alert before return windows or warranties close",
                        checked = settings.notificationsEnabled,
                        switchTestTag = "settings_notifications_switch",
                        onCheckedChange = { enabled ->
                            viewModel.setNotificationsEnabled(enabled)
                            if (enabled &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !systemAccess.notificationsAllowed
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    if (settings.notificationsEnabled && !systemAccess.notificationsAllowed) {
                        Surface(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.extended.warningContainer,
                            contentColor = MaterialTheme.extended.onWarningContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterSm)
                                .testTag("settings_notification_permission_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .padding(Dimens.gutterMd),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.warning, contentDescription = null, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Notifications blocked by Android", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Tap to enable notifications in Android settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Icon(AppIcons.chevronRight, contentDescription = null)
                            }
                        }
                    }
                    GroupInsetDivider()
                    Column(
                        modifier = Modifier.padding(Dimens.gutterLg),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                    ) {
                        Text("Remind me before", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
                        ) {
                            val offsets = (listOf(30, 14, 7, 3, 1, 0) + settings.reminderOffsets)
                                .distinct()
                                .sortedDescending()
                            offsets.forEach { offset ->
                                val selected = settings.reminderOffsets.contains(offset)
                                SelectablePill(
                                    label = when (offset) {
                                        0 -> "On the day"
                                        1 -> "1 day"
                                        else -> "$offset days"
                                    },
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            settings.reminderOffsets - offset
                                        } else {
                                            settings.reminderOffsets + offset
                                        }
                                        viewModel.setReminderOffsets(next.ifEmpty { listOf(0) })
                                    },
                                )
                            }
                            SelectablePill(
                                label = "Custom…",
                                selected = false,
                                onClick = { showCustomDays = true },
                            )
                        }
                    }
                    GroupInsetDivider()
                    RowItem(
                        icon = AppIcons.schedule,
                        badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
                        badgeContent = MaterialTheme.colorScheme.secondary,
                        title = "Delivery time",
                        subtitle = "${formatTime(settings.reminderHour, settings.reminderMinute)} · local device time",
                        testTag = "settings_delivery_time_row",
                        onClick = { showTime = true },
                        trailing = {
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                    )
                    GroupInsetDivider()
                    val exactAllowed = systemAccess.exactAlarmsAllowed
                    val openExactAlarmSettings: (() -> Unit)? =
                        if (!exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        } else {
                            null
                        }
                    RowItem(
                        icon = AppIcons.notifications,
                        badgeContainer = if (exactAllowed) MaterialTheme.extended.successContainer else MaterialTheme.extended.warningContainer,
                        badgeContent = if (exactAllowed) MaterialTheme.extended.onSuccessContainer else MaterialTheme.extended.onWarningContainer,
                        title = "Exact alarm access",
                        subtitle = if (exactAllowed) {
                            "Granted · alerts fire at the exact minute"
                        } else {
                            "Tap to allow exact alarm scheduling"
                        },
                        testTag = "settings_exact_alarm_row",
                        onClick = openExactAlarmSettings,
                        trailing = {
                            StatusPill(
                                text = if (exactAllowed) "Granted" else "Allow",
                                tone = if (exactAllowed) PillTone.Success else PillTone.Warning,
                            )
                        },
                    )
                }

                SectionLabel("Privacy & backup")
                InsetGroup {
                    SwitchRow(
                        icon = AppIcons.lock,
                        badgeContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        badgeContent = MaterialTheme.colorScheme.tertiary,
                        title = "App lock",
                        subtitle = if (appLock.deviceSecure) {
                            "Require device screen lock on open"
                        } else {
                            "Needs a screen lock on this device"
                        },
                        checked = settings.appLockEnabled,
                        switchTestTag = "settings_app_lock_switch",
                        onCheckedChange = viewModel::setAppLock,
                    )
                    if (!appLock.deviceSecure) {
                        GroupInsetDivider()
                        RowItem(
                            icon = AppIcons.settings,
                            badgeContainer = MaterialTheme.extended.attentionContainer,
                            badgeContent = MaterialTheme.extended.onAttentionContainer,
                            title = "Set a screen lock",
                            subtitle = "Open Android security settings",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                }
                            },
                            testTag = "settings_security_row",
                        )
                    }
                    if (appLock.error != null) {
                        Surface(
                            onClick = viewModel::dismissAppLockMessage,
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.extended.warningContainer,
                            contentColor = MaterialTheme.extended.onWarningContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.gutterLg),
                        ) {
                            Row(
                                modifier = Modifier.padding(Dimens.gutterMd),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.warning, contentDescription = null, modifier = Modifier.size(20.dp))
                                Text(appLock.error ?: "", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    GroupInsetDivider()
                    RowItem(
                        icon = AppIcons.upload,
                        badgeContainer = MaterialTheme.extended.successContainer,
                        badgeContent = MaterialTheme.extended.onSuccessContainer,
                        title = "Backup & restore",
                        subtitle = settings.lastBackupAtEpochMilli?.let {
                            "Last backup ${Dates.format(Dates.toLocalDate(java.time.Instant.ofEpochMilli(it)))}"
                        } ?: "Export or restore your offline vault",
                        onClick = onOpenBackup,
                        testTag = "settings_backup_row",
                    )
                    GroupInsetDivider()
                    RowItem(
                        icon = AppIcons.restore,
                        badgeContainer = MaterialTheme.extended.warningContainer,
                        badgeContent = MaterialTheme.extended.onWarningContainer,
                        title = "Rebuild reminders",
                        subtitle = "Recalculate alarms for all active deadlines",
                        onClick = viewModel::rescheduleEverything,
                        testTag = "settings_rebuild_reminders_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.gutterLg),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            AppIcons.offline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.extended.success,
                        )
                        Text(
                            "100% offline on this device. No account required and nothing is uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SectionLabel("ReceiptSense Pro")
                Surface(
                    onClick = onOpenPro,
                    shape = RoundedCornerShape(OneUiCardRadius),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pro_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 64.dp)
                            .padding(Dimens.gutterLg),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.pro, contentDescription = null)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (settings.proEntitled) "Pro is active" else "Go unlimited",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                if (settings.proEntitled) {
                                    "Thank you for supporting local-first purchase protection."
                                } else {
                                    "Unlimited purchases, claim-ready PDFs and full backups."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Icon(AppIcons.chevronRight, contentDescription = null)
                    }
                }

                Text(
                    text = "ReceiptSense · version ${BuildConfig.VERSION_NAME} · local-first by design",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.gutterLg),
                )
                Spacer(Modifier.height(Dimens.section))
            }
        }
    }

    if (showCustomDays) {
        var days by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomDays = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Remind me before") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd)) {
                    Text(
                        "How many days before the deadline? 0 reminds on the day itself.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FormField(
                        label = "Days before",
                        value = days,
                        onValueChange = { days = it.filter(Char::isDigit).take(3) },
                        placeholder = "e.g., 7",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        days.toIntOrNull()?.let(viewModel::addReminderOffset)
                        showCustomDays = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDays = false }) { Text("Cancel") }
            },
        )
    }

    if (showTime) {
        val timeState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = false,
        )
        Dialog(onDismissRequest = { showTime = false }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.gutterXl),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
                ) {
                    Text("Remind me at", style = MaterialTheme.typography.titleMedium)
                    TimePicker(state = timeState)
                    Text(
                        "Reminders are delivered at this time on your device's own clock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showTime = false }) { Text("Cancel") }
                        TextButton(
                            onClick = {
                                viewModel.setReminderTime(timeState.hour, timeState.minute)
                                showTime = false
                            },
                        ) { Text("Set") }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupInsetDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 68.dp),
    )
}

/** "9:00 AM": the time a person reads, not an hour number. */
private fun formatTime(hour: Int, minute: Int): String {
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val suffix = if (hour >= 12) "PM" else "AM"
    return "%d:%02d %s".format(displayHour, minute, suffix)
}

@Composable
private fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "Your name",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_name_field")
                .onFocusChanged { onFocusChanged(it.isFocused) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            textStyle = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = "Add your name",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Dimens.gutterSm, top = Dimens.gutterSm),
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    badgeContainer: Color,
    badgeContent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTestTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(Dimens.gutterLg),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OemIconBadge(
            icon = icon,
            containerColor = badgeContainer,
            contentColor = badgeContent,
            size = 36.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}

@Composable
private fun RowItem(
    icon: ImageVector,
    badgeContainer: Color,
    badgeContent: Color,
    title: String,
    subtitle: String,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(Dimens.gutterLg),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OemIconBadge(
                icon = icon,
                containerColor = badgeContainer,
                contentColor = badgeContent,
                size = 36.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (trailing != null) {
                trailing()
            } else if (onClick != null) {
                Icon(
                    AppIcons.chevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        ) { content() }
    } else {
        content()
    }
}
