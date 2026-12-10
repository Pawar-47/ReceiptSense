package com.receiptsense.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.receiptsense.data.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The product identifiers that must exist in Play Console for this build. */
object ProProducts {
    const val MONTHLY = "receiptsense_pro_monthly"
    const val ANNUAL = "receiptsense_pro_annual"
    const val LIFETIME = "receiptsense_pro_lifetime"

    val subscriptions = listOf(MONTHLY, ANNUAL)
    val all = listOf(MONTHLY, ANNUAL, LIFETIME)
}

data class ProPlan(
    val productId: String,
    val title: String,
    val subtitle: String,
    val price: String,
    val isSubscription: Boolean,
)

sealed interface BillingState {
    data object Loading : BillingState
    data class Ready(val plans: List<ProPlan>, val entitled: Boolean) : BillingState
    data class Unavailable(val message: String) : BillingState
}

/**
 * Wraps Google Play Billing. Nothing here is allowed to block the app: if the Play Store is
 * missing, offline, or has no products published yet, the Pro screen says so plainly and
 * every existing record stays readable.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<BillingState>(BillingState.Loading)
    val state: StateFlow<BillingState> = _state.asStateFlow()

    private var cachedDetails: List<ProductDetails> = emptyList()

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch { handlePurchases(purchases) }
        }
    }

    private var client: BillingClient? = null

    private fun billingClient(): BillingClient =
        client ?: BillingClient.newBuilder(context)
            .setListener(purchasesListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .build()
            .also { client = it }

    fun refresh() {
        _state.value = BillingState.Loading
        // Pro is not open yet, so nothing here may throw: an unavailable Play Store, a
        // device without it, or a missing product is a message rather than a crash.
        runCatching {
            connect {
                scope.launch {
                    val details = runCatching { queryAllProducts() }.getOrDefault(emptyList())
                    cachedDetails = details
                    val restoredEntitlement = runCatching { restoreEntitlement() }.getOrNull()
                    val entitled = restoredEntitlement ?: settingsRepository.current().proEntitled
                    _state.value = if (details.isEmpty()) {
                        BillingState.Unavailable(
                            "Pro is not open yet. Everything you have saved keeps working.",
                        )
                    } else {
                        BillingState.Ready(plansFrom(details), entitled)
                    }
                }
            }
        }.onFailure {
            _state.value = BillingState.Unavailable(
                "Pro is not open yet. Everything you have saved keeps working.",
            )
        }
    }

    fun purchase(activity: Activity, productId: String) {
        val details = cachedDetails.firstOrNull { it.productId == productId }
        if (details == null) {
            _state.value = BillingState.Unavailable(
                "Pro is not open yet, so nothing can be bought. Your records stay as they are.",
            )
            return
        }
        runCatching {
            val builder = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details)
            details.subscriptionOfferDetails?.firstOrNull()?.offerToken?.let { builder.setOfferToken(it) }
            val params = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(builder.build()))
                .build()
            billingClient().launchBillingFlow(activity, params)
        }.onFailure {
            _state.value = BillingState.Unavailable(
                "The Play Store could not open the plan. Nothing was charged.",
            )
        }
    }

    fun restore() {
        runCatching {
            connect {
                scope.launch {
                    val entitled = runCatching { restoreEntitlement() }.getOrNull()
                    val current = _state.value
                    if (entitled != null && current is BillingState.Ready) {
                        _state.value = current.copy(entitled = entitled)
                    }
                }
            }
        }.onFailure {
            _state.value = BillingState.Unavailable(
                "The Play Store could not be reached. Nothing was restored.",
            )
        }
    }

    private fun connect(onReady: () -> Unit) {
        val existing = client
        if (existing != null && existing.isReady) {
            onReady()
            return
        }
        billingClient().startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    onReady()
                } else {
                    _state.value = BillingState.Unavailable(
                        "The Play Store is not available right now, so plans cannot be shown.",
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = BillingState.Unavailable(
                    "The connection to the Play Store was lost. Try again in a moment.",
                )
            }
        })
    }

    private suspend fun queryAllProducts(): List<ProductDetails> = withContext(Dispatchers.IO) {
        val products = ProProducts.all.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(
                    if (id == ProProducts.LIFETIME) {
                        BillingClient.ProductType.INAPP
                    } else {
                        BillingClient.ProductType.SUBS
                    },
                )
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        suspendCancellableCoroutine { continuation ->
            billingClient().queryProductDetailsAsync(params) { result, details ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    continuation.resume(details)
                } else {
                    continuation.resume(emptyList())
                }
            }
        }
    }

    /** Null means Play could not authoritatively answer; retain the last known entitlement. */
    private suspend fun restoreEntitlement(): Boolean? {
        val purchased = queryPurchases(BillingClient.ProductType.SUBS) +
            queryPurchases(BillingClient.ProductType.INAPP)
        val entitled = purchased.any { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any { it in ProProducts.all }
        }
        settingsRepository.setPro(entitled)
        if (entitled) purchased.filter { !it.isAcknowledged }.forEach { acknowledge(it) }
        return entitled
    }

    private suspend fun queryPurchases(type: String): List<Purchase> = withContext(Dispatchers.IO) {
        val params = QueryPurchasesParams.newBuilder().setProductType(type).build()
        suspendCancellableCoroutine { continuation ->
            billingClient().queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    continuation.resume(purchases)
                } else {
                    continuation.resumeWith(Result.failure(IllegalStateException(
                        "Google Play purchase query failed (${result.responseCode}).",
                    )))
                }
            }
        }
    }

    private suspend fun handlePurchases(purchases: List<Purchase>) {
        val entitled = purchases.any { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any { it in ProProducts.all }
        }
        if (entitled) {
            settingsRepository.setPro(true)
            purchases.filter { !it.isAcknowledged }.forEach { acknowledge(it) }
            val current = _state.value
            if (current is BillingState.Ready) {
                _state.value = current.copy(entitled = true)
            }
        }
    }

    private suspend fun acknowledge(purchase: Purchase) {
        withContext(Dispatchers.IO) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient().acknowledgePurchase(params) { }
        }
    }

    private fun plansFrom(details: List<ProductDetails>): List<ProPlan> = details.map { detail ->
        val isSubscription = detail.productType == BillingClient.ProductType.SUBS
        val price = if (isSubscription) {
            detail.subscriptionOfferDetails?.firstOrNull()
                ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        } else {
            detail.oneTimePurchaseOfferDetails?.formattedPrice
        } ?: ""
        when (detail.productId) {
            ProProducts.MONTHLY -> ProPlan(
                productId = detail.productId,
                title = "Monthly",
                subtitle = "Cancel anytime",
                price = price,
                isSubscription = true,
            )
            ProProducts.ANNUAL -> ProPlan(
                productId = detail.productId,
                title = "Annual",
                subtitle = "Best value for a full year",
                price = price,
                isSubscription = true,
            )
            else -> ProPlan(
                productId = detail.productId,
                title = "Lifetime",
                subtitle = "Pay once, keep it forever",
                price = price,
                isSubscription = false,
            )
        }
    }
}
