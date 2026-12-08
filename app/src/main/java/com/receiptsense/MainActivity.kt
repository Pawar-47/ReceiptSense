package com.receiptsense

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.receiptsense.domain.model.ThemeMode
import com.receiptsense.domain.security.AppLockSession
import com.receiptsense.notifications.NotificationHelper
import com.receiptsense.ui.components.AddPurchaseFab
import com.receiptsense.ui.components.AppBottomBar
import com.receiptsense.ui.components.AppNavigationRail
import com.receiptsense.ui.navigation.ReceiptSenseNavHost
import com.receiptsense.ui.navigation.Routes
import com.receiptsense.ui.screens.deadlines.DeadlineFilterRequest
import com.receiptsense.ui.screens.lock.AppLockScreen
import com.receiptsense.ui.theme.ReceiptSenseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var appLockSession: AppLockSession
    @Inject lateinit var deadlineFilterRequest: DeadlineFilterRequest
    @Inject lateinit var claimStartRequest: com.receiptsense.ui.screens.claims.ClaimStartRequest

    private val incomingDeadlineId = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        extractNotificationTarget(intent)

        setContent {
            // Leaving the app locks the vault again; coming back asks for the credential.
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { appLockSession.lock() }

            val viewModel: MainViewModel = hiltViewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            val unlocked by appLockSession.unlocked.collectAsStateWithLifecycle()
            val pendingRoute by viewModel.pendingRoute.collectAsStateWithLifecycle()
            val deadlineTargetId by incomingDeadlineId

            LaunchedEffect(deadlineTargetId) {
                if (deadlineTargetId > 0L) {
                    viewModel.openFromDeadlineNotification(deadlineTargetId)
                    incomingDeadlineId.longValue = 0L
                }
            }

            // With the lock off nothing ever waits for an unlock, so a save is never parked:
            // the session follows the setting instead of assuming the vault is locked.
            LaunchedEffect(state.ready, state.settings.appLockEnabled) {
                if (state.ready) appLockSession.setEnabled(state.settings.appLockEnabled)
            }

            val systemDark = isSystemInDarkTheme()
            val dark = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(dark) {
                if (dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        ),
                    )
                }
            }

            ReceiptSenseTheme(
                darkTheme = dark,
                highContrast = state.settings.highContrast,
                comfortableMode = state.settings.comfortableSpacing,
            ) {
                if (state.ready) {
                    Box(Modifier.fillMaxSize()) {
                        // The shell stays composed under the lock, so a captured receipt, a
                        // filled-in form and a save in flight all survive the prompt.
                        ReceiptSenseShell(
                            startOnboarding = !state.settings.onboardingComplete,
                            deadlineFilterRequest = deadlineFilterRequest,
                            claimStartRequest = claimStartRequest,
                            pendingRoute = pendingRoute,
                            onConsumePendingRoute = viewModel::consumePendingRoute,
                        )
                        if (state.settings.appLockEnabled && !unlocked) {
                            // Opaque and clickable: nothing underneath can be seen or tapped.
                            Surface(
                                onClick = {},
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                AppLockScreen(
                                    onUnlocked = appLockSession::unlock,
                                    session = appLockSession,
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationTarget(intent)
    }

    private fun extractNotificationTarget(intent: Intent?) {
        val id = intent?.getLongExtra(NotificationHelper.EXTRA_DEADLINE_ID, 0L) ?: 0L
        if (id > 0L) {
            incomingDeadlineId.longValue = id
            intent?.removeExtra(NotificationHelper.EXTRA_DEADLINE_ID)
        }
    }
}

@Composable
private fun ReceiptSenseShell(
    startOnboarding: Boolean,
    deadlineFilterRequest: DeadlineFilterRequest,
    claimStartRequest: com.receiptsense.ui.screens.claims.ClaimStartRequest,
    pendingRoute: String?,
    onConsumePendingRoute: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute in Routes.topLevel

    val navigateToTopLevel: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(pendingRoute, startOnboarding) {
        if (pendingRoute != null && !startOnboarding) {
            if (pendingRoute in Routes.topLevel) {
                navigateToTopLevel(pendingRoute)
            } else {
                navController.navigate(pendingRoute) { launchSingleTop = true }
            }
            onConsumePendingRoute()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isTopLevel && useRail) {
                AppNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = navigateToTopLevel,
                    onAddPurchase = { navController.navigate(Routes.addPurchase()) },
                )
            }

            // Top-level phone screens scroll seamlessly underneath the floating One UI capsule dock.
            val scaffoldInsets = if (isTopLevel && !useRail) {
                WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            } else {
                WindowInsets.systemBars
            }

            Box(modifier = Modifier.weight(1f)) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = scaffoldInsets,
                ) { innerPadding ->
                    ReceiptSenseNavHost(
                        navController = navController,
                        startOnboarding = startOnboarding,
                        onOpenPurchasesTab = { navigateToTopLevel(Routes.PURCHASES) },
                        onOpenDeadlines = { filter ->
                            deadlineFilterRequest.set(filter)
                            navigateToTopLevel(Routes.DEADLINES)
                        },
                        onOpenClaimsTab = { navigateToTopLevel(Routes.CLAIMS) },
                        onStartClaim = { purchaseId ->
                            claimStartRequest.set(purchaseId)
                            navigateToTopLevel(Routes.CLAIMS)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }

                if (isTopLevel && !useRail) {
                    Box(
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomEnd)
                            .padding(
                                bottom = 92.dp,
                                end = 16.dp,
                            )
                            .navigationBarsPadding(),
                    ) {
                        AddPurchaseFab(
                            expanded = currentRoute == Routes.HOME || currentRoute == Routes.PURCHASES,
                            onClick = { navController.navigate(Routes.addPurchase()) },
                        )
                    }

                    AppBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = navigateToTopLevel,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}
