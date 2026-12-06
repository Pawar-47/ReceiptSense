package com.receiptsense.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.receiptsense.R
import com.receiptsense.ui.components.OemIconBadge
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.icons.OemReceiptIcon
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.extended

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var name by remember { mutableStateOf("") }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.finish(name, onFinish)
    }

    val completeOnboarding: () -> Unit = {
        focusManager.clearFocus()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.finish(name, onFinish)
        }
    }

    val isDark = LocalDarkTheme.current

    Column(
        // The keyboard shrinks this column (imePadding) and the name field is scrolled
        // back into view while it is focused (imeNestedScroll), so it never sits under the
        // keyboard on a short screen.
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .imeNestedScroll()
            .padding(horizontal = Dimens.pageMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(Dimens.section))

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                0.5.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.4f),
            ),
            shadowElevation = if (isDark) 0.dp else 2.dp,
            modifier = Modifier.size(width = 196.dp, height = 148.dp),
        ) {
            // The launcher mark itself, so onboarding opens on the same receipt, scan line and
            // warranty shield the launcher and the home screen carry.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                OemReceiptIcon(iconSize = 124.dp)
            }
        }

        Spacer(Modifier.height(Dimens.gutterXl))

        Text(
            text = "ReceiptSense",
            style = MaterialTheme.typography.displayMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Dimens.gutterSm))
        Text(
            text = "Never lose a receipt, return, or warranty.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(Dimens.section))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
        ) {
            Benefit(
                icon = AppIcons.offline,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                title = "Everything stays on this phone",
                detail = "No account, no upload, no server. Your receipts are yours.",
            )
            Benefit(
                icon = AppIcons.deadlines,
                containerColor = MaterialTheme.extended.warningContainer,
                contentColor = MaterialTheme.extended.onWarningContainer,
                title = "Deadlines you cannot miss",
                detail = "Return windows and warranties remind you before they close.",
            )
            Benefit(
                icon = AppIcons.claims,
                containerColor = MaterialTheme.extended.successContainer,
                contentColor = MaterialTheme.extended.onSuccessContainer,
                title = "Claims without the scramble",
                detail = "Keep the reference number, the calls, and the repair in one place.",
            )
        }

        Spacer(Modifier.height(Dimens.section))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("What should we call you?") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_input"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            shape = RoundedCornerShape(16.dp),
        )
        Text(
            text = "Optional — it only appears in the greeting on the home screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.gutterXs),
        )

        Spacer(Modifier.height(Dimens.gutterXl))

        PrimaryButton(
            label = "Start protecting",
            onClick = completeOnboarding,
            icon = AppIcons.check,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_start_button"),
        )

        Spacer(Modifier.height(Dimens.gutterLg))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AppIcons.lock,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
                "Local-first by design",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(Dimens.section))
    }
}

@Composable
private fun Benefit(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    title: String,
    detail: String,
) {
    val isDark = LocalDarkTheme.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            0.5.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.6f else 0.35f),
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.gutterLg),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OemIconBadge(
                icon = icon,
                containerColor = containerColor,
                contentColor = contentColor,
                size = 42.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
