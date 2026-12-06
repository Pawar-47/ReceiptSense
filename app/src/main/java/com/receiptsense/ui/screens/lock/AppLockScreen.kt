package com.receiptsense.ui.screens.lock

import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.receiptsense.domain.security.AppLockSession
import com.receiptsense.ui.components.PrimaryButton
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.CardShape
import com.receiptsense.ui.theme.Dimens

/**
 * Optional app lock. It defers to the device's own credential check — ReceiptSense never
 * stores or verifies a PIN of its own. If the device has no secure lock screen the app
 * unlocks immediately rather than trapping the user out of their own records.
 *
 * It is drawn over the shell, never in place of it, so a receipt that was captured and a
 * form that was filled in are still there when the credential is confirmed. A cancelled or
 * failed prompt keeps the vault locked and says what is still waiting behind it.
 */
@Composable
fun AppLockScreen(
    onUnlocked: () -> Unit,
    session: AppLockSession,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var asked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        session.endAuthentication()
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            onUnlocked()
        } else {
            message = "ReceiptSense stays locked. What you captured is still here."
        }
    }

    val requestUnlock: () -> Unit = {
        message = null
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            "Unlock ReceiptSense",
            "Confirm it is you to open your purchase vault",
        )
        if (intent == null) {
            onUnlocked()
        } else {
            session.beginAuthentication()
            launcher.launch(intent)
        }
    }

    // One prompt per visit: the launcher is only asked for when the lock appears.
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            requestUnlock()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.pageMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(88.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(AppIcons.lock, contentDescription = null, modifier = Modifier.size(40.dp))
                }
            }
            Spacer(Modifier.height(Dimens.gutterXl))
            Text(
                text = "ReceiptSense is locked",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.gutterSm))
            Text(
                text = message ?: "Your receipts and deadlines stay hidden until the device confirms it is you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.gutterXl))
            PrimaryButton(
                label = "Unlock",
                onClick = requestUnlock,
                icon = AppIcons.lock,
                modifier = Modifier.testTag("app_lock_unlock_button"),
            )
        }
    }
}
