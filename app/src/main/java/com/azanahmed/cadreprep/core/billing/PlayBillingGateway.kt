package com.azanahmed.cadreprep.core.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.azanahmed.cadreprep.core.model.BillingConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Google Play Billing Library adapter guarded behind [billingFeatureEnabled].
 *
 * In Phase 7B, [billingFeatureEnabled] defaults to false by design:
 * - Zero live Play Billing connections or purchase charges can occur.
 * - No client-side purchase can write or bypass server-verified Firestore entitlements.
 */
class PlayBillingGateway(
    private val appContext: Context,
    private val billingFeatureEnabled: Boolean = false,
) : BillingGateway, PurchasesUpdatedListener {

    private val _state = MutableStateFlow(
        BillingGatewayState(
            billingFeatureEnabled = billingFeatureEnabled,
            connectionState = if (billingFeatureEnabled) {
                BillingConnectionState.DISCONNECTED
            } else {
                BillingConnectionState.DISABLED_PHASE_7B
            },
            products = BillingGatewayState.DEFAULT_PREVIEW_CATALOG,
            lastMessage = if (billingFeatureEnabled) {
                null
            } else {
                "Play Billing is inactive by design in Phase 7B until Play Console SKUs and backend receipt verification are configured."
            },
        ),
    )

    override val isBillingEnabled: Boolean
        get() = billingFeatureEnabled

    override val state: StateFlow<BillingGatewayState> = _state.asStateFlow()

    private var billingClient: BillingClient? = null

    override suspend fun initializeAndRefreshCatalog() {
        if (!billingFeatureEnabled) {
            _state.update {
                it.copy(
                    billingFeatureEnabled = false,
                    connectionState = BillingConnectionState.DISABLED_PHASE_7B,
                    products = BillingGatewayState.DEFAULT_PREVIEW_CATALOG.map { p ->
                        p.copy(isPurchaseEnabled = false)
                    },
                )
            }
            return
        }

        val client = getOrCreateBillingClient()
        if (client.isReady) {
            _state.update { it.copy(connectionState = BillingConnectionState.CONNECTED) }
            return
        }

        _state.update { it.copy(connectionState = BillingConnectionState.CONNECTING) }
        runCatching {
            client.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        val nextState = if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            BillingConnectionState.CONNECTED
                        } else {
                            BillingConnectionState.UNAVAILABLE
                        }
                        _state.update {
                            it.copy(
                                connectionState = nextState,
                                lastMessage = billingResult.debugMessage.takeIf { msg -> msg.isNotBlank() },
                            )
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        _state.update {
                            it.copy(connectionState = BillingConnectionState.DISCONNECTED)
                        }
                    }
                },
            )
        }.onFailure { err ->
            _state.update {
                it.copy(
                    connectionState = BillingConnectionState.UNAVAILABLE,
                    lastMessage = err.message ?: "Google Play Billing unavailable on this device.",
                )
            }
        }
    }

    override suspend fun launchPurchaseFlow(
        activity: Activity,
        productId: String,
    ): Result<Unit> {
        if (!billingFeatureEnabled) {
            return Result.failure(
                IllegalStateException(
                    "Purchases are inactive in Phase 7B. All core study tools and existing offline packs remain free.",
                ),
            )
        }
        return Result.failure(
            IllegalStateException(
                "Server-side Google Play Developer API verification endpoint must be activated in Phase 7C before live purchases are permitted.",
            ),
        )
    }

    override suspend fun queryPendingPurchases(): Result<Unit> {
        if (!billingFeatureEnabled) {
            return Result.success(Unit)
        }
        return Result.success(Unit)
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        if (!billingFeatureEnabled) return
        // Phase 7C will forward purchaseToken + productId to server verification endpoint.
        // Client never grants entitlements directly from local Purchase callbacks.
        _state.update {
            it.copy(
                lastMessage = "Purchase verification requires server confirmation before entitlements activate.",
            )
        }
    }

    private fun getOrCreateBillingClient(): BillingClient {
        billingClient?.let { return it }
        val client = BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .build()
        billingClient = client
        return client
    }
}
