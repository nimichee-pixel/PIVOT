package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "PlayBillingManager"

sealed interface PlayBillingStatus {
    data object Idle : PlayBillingStatus
    data object Connecting : PlayBillingStatus
    data class Ready(
        val signUpProduct: ProductDetails? = null,
        val monthlyProduct: ProductDetails? = null,
        val productsById: Map<String, ProductDetails> = emptyMap(),
        val infoMessage: String = ""
    ) : PlayBillingStatus
    data class Error(val message: String) : PlayBillingStatus
}

data class VerifiedPlayPurchase(
    val productIds: List<String>,
    val purchaseToken: String,
    val orderId: String
)

class PlayBillingManager(
    context: Context,
    private val onPurchaseVerified: (VerifiedPlayPurchase) -> Unit
) : PurchasesUpdatedListener {

    private val _status = MutableStateFlow<PlayBillingStatus>(PlayBillingStatus.Idle)
    val status: StateFlow<PlayBillingStatus> = _status.asStateFlow()

    private val appContext = context.applicationContext
    private var signUpProductId: String = "fliptrack_contractor_signup_fee"
    private var monthlyProductId: String = "fliptrack_contractor_monthly"
    private var inAppSkus: List<String> = listOf(signUpProductId, "fliptrack_managed_retainer")
    private var subsSkus: List<String> = listOf(
        monthlyProductId,
        "fliptrack_investor_starter_monthly",
        "fliptrack_partner_copilot_monthly"
    )
    private val cachedProducts = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun connectAndQuery(
        signUpSku: String,
        monthlySku: String,
        extraInAppSkus: List<String> = emptyList(),
        extraSubsSkus: List<String> = emptyList()
    ) {
        signUpProductId = signUpSku.ifBlank { "fliptrack_contractor_signup_fee" }
        monthlyProductId = monthlySku.ifBlank { "fliptrack_contractor_monthly" }
        inAppSkus = (listOf(signUpProductId) + extraInAppSkus)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        subsSkus = (listOf(monthlyProductId) + extraSubsSkus)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (billingClient.isReady) {
            queryCatalogProducts()
            return
        }
        _status.value = PlayBillingStatus.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryCatalogProducts()
                } else {
                    Log.w(TAG, "Billing setup unavailable: ${result.debugMessage}")
                    _status.value = PlayBillingStatus.Error(
                        "Google Play Billing unavailable on this device (${result.debugMessage.ifBlank { "code ${result.responseCode}" }})."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "Billing service disconnected")
            }
        })
    }

    private fun queryCatalogProducts() {
        val inAppProducts = inAppSkus.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val subsProducts = subsSkus.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }

        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(inAppProducts)
            .build()
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(subsProducts)
            .build()

        billingClient.queryProductDetailsAsync(inAppParams) { inAppRes, inAppList ->
            if (inAppRes.responseCode == BillingClient.BillingResponseCode.OK) {
                inAppList.forEach { cachedProducts[it.productId] = it }
            }
            billingClient.queryProductDetailsAsync(subsParams) { subsRes, subsList ->
                if (subsRes.responseCode == BillingClient.BillingResponseCode.OK) {
                    subsList.forEach { cachedProducts[it.productId] = it }
                }
                val signUp = cachedProducts[signUpProductId]
                val monthly = cachedProducts[monthlyProductId]
                val msg = if (cachedProducts.isEmpty()) {
                    "Play Billing ready; configure SKUs in Play Console (${(inAppSkus + subsSkus).joinToString(", ")}) to enable live checkout."
                } else {
                    "Google Play Billing connected (${cachedProducts.size} SKU(s) active)."
                }
                _status.value = PlayBillingStatus.Ready(
                    signUpProduct = signUp,
                    monthlyProduct = monthly,
                    productsById = cachedProducts.toMap(),
                    infoMessage = msg
                )
            }
        }
    }

    fun launchPurchase(activity: Activity, productId: String): Result<Unit> {
        if (!billingClient.isReady) {
            return Result.failure(IllegalStateException("Google Play Billing is not connected on this device."))
        }
        val details = cachedProducts[productId]
            ?: return Result.failure(
                IllegalStateException(
                    "Product '$productId' is not configured in Play Console for this build."
                )
            )

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (details.productType == BillingClient.ProductType.SUBS) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                ?: return Result.failure(IllegalStateException("No subscription offer available for $productId"))
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        return if (launchResult.responseCode == BillingClient.BillingResponseCode.OK) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Play Billing error: ${launchResult.debugMessage}"))
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.forEach { purchase ->
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    acknowledgeIfNeeded(purchase)
                    onPurchaseVerified(
                        VerifiedPlayPurchase(
                            productIds = purchase.products,
                            purchaseToken = purchase.purchaseToken,
                            orderId = purchase.orderId.orEmpty()
                        )
                    )
                }
            }
        } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            _status.value = PlayBillingStatus.Error("Billing response: ${result.debugMessage}")
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { res ->
            if (res.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "Failed to acknowledge purchase: ${res.debugMessage}")
            }
        }
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
