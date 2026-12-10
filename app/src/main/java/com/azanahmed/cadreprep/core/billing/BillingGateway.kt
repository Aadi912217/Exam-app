package com.azanahmed.cadreprep.core.billing

import android.app.Activity
import com.azanahmed.cadreprep.core.model.BillingConnectionState
import com.azanahmed.cadreprep.core.model.BillingProductUi
import com.azanahmed.cadreprep.core.model.EntitlementTier
import kotlinx.coroutines.flow.StateFlow

data class BillingGatewayState(
    val billingFeatureEnabled: Boolean = false,
    val connectionState: BillingConnectionState = BillingConnectionState.DISABLED_PHASE_7B,
    val products: List<BillingProductUi> = DEFAULT_PREVIEW_CATALOG,
    val lastMessage: String? = null,
) {
    companion object {
        // Phase 7B preview SKU definitions (NO invented PKR amounts or live purchase tokens)
        val DEFAULT_PREVIEW_CATALOG: List<BillingProductUi> = listOf(
            BillingProductUi(
                productId = "cadreprep_supporter_monthly",
                title = "Supporter Monthly (Planned)",
                description = "Optional future supporter pass with an ad-free workspace. All core offline preparation stays free.",
                tier = EntitlementTier.SUPPORTER,
                priceLabel = "Configured in Play Console when activated",
                isSubscription = true,
                isPurchaseEnabled = false,
            ),
            BillingProductUi(
                productId = "cadreprep_supporter_quarterly",
                title = "Supporter Quarterly (Planned)",
                description = "Optional 3-month supporter pass aligned with exam prep cycles.",
                tier = EntitlementTier.SUPPORTER,
                priceLabel = "Configured in Play Console when activated",
                isSubscription = true,
                isPurchaseEnabled = false,
            ),
        )
    }
}

interface BillingGateway {
    val isBillingEnabled: Boolean
    val state: StateFlow<BillingGatewayState>

    suspend fun initializeAndRefreshCatalog()

    suspend fun launchPurchaseFlow(
        activity: Activity,
        productId: String,
    ): Result<Unit>

    suspend fun queryPendingPurchases(): Result<Unit>
}
