package com.azanahmed.cadreprep

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.entity.AiOutputReportEntity
import com.azanahmed.cadreprep.core.database.entity.AiSavedArtifactEntity
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.firebase.FirestoreErrorHandler
import com.azanahmed.cadreprep.core.firebase.OperationType
import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiOutputReportStatus
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.MergeChoice
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.VerificationSource
import com.azanahmed.cadreprep.feature.account.data.AuthenticatedGoogleUser
import com.azanahmed.cadreprep.feature.account.data.GoogleSignInAttemptResult
import com.azanahmed.cadreprep.feature.account.data.SignInFlowOutcome
import com.azanahmed.cadreprep.feature.ai.data.AiOutputReportRemoteOutcome
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportInput
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportSubmissionResult
import com.azanahmed.cadreprep.feature.packs.data.OkHttpPackDownloader
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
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
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8SecurityAndPrivacyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val createdContainers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        createdContainers.forEach { it.close() }
        createdContainers.clear()
    }

    private fun createContainer(clock: FakeAppClock = FakeAppClock(1_760_800_000_000L)): TestAppContainer {
        val dir = tempFolder.newFolder()
        return TestAppContainer(
            prefsFile = File(dir, "prefs_sec8.preferences_pb"),
            dbFile = File(dir, "cadreprep_sec8.db"),
            isDebugContentAllowed = true,
            clock = clock,
        ).also { container ->
            createdContainers += container
            runBlocking {
                container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
                container.seedImporter.ensureSeeded()
            }
        }
    }

    @Test
    fun `firestore error handler logs only non-PII auth metadata`() {
        ShadowLog.clear()
        val exception = FirebaseFirestoreException(
            "Permission denied at rule evaluation",
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
        )

        val classification = FirestoreErrorHandler.handleFirestoreError(
            exception = exception,
            operationType = OperationType.WRITE,
            path = "users/test_user/bookmarks/q1",
            auth = null,
        )

        assertTrue(classification.isPermanent)
        assertFalse(classification.isRetryable)
        val logs = ShadowLog.getLogsForTag("FirestoreError")
        assertTrue("Expected FirestoreError log entry", logs.isNotEmpty())
        val loggedMessage = logs.joinToString("\n") { it.msg }
        assertTrue(loggedMessage.contains("isSignedIn"))
        assertFalse("Must never log email field", loggedMessage.contains("\"email\""))
        assertFalse("Must never log userId field", loggedMessage.contains("\"userId\""))
        assertFalse("Must never log emailVerified field", loggedMessage.contains("\"emailVerified\""))
    }

    @Test
    fun `okHttpPackDownloader rejects path traversal bad versions non-https and invalid digests`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val downloader = OkHttpPackDownloader(
            context = context,
            okHttpClient = OkHttpClient(),
            dispatchers = AppDispatchers(io = Dispatchers.Unconfined, default = Dispatchers.Unconfined, main = Dispatchers.Main),
        )
        val validSha = "a".repeat(64)

        assertTrue(
            downloader.downloadPack(
                packId = "../evil_pack",
                version = 1,
                downloadUrl = "https://example.web.app/packs/evil.json.gz",
                expectedSha256 = validSha,
                expectedSizeBytes = 1024L,
                onProgress = {},
            ).isFailure,
        )
        assertTrue(
            downloader.downloadPack(
                packId = "sub/dir_pack",
                version = 1,
                downloadUrl = "https://example.web.app/packs/evil.json.gz",
                expectedSha256 = validSha,
                expectedSizeBytes = 1024L,
                onProgress = {},
            ).isFailure,
        )
        assertTrue(
            downloader.downloadPack(
                packId = "valid_pack",
                version = 0,
                downloadUrl = "https://example.web.app/packs/valid.json.gz",
                expectedSha256 = validSha,
                expectedSizeBytes = 1024L,
                onProgress = {},
            ).isFailure,
        )
        assertTrue(
            downloader.downloadPack(
                packId = "valid_pack",
                version = 1,
                downloadUrl = "http://example.web.app/packs/valid.json.gz",
                expectedSha256 = validSha,
                expectedSizeBytes = 1024L,
                onProgress = {},
            ).isFailure,
        )
        assertTrue(
            downloader.downloadPack(
                packId = "valid_pack",
                version = 1,
                downloadUrl = "https://example.web.app/packs/valid.json.gz",
                expectedSha256 = "not_a_sha256",
                expectedSizeBytes = 1024L,
                onProgress = {},
            ).isFailure,
        )
        assertTrue(
            downloader.downloadPack(
                packId = "valid_pack",
                version = 1,
                downloadUrl = "https://example.web.app/packs/valid.json.gz",
                expectedSha256 = validSha,
                expectedSizeBytes = OkHttpPackDownloader.MAX_COMPRESSED_BYTES + 1L,
                onProgress = {},
            ).isFailure,
        )

        // Outside directory confinement on read & delete
        val outsideFile = File(tempFolder.newFolder(), "secret_outside.json.gz").apply {
            writeText("keep_me")
        }
        val readResult = downloader.readDecompressedPackJson(outsideFile)
        assertTrue(readResult.isFailure)
        assertTrue(readResult.exceptionOrNull() is SecurityException)

        downloader.deleteLocalPackFile(outsideFile.absolutePath)
        assertTrue("deleteLocalPackFile must never delete files outside content_packs dir", outsideFile.exists())
    }

    @Test
    fun `ai output report redacts PII handles offline queueing and persists gateway outcome`() = runBlocking {
        val container = createContainer()
        val piiNote = "Wrong date! Contact student@example.com or 35202-1234567-1 / +92300-1234567"

        // 1. Online Submitted
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
        container.fakeAiOutputReportGateway.nextOutcome = AiOutputReportRemoteOutcome.Sent("Submitted safely.")
        val submitted = container.aiTutorRepository.submitAiOutputReport(
            AiOutputReportInput(
                featureSurface = AiOutputFeatureSurface.QUESTION_TUTOR,
                reason = AiOutputReportReason.INACCURATE_FACT,
                optionalNote = piiNote,
                subjectId = "pak_studies",
                topicId = "const_1973",
                questionId = "q_sample_1",
            ),
        )
        assertTrue(submitted is AiOutputReportSubmissionResult.Submitted)

        val gatewayPayload = container.fakeAiOutputReportGateway.submittedPayloads.single()
        assertFalse(gatewayPayload.sanitizedNote.contains("student@example.com"))
        assertFalse(gatewayPayload.sanitizedNote.contains("35202-1234567-1"))
        assertFalse(gatewayPayload.sanitizedNote.contains("+92300-1234567"))
        assertTrue(gatewayPayload.sanitizedNote.contains("[redacted-email]"))
        assertTrue(gatewayPayload.sanitizedNote.contains("[redacted-id]"))
        assertTrue(gatewayPayload.sanitizedNote.contains("[redacted-phone]"))

        val stored1 = container.database.aiArtifactDao().getOutputReportById(submitted.reportId, OwnerScope.GUEST_OWNER_ID)
        assertNotNull(stored1)
        assertEquals(AiOutputReportStatus.SUBMITTED, stored1!!.reportStatus)
        assertEquals(gatewayPayload.sanitizedNote, stored1.sanitizedNote)

        // 2. Offline Queued
        container.fakeConnectivityMonitor.setConnectivity(online = false, wifi = false)
        val offline = container.aiTutorRepository.submitAiOutputReport(
            AiOutputReportInput(
                featureSurface = AiOutputFeatureSurface.STUDY_MATERIAL,
                reason = AiOutputReportReason.OUTDATED_INFO,
                optionalNote = "Check 03001234567",
            ),
        )
        assertTrue(offline is AiOutputReportSubmissionResult.SavedOffline)
        assertEquals(1, container.fakeAiOutputReportGateway.submittedPayloads.size)
        val stored2 = container.database.aiArtifactDao().getOutputReportById(offline.reportId, OwnerScope.GUEST_OWNER_ID)!!
        assertEquals(AiOutputReportStatus.QUEUED_OFFLINE, stored2.reportStatus)
        assertTrue(stored2.sanitizedNote.contains("[redacted-phone]"))

        // 3. Gateway Failure
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
        container.fakeAiOutputReportGateway.nextOutcome =
            AiOutputReportRemoteOutcome.Failed("Remote endpoint unreachable; saved locally.")
        val failed = container.aiTutorRepository.submitAiOutputReport(
            AiOutputReportInput(
                featureSurface = AiOutputFeatureSurface.STUDY_PLAN,
                reason = AiOutputReportReason.OTHER,
                optionalNote = "Plan steps truncated.",
            ),
        )
        assertTrue(failed is AiOutputReportSubmissionResult.Failed)
        val stored3 = container.database.aiArtifactDao().getOutputReportById(failed.reportId, OwnerScope.GUEST_OWNER_ID)!!
        assertEquals(AiOutputReportStatus.FAILED, stored3.reportStatus)
    }

    @Test
    fun `account deletion erases cloud and local user data across all entities while isolating guest records`() = runBlocking {
        val clock = FakeAppClock(1_760_900_000_000L)
        val container = createContainer(clock = clock)
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Seed guest artifact & guest AI report first (separate owner)
        container.database.aiArtifactDao().upsertOutputReport(
            AiOutputReportEntity(
                reportId = "guest_rep_keep",
                ownerId = OwnerScope.GUEST_OWNER_ID,
                featureSurface = AiOutputFeatureSurface.QUESTION_TUTOR,
                reason = AiOutputReportReason.OTHER,
                sanitizedNote = "Guest note stays intact",
                subjectId = "pak_studies",
                topicId = "const_1973",
                questionId = "q_1",
                modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                promptVersion = AiPolicyConstants.PROMPT_VERSION,
                reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                createdAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs(),
            ),
        )

        val googleUser = AuthenticatedGoogleUser(
            uid = "uid_delete_phase8",
            displayName = "Delete Tester",
            email = "deletetester@example.com",
            photoUrl = null,
        )
        container.fakeGoogleAuthGateway.nextSignInResult = GoogleSignInAttemptResult.Success(googleUser)
        val signInOutcome = container.accountRepository.beginGoogleSignIn(context)
        if (signInOutcome is SignInFlowOutcome.MergeConsentRequired) {
            container.accountRepository.resolvePendingGuestMerge(MergeChoice.SIGN_IN_FRESH_NO_MERGE, context)
        }
        val userOwner = OwnerScope.forFirebaseUid(googleUser.uid)
        assertEquals(userOwner, container.activeOwnerProvider.currentOwnerId())

        // Seed signed-in data across Phase 4/5/6/7/8 entities
        val qId = container.questionRepository.getMatchingQuestionIds(
            subjectIds = setOf("pak_studies"),
            topicId = null,
            difficulty = null,
            examId = null,
            attemptFilter = AttemptFilter.ALL,
        ).first()
        val q = container.questionRepository.getQuestionById(qId)!!
        container.bookmarkRepository.toggleBookmark(q.questionId)
        container.recordQuestionAttemptUseCase(
            QuestionAttemptInput(
                sourceType = AttemptSourceType.PRACTICE,
                sourceId = "del_sess_1",
                question = q,
                selectedOptionId = q.correctOptionId,
                answeringDurationMs = 1_500L,
                answeredAtEpochMs = clock.nowEpochMs(),
                isMistakeRevision = false,
            ),
        )
        container.database.aiArtifactDao().upsertArtifact(
            AiSavedArtifactEntity(
                artifactId = "del_plan_1",
                ownerId = userOwner,
                artifactType = AiArtifactType.STUDY_PLAN,
                title = "To Delete",
                subjectId = q.subjectId,
                topicId = q.topicId,
                contentJson = "{}",
                summaryText = "Summary",
                modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                promptVersion = AiPolicyConstants.PROMPT_VERSION,
                createdAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs(),
            ),
        )
        container.database.aiArtifactDao().upsertOutputReport(
            AiOutputReportEntity(
                reportId = "del_rep_1",
                ownerId = userOwner,
                featureSurface = AiOutputFeatureSurface.STUDY_MATERIAL,
                reason = AiOutputReportReason.INACCURATE_FACT,
                sanitizedNote = "Wrong article",
                subjectId = q.subjectId,
                topicId = q.topicId,
                questionId = null,
                modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                promptVersion = AiPolicyConstants.PROMPT_VERSION,
                reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                createdAtEpochMs = clock.nowEpochMs(),
                updatedAtEpochMs = clock.nowEpochMs(),
            ),
        )
        container.database.entitlementDao().upsertEntitlements(
            listOf(
                EntitlementCacheEntity(
                    ownerId = userOwner,
                    entitlementId = "supporter_pass",
                    productId = "cadreprep_supporter_monthly",
                    tier = EntitlementTier.SUPPORTER,
                    status = EntitlementStatus.ACTIVE,
                    verificationSource = VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED,
                    expiresAtEpochMs = clock.nowEpochMs() + 10_000L,
                    graceUntilEpochMs = null,
                    lastVerifiedAtEpochMs = clock.nowEpochMs(),
                    isVerifiedServerRecord = true,
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            ),
        )

        val deleteResult = container.accountRepository.deleteActiveAccount(context)
        assertTrue(deleteResult.isSuccess)
        assertEquals(1, container.fakeRemoteSyncGateway.deleteUserCloudDataCallCount)
        assertEquals(1, container.fakeGoogleAuthGateway.deleteCallCount)
        assertFalse(container.fakeRemoteSyncGateway.bucketsByUid.containsKey(googleUser.uid))
        assertEquals(OwnerScope.GUEST_OWNER_ID, container.activeOwnerProvider.currentOwnerId())

        // Signed-in data completely erased
        assertEquals(0, container.database.ownerDataDao().countBookmarks(userOwner))
        assertEquals(0, container.database.aiArtifactDao().countOutputReportsForOwner(userOwner))
        assertEquals(0, container.database.aiArtifactDao().observeArtifacts(userOwner, AiArtifactType.STUDY_PLAN).first().size)
        assertEquals(0, container.database.entitlementDao().getEntitlementsForOwner(userOwner).size)

        // Guest note isolated & preserved
        assertEquals(1, container.database.aiArtifactDao().countOutputReportsForOwner(OwnerScope.GUEST_OWNER_ID))
    }
}
