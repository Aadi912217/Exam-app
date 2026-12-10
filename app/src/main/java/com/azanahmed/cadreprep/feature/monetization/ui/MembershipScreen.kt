package com.azanahmed.cadreprep.feature.monetization.ui

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.feature.monetization.presentation.MembershipViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MembershipScreen(
    viewModel: MembershipViewModel,
    onNavigateBack: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = CadrePrepThemeTokens.semanticColors
    val context = LocalContext.current
    val activity = context as? Activity

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("membership_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.membership_title),
                subtitle = stringResource(R.string.membership_subtitle),
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.isLoading) {
                LoadingStateView(message = "Checking account entitlements...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("membership_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    uiState.statusMessage?.let { msg ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("membership_status_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::dismissMessages) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("membership_error_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::dismissMessages) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    // Active Entitlement Summary Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("membership_status_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (uiState.entitlementSummary.isSupporterActive) {
                                            Icons.Outlined.WorkspacePremium
                                        } else {
                                            Icons.Outlined.VerifiedUser
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (uiState.entitlementSummary.activeTier == EntitlementTier.SUPPORTER) {
                                                "Supporter Tier (${uiState.entitlementSummary.status.name})"
                                            } else {
                                                "Free Core Plan Active"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Account scope: ${uiState.accountProfile.displayLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (uiState.entitlementSummary.status == EntitlementStatus.GRACE_PERIOD &&
                                    uiState.entitlementSummary.offlineGraceActiveUntilEpochMs != null
                                ) {
                                    Text(
                                        text = "Offline grace active until ${formatEpochDate(uiState.entitlementSummary.offlineGraceActiveUntilEpochMs!!)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.warning,
                                    )
                                }

                                if (uiState.entitlementSummary.hasExpiredOrRevokedNotice) {
                                    Text(
                                        text = "A previous pass has expired or changed. Your study history, analytics, practice sets, and mock tools remain unlocked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                if (uiState.accountProfile.isGuest) {
                                    OutlinedButton(
                                        onClick = onOpenAccount,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("membership_open_account_button"),
                                    ) {
                                        Text("Open Account Settings (Optional Google Sign-In)")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = viewModel::refreshEntitlements,
                                        enabled = !uiState.isRefreshing,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("membership_refresh_button"),
                                    ) {
                                        if (uiState.isRefreshing) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.padding(end = 8.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.padding(end = 8.dp),
                                            )
                                        }
                                        Text("Verify Server Entitlements")
                                    }
                                }
                            }
                        }
                    }

                    // Permanent Free Core Guarantee Card
                    item {
                        SectionHeader(
                            title = "Always Free & Offline-First",
                            subtitle = "No core study feature is paywalled",
                        )
                    }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("membership_free_guarantee_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, semantic.success),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FreeFeatureBullet("Full Examination Directory (FPSC, PPSC, NTS, ETEA, KPPSC, GB)")
                                FreeFeatureBullet("Offline Practice Engine, Mistakes & Revision, and Daily Challenge")
                                FreeFeatureBullet("Timed Mock Examinations with BigDecimal scoring & review")
                                FreeFeatureBullet("Performance Analytics, Streak Tracking, and existing Free Content Packs")
                                FreeFeatureBullet("Optional AI Study Assistant (controlled by your AI Data Consent settings)")
                            }
                        }
                    }

                    // Phase 7B Preview Product Architecture
                    item {
                        SectionHeader(
                            title = "Future Supporter Options (Preview)",
                            subtitle = "Play Billing architecture ready — checkout inactive until Phase 7C release setup",
                        )
                    }
                    items(
                        items = uiState.billingState.products,
                        key = { it.productId },
                    ) { product ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("membership_product_${product.productId}"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = product.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = product.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Pricing: ${product.priceLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (activity != null) {
                                            viewModel.requestPlanActivation(activity, product.productId)
                                        }
                                    },
                                    enabled = product.isPurchaseEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("membership_buy_${product.productId}"),
                                ) {
                                    Text(
                                        if (product.isPurchaseEnabled) {
                                            "Continue with Google Play"
                                        } else {
                                            "Inactive in Phase 7B Preview"
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Ad & Consent Policy Readiness Card
                    item {
                        SectionHeader(
                            title = "Ad & Privacy Safeguards",
                            subtitle = "Responsible monetization policy guarantees",
                        )
                    }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("membership_ad_policy_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = if (uiState.adsFeatureEnabled) {
                                            "Ad Readiness: Configured (${uiState.consentState.name})"
                                        } else {
                                            "Ads Status: Disabled in Phase 7B (${uiState.consentState.name})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "Zero ads ever appear during Practice questions, timed Mock Exams, Daily Challenge runs, or score result screens.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeFeatureBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircleOutline,
            contentDescription = null,
            tint = CadrePrepThemeTokens.semanticColors.success,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun formatEpochDate(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs))
