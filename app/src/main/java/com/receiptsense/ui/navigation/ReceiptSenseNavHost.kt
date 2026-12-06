package com.receiptsense.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.receiptsense.ui.screens.addpurchase.AddPurchaseScreen
import com.receiptsense.ui.screens.backup.BackupScreen
import com.receiptsense.ui.screens.claimdetails.ClaimDetailsScreen
import com.receiptsense.ui.screens.claims.ClaimsScreen
import com.receiptsense.ui.screens.deadlines.DeadlinesScreen
import com.receiptsense.ui.screens.home.HomeScreen
import com.receiptsense.ui.screens.ocr.OcrReviewScreen
import com.receiptsense.ui.screens.onboarding.OnboardingScreen
import com.receiptsense.ui.screens.pro.ProScreen
import com.receiptsense.ui.screens.purchasedetails.PurchaseDetailsScreen
import com.receiptsense.ui.screens.purchaseform.PurchaseFormScreen
import com.receiptsense.ui.screens.purchases.PurchasesScreen
import com.receiptsense.ui.screens.search.SearchScreen
import com.receiptsense.ui.screens.settings.SettingsScreen
import com.receiptsense.ui.screens.warranty.WarrantyDetailsScreen

@Composable
fun ReceiptSenseNavHost(
    navController: NavHostController,
    startOnboarding: Boolean,
    modifier: Modifier = Modifier,
    onOpenPurchasesTab: () -> Unit = {
        navController.navigate(Routes.PURCHASES) { launchSingleTop = true }
    },
    onOpenDeadlines: (String?) -> Unit = {},
    onOpenClaimsTab: () -> Unit = {
        navController.navigate(Routes.CLAIMS) { launchSingleTop = true }
    },
    onStartClaim: (Long) -> Unit = {
        navController.navigate(Routes.CLAIMS) { launchSingleTop = true }
    },
) {
    val openPurchase: (Long) -> Unit = { id -> navController.navigate(Routes.purchase(id)) }
    val openSettings: () -> Unit = { navController.navigate(Routes.SETTINGS) }
    val openAddFlow: () -> Unit = { navController.navigate(Routes.addPurchase()) }
    val openPro: () -> Unit = { navController.navigate(Routes.PRO) }

    NavHost(
        navController = navController,
        startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinish = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onAddPurchase = openAddFlow,
                onOpenPurchase = openPurchase,
                onOpenPurchases = onOpenPurchasesTab,
                onOpenDeadlines = onOpenDeadlines,
                onOpenClaims = onOpenClaimsTab,
                onOpenClaim = { id -> navController.navigate(Routes.claim(id)) },
                onOpenSettings = openSettings,
            )
        }

        composable(Routes.PURCHASES) {
            PurchasesScreen(
                onOpenPurchase = openPurchase,
                onAddPurchase = openAddFlow,
                onOpenSettings = openSettings,
            )
        }

        composable(Routes.DEADLINES) {
            DeadlinesScreen(
                onOpenPurchase = openPurchase,
                onOpenSettings = openSettings,
            )
        }

        composable(Routes.CLAIMS) {
            ClaimsScreen(
                onOpenClaim = { id -> navController.navigate(Routes.claim(id)) },
                onAddPurchase = openAddFlow,
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(onOpenPurchase = openPurchase)
        }

        composable(
            route = Routes.ADD_PURCHASE,
            arguments = listOf(
                navArgument(Routes.ARG_PURCHASE_ID) {
                    type = NavType.LongType
                    defaultValue = 0L
                },
            ),
        ) {
            AddPurchaseScreen(
                onBack = { navController.popBackStack() },
                onOpenPurchase = openPurchase,
                onAttached = { navController.popBackStack() },
                onReady = {
                    navController.navigate(Routes.OCR_REVIEW) {
                        popUpTo(Routes.ADD_PURCHASE) { inclusive = true }
                    }
                },
                onManualEntry = {
                    navController.navigate(Routes.editPurchase(0L)) {
                        popUpTo(Routes.ADD_PURCHASE) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.OCR_REVIEW) {
            OcrReviewScreen(
                onBack = { navController.popBackStack() },
                onContinue = {
                    navController.navigate(Routes.editPurchase(0L)) {
                        popUpTo(Routes.OCR_REVIEW) { inclusive = true }
                    }
                },
                onManualEntry = {
                    navController.navigate(Routes.editPurchase(0L)) {
                        popUpTo(Routes.OCR_REVIEW) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = Routes.EDIT_PURCHASE,
            arguments = listOf(navArgument(Routes.ARG_PURCHASE_ID) { type = NavType.LongType }),
        ) {
            PurchaseFormScreen(
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    navController.navigate(Routes.purchase(id)) {
                        popUpTo(Routes.HOME)
                    }
                },
                onOpenPurchase = openPurchase,
                onOpenPro = openPro,
            )
        }

        composable(
            route = Routes.PURCHASE_DETAILS,
            arguments = listOf(navArgument(Routes.ARG_PURCHASE_ID) { type = NavType.LongType }),
        ) {
            PurchaseDetailsScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.editPurchase(id)) },
                onOpenClaim = { id -> navController.navigate(Routes.claim(id)) },
                onStartClaim = onStartClaim,
                onOpenWarranty = { id -> navController.navigate(Routes.warranty(id)) },
                onAddReceipt = { id -> navController.navigate(Routes.addPurchase(id)) },
            )
        }

        composable(
            route = Routes.CLAIM_DETAILS,
            arguments = listOf(navArgument(Routes.ARG_CLAIM_ID) { type = NavType.LongType }),
        ) {
            ClaimDetailsScreen(
                onBack = { navController.popBackStack() },
                onOpenPurchase = openPurchase,
            )
        }

        composable(
            route = Routes.WARRANTY_DETAILS,
            arguments = listOf(navArgument(Routes.ARG_WARRANTY_ID) { type = NavType.LongType }),
        ) {
            WarrantyDetailsScreen(
                onBack = { navController.popBackStack() },
                onOpenPurchase = openPurchase,
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
                onOpenPro = openPro,
            )
        }

        composable(Routes.BACKUP) {
            BackupScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.PRO) {
            ProScreen(onBack = { navController.popBackStack() })
        }
    }
}
