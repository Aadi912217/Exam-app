package com.azanahmed.cadreprep.core.billing

import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.model.BillingConnectionState
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.VerificationSource
import com.azanahmed.cadreprep.core.sync.RemoteEntitlementDto
import com.azanahmed.cadreprep.feature.account.data.AuthenticatedGoogleUser
import com.azanahmed.cadreprep.feature.account.data.GoogleSignInAttemptResult
import com.azanahmed.cadreprep.feature.account.data.SignInFlowOutcome
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BillingAndEntitlementTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `unverified client-forged entitlement records are strictly rejected without locking core study`() {
        val now = 1_760_000_000_000L
        val forgedRecords = listOf(
            EntitlementCacheEntity(
                ownerId = OwnerScope.GUEST_OWNER_ID,
                entitlementId = "forged_supporter",
                productId = "cadreprep_supporter_monthly",
                tier = EntitlementTier.SUPPORTER,
                status = EntitlementStatus.ACTIVE,
                verificationSource = VerificationSource.UNVERIFIED_CLIENT_CLAIM,
                expiresAtEpochMs = now + 86_400_000L,
                graceUntilEpochMs = null,
                lastVerifiedAtEpochMs = now,
                isVerifiedServerRecord = false,
                updatedAtEpochMs = now,
            ),
            EntitlementCacheEntity(
                ownerId = OwnerScope.GUEST_OWNER_ID,
                entitlementId = "forged_flagged_true_wrong_source",
                productId = "cadreprep_supporter_quarterly",
                tier = EntitlementTier.SUPPORTER,
                status = EntitlementStatus.ACTIVE,
                verificationSource = VerificationSource.LOCAL_FREE_BASELINE,
                expiresAtEpochMs = now + 86_400_000L,
                graceUntilEpochMs = null,
                lastVerifiedAtEpochMs = now,
                isVerifiedServerRecord = true,
                updatedAtEpochMs = now,
            ),
        )

        val summary = EntitlementValidator.evaluate(
            ownerId = OwnerScope.GUEST_OWNER_ID,
            records = forgedRecords,
            nowEpochMs = now,
        )

        assertEquals(EntitlementTier.FREE, summary.activeTier)
        assertFalse(summary.isSupporterActive)
        assertFalse(summary.isAdFree)
        assertEquals(2, summary.ignoredUnverifiedCount)
        assertTrue(summary.isCoreStudyUnlocked)
        assertTrue(summary.isAnalyticsUnlocked)
        assertTrue(summary.isDailyChallengeUnlocked)
        assertTrue(summary.isAiTutorUnlocked)
        assertTrue(summary.isHistoryPreserved)
    }

    @Test
    fun `server verified entitlement honors expiry and bounded 7-day offline grace without locking history`() {
        val verifiedAt = 1_760_000_000_000L
        val expiresAt = verifiedAt + 2L * 86_400_000L
        val excessiveRequestedGrace = verifiedAt + 30L * 86_400_000L // Exceeds 7-day cap

        val serverRecord = EntitlementCacheEntity(
            ownerId = "firebase:user_1",
            entitlementId = "supporter_pass",
            productId = "cadreprep_supporter_monthly",
            tier = EntitlementTier.SUPPORTER,
            status = EntitlementStatus.ACTIVE,
            verificationSource = VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED,
            expiresAtEpochMs = expiresAt,
            graceUntilEpochMs = excessiveRequestedGrace,
            lastVerifiedAtEpochMs = verifiedAt,
            isVerifiedServerRecord = true,
            updatedAtEpochMs = verifiedAt,
        )

        // 1. Before expiry -> ACTIVE
        val duringActive = EntitlementValidator.evaluate(
            ownerId = "firebase:user_1",
            records = listOf(serverRecord),
            nowEpochMs = verifiedAt + 86_400_000L,
        )
        assertEquals(EntitlementTier.SUPPORTER, duringActive.activeTier)
        assertEquals(EntitlementStatus.ACTIVE, duringActive.status)
        assertTrue(duringActive.isAdFree)

        // 2. Just after expiry but inside 7-day cap -> GRACE_PERIOD
        val duringGrace = EntitlementValidator.evaluate(
            ownerId = "firebase:user_1",
            records = listOf(serverRecord),
            nowEpochMs = verifiedAt + 5L * 86_400_000L,
        )
        assertEquals(EntitlementTier.SUPPORTER, duringGrace.activeTier)
        assertEquals(EntitlementStatus.GRACE_PERIOD, duringGrace.status)
        assertEquals(verifiedAt + EntitlementValidator.MAX_OFFLINE_GRACE_MS, duringGrace.offlineGraceActiveUntilEpochMs)
        assertTrue(duringGrace.isAdFree)

        // 3. Past bounded 7-day cap (even though raw grace was 30 days) -> reverts cleanly to FREE without locking core tools
        val afterGraceCap = EntitlementValidator.evaluate(
            ownerId = "firebase:user_1",
            records = listOf(serverRecord),
            nowEpochMs = verifiedAt + 8L * 86_400_000L,
        )
        assertEquals(EntitlementTier.FREE, afterGraceCap.activeTier)
        assertFalse(afterGraceCap.isSupporterActive)
        assertFalse(afterGraceCap.isAdFree)
        assertTrue(afterGraceCap.hasExpiredOrRevokedNotice)
        assertTrue(afterGraceCap.isCoreStudyUnlocked)
        assertTrue(afterGraceCap.isAnalyticsUnlocked)
        assertTrue(afterGraceCap.isHistoryPreserved)
    }

    @Test
    fun `PlayBillingGateway defaults to disabled Phase 7B state with zero live charges`() = runBlocking {
        val gateway = PlayBillingGateway(
            appContext = ApplicationProvider.getApplicationContext(),
            billingFeatureEnabled = false,
        )
        assertFalse(gateway.isBillingEnabled)
        gateway.initializeAndRefreshCatalog()

        val state = gateway.state.first()
        assertEquals(BillingConnectionState.DISABLED_PHASE_7B, state.connectionState)
        assertTrue(state.products.isNotEmpty())
        assertTrue(state.products.all { !it.isPurchaseEnabled })
    }

    @Test
    fun `RoomEntitlementRepository syncs server entitlements for signed-in owner and isolates across accounts`() = runBlocking {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = TestAppContainer(
            prefsFile = File(dir, "prefs_ent_sync.preferences_pb"),
            dbFile = File(dir, "cadreprep_ent_sync.db"),
            clock = clock,
        )
        try {
            val aliceUid = "alice_ent_uid"
            container.fakeGoogleAuthGateway.nextSignInResult = GoogleSignInAttemptResult.Success(
                AuthenticatedGoogleUser(
                    uid = aliceUid,
                    displayName = "Alice",
                    email = "alice@example.com",
                    photoUrl = null,
                ),
            )
            container.fakeRemoteSyncGateway.bucket(aliceUid).entitlements["supporter_pass"] = RemoteEntitlementDto(
                entitlementId = "supporter_pass",
                productId = "cadreprep_supporter_quarterly",
                tier = "SUPPORTER",
                status = "ACTIVE",
                verificationSource = VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED.name,
                expiresAtEpochMs = clock.nowEpochMs() + 5_000_000L,
                verifiedAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs(),
            )

            // Sign in as Alice (empty guest data -> signs in directly)
            val signInResult = container.accountRepository.beginGoogleSignIn(ApplicationProvider.getApplicationContext())
            assertTrue(signInResult is SignInFlowOutcome.SignedIn)

            val refreshed = container.entitlementRepository.refreshServerEntitlementsForActiveUser()
            assertTrue(refreshed.isSuccess)
            val aliceSummary = refreshed.getOrNull()
            assertNotNull(aliceSummary)
            assertEquals(EntitlementTier.SUPPORTER, aliceSummary?.activeTier)
            assertTrue(aliceSummary?.isAdFree == true)

            // Sign out back to Guest -> Guest must revert strictly to FREE (no leaked entitlement)
            container.accountRepository.signOut(null)
            val guestSummary = container.entitlementRepository.getActiveEntitlementSnapshot()
            assertEquals(OwnerScope.GUEST_OWNER_ID, guestSummary.ownerId)
            assertEquals(EntitlementTier.FREE, guestSummary.activeTier)
            assertFalse(guestSummary.isAdFree)
        } finally {
            container.close()
        }
    }
}
