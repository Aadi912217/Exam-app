package com.azanahmed.cadreprep

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.database.seed.CatalogSeedPackDto
import com.azanahmed.cadreprep.core.database.seed.QuestionOptionSeedDto
import com.azanahmed.cadreprep.core.database.seed.QuestionSeedDto
import com.azanahmed.cadreprep.core.database.seed.QuestionSeedPackDto
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.core.sync.SyncBookmarkPayload
import com.azanahmed.cadreprep.core.sync.SyncPreferencePayload
import com.azanahmed.cadreprep.feature.account.data.AuthenticatedGoogleUser
import com.azanahmed.cadreprep.feature.account.data.GoogleSignInAttemptResult
import com.azanahmed.cadreprep.feature.packs.domain.ContentPackCompiler
import com.azanahmed.cadreprep.feature.packs.domain.PackCatalogEntryDto
import com.azanahmed.cadreprep.feature.packs.domain.PackCatalogManifestDto
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CadrePrepPhase5RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val createdContainers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        createdContainers.forEach { it.close() }
        createdContainers.clear()
    }

    private fun createContainer(
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(),
    ): TestAppContainer {
        val dir = tempFolder.newFolder()
        return TestAppContainer(
            prefsFile = File(dir, "prefs_p5.preferences_pb"),
            dbFile = File(dir, "cadreprep_p5.db"),
            isDebugContentAllowed = isDebug,
            clock = clock,
        ).also { container ->
            createdContainers += container
            runBlocking {
                container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
                container.preferencesRepository.updateThemeMode(ThemeMode.LIGHT)
                container.seedImporter.ensureSeeded()
            }
        }
    }

    private suspend fun insertProductionQuestion(
        container: TestAppContainer,
        questionId: String,
        statement: String,
        packId: String = "prod_core_pack",
    ) {
        val now = container.clock.nowEpochMs()
        container.database.questionDao().upsertQuestionPackBatch(
            questions = listOf(
                QuestionEntity(
                    questionId = questionId,
                    statement = statement,
                    correctOptionId = "a",
                    explanation = "Verified authoritative explanation for $questionId.",
                    distractorExplanation = "Other choices are incorrect.",
                    subjectId = "pak_studies",
                    topicId = "pak_constitutional_history",
                    difficulty = Difficulty.MEDIUM,
                    language = "en",
                    sourceReference = "Constitution of Pakistan 1973",
                    sourceTitle = "Official Constitution Text",
                    sourceLocation = "Article 1",
                    verificationStatus = VerificationStatus.VERIFIED,
                    publicationStatus = PublicationStatus.PUBLISHED,
                    contentVersion = 1,
                    createdAtEpochMs = now,
                    lastVerifiedAtEpochMs = now,
                    effectiveDateEpochMs = null,
                    publishedAtEpochMs = null,
                    reviewDueAtEpochMs = null,
                    packId = packId,
                    normalizedStemHash = SeedImporter.normalizedStemSha256(statement),
                ),
            ),
            options = listOf(
                QuestionOptionEntity(questionId, "a", "A", "Option A", 0),
                QuestionOptionEntity(questionId, "b", "B", "Option B", 1),
                QuestionOptionEntity(questionId, "c", "C", "Option C", 2),
                QuestionOptionEntity(questionId, "d", "D", "Option D", 3),
            ),
            examLinks = emptyList(),
        )
    }

    @Test
    fun `guest sign in with merge migrates production data excludes dev samples and syncs to cloud`() {
        val clock = FakeAppClock(1_760_100_000_000L)
        val container = createContainer(isDebug = true, clock = clock)

        runBlocking {
            insertProductionQuestion(
                container = container,
                questionId = "prod_q_const_1",
                statement = "When was the 1973 Constitution of Pakistan enforced?",
            )
            val prodQ = container.questionRepository.getQuestionById("prod_q_const_1")!!
            val devQ = container.questionRepository.getQuestionById("dev_pak_001")!!

            // Guest records 1 production attempt + bookmark AND 1 dev sample attempt + bookmark
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "guest_prod_sess",
                    question = prodQ,
                    selectedOptionId = "a",
                    answeringDurationMs = 4_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
            container.bookmarkRepository.toggleBookmark(prodQ.questionId)

            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "guest_dev_sess",
                    question = devQ,
                    selectedOptionId = devQ.correctOptionId,
                    answeringDurationMs = 3_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
            container.bookmarkRepository.toggleBookmark(devQ.questionId)
        }

        container.fakeGoogleAuthGateway.nextSignInResult = GoogleSignInAttemptResult.Success(
            AuthenticatedGoogleUser(
                uid = "alice_uid_01",
                displayName = "Alice Candidate",
                email = "alice@example.com",
                photoUrl = null,
            ),
        )

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_workspace_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Account screen from Home workspace card
        composeTestRule.onNodeWithTag("home_workspace_card").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("account_google_signin_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("guest_merge_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Confirm guest-to-Google merge
        composeTestRule.onNodeWithTag("merge_confirm_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Alice Candidate").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            val aliceOwnerId = OwnerScope.forFirebaseUid("alice_uid_01")
            assertEquals(aliceOwnerId, container.activeOwnerProvider.currentOwnerId())

            // Both local records migrated to Alice, and guest_local is clean
            assertNotNull(container.database.progressDao().getUserProgress("prod_q_const_1", aliceOwnerId))
            assertNotNull(container.database.progressDao().getUserProgress("dev_pak_001", aliceOwnerId))
            assertNull(container.database.progressDao().getUserProgress("prod_q_const_1", OwnerScope.GUEST_OWNER_ID))

            // Remote bucket must contain ONLY production data, NEVER dev_pak_001
            val bucket = container.fakeRemoteSyncGateway.bucket("alice_uid_01")
            assertTrue(bucket.attemptEvents.values.any { it.questionId == "prod_q_const_1" })
            assertFalse(bucket.attemptEvents.values.any { it.questionId == "dev_pak_001" })
            assertTrue(bucket.bookmarks.containsKey("prod_q_const_1"))
            assertFalse(bucket.bookmarks.containsKey("dev_pak_001"))

            // Sync queue drained cleanly
            assertEquals(0, container.database.syncDao().observePendingCount(aliceOwnerId).first())
        }
    }

    @Test
    fun `sign in fresh isolates workspaces and offline sync queue reconciles when online`() {
        val clock = FakeAppClock(1_760_200_000_000L)
        val container = createContainer(isDebug = false, clock = clock)
        val aliceUid = "alice_fresh_uid"
        val aliceOwnerId = OwnerScope.forFirebaseUid(aliceUid)

        runBlocking {
            insertProductionQuestion(
                container = container,
                questionId = "prod_q_fresh_1",
                statement = "Who was the first Prime Minister of Pakistan?",
            )
            insertProductionQuestion(
                container = container,
                questionId = "prod_q_remote_2",
                statement = "Which river is the longest in Pakistan?",
            )
            val q1 = container.questionRepository.getQuestionById("prod_q_fresh_1")!!
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "guest_only_sess",
                    question = q1,
                    selectedOptionId = "a",
                    answeringDurationMs = 2_500L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
        }

        // Seed remote data in Alice's cloud bucket before she signs in
        container.fakeRemoteSyncGateway.bucket(aliceUid).apply {
            preferences = SyncPreferencePayload(
                onboardingCompleted = true,
                selectedExamIds = listOf("fpsc", "ppsc"),
                dailyQuestionTarget = 30,
                wifiOnlyDownloads = false,
                cloudSyncEnabled = true,
                updatedAtEpochMs = clock.nowEpochMs() + 1_000L,
            )
            bookmarks["prod_q_remote_2"] = SyncBookmarkPayload(
                questionId = "prod_q_remote_2",
                createdAtEpochMs = clock.nowEpochMs(),
                isDeleted = false,
                updatedAtEpochMs = clock.nowEpochMs() + 1_000L,
            )
        }

        container.fakeGoogleAuthGateway.nextSignInResult = GoogleSignInAttemptResult.Success(
            AuthenticatedGoogleUser(
                uid = aliceUid,
                displayName = "Alice Fresh",
                email = "alice.fresh@example.com",
                photoUrl = null,
            ),
        )

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_workspace_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_workspace_card").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("account_google_signin_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("guest_merge_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Choose Start Fresh (no merge)
        composeTestRule.onNodeWithTag("merge_fresh_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Alice Fresh").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            // Guest progress remained intact in guest_local; Alice pulled remote bookmark & preferences
            assertNotNull(container.database.progressDao().getUserProgress("prod_q_fresh_1", OwnerScope.GUEST_OWNER_ID))
            assertNull(container.database.progressDao().getUserProgress("prod_q_fresh_1", aliceOwnerId))
            assertTrue(container.database.interactionDao().isBookmarked("prod_q_remote_2", aliceOwnerId))
            val alicePrefs = container.preferencesRepository.userPreferences.first()
            assertEquals(30, alicePrefs.dailyQuestionTarget)

            // Go offline, record verified attempt + bookmark -> queued in pending_sync_ops
            container.fakeConnectivityMonitor.setConnectivity(online = false, wifi = false)
            clock.advanceBy(5_000L)
            val q2 = container.questionRepository.getQuestionById("prod_q_remote_2")!!
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "alice_offline_sess",
                    question = q2,
                    selectedOptionId = "a",
                    answeringDurationMs = 3_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
            val pending = container.database.syncDao().getDueOps(aliceOwnerId, Long.MAX_VALUE)
            assertTrue(pending.any { it.entityType == SyncEntityType.ATTEMPT_EVENT && it.status == SyncOpStatus.PENDING })

            // Back online -> sync drains queue to remote bucket
            container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
            val syncResult = container.syncRepository.syncActiveAccount()
            assertTrue(syncResult.isSuccess)
            assertTrue(container.fakeRemoteSyncGateway.bucket(aliceUid).attemptEvents.values.any { it.questionId == "prod_q_remote_2" })
            assertEquals(0, container.database.syncDao().observePendingCount(aliceOwnerId).first())
        }

        // Sign out returns to guest_local with original guest record still intact
        composeTestRule.onNodeWithTag("account_signout_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking {
            assertEquals(OwnerScope.GUEST_OWNER_ID, container.activeOwnerProvider.currentOwnerId())
            assertNotNull(container.database.progressDao().getUserProgress("prod_q_fresh_1", OwnerScope.GUEST_OWNER_ID))
        }
    }

    @Test
    fun `content pack compilation wifi enforcement install and safe removal preserving history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clock = FakeAppClock(1_760_300_000_000L)
        val container = createContainer(isDebug = false, clock = clock)

        val jsonCodec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val catalogJsonText = context.assets.open(SeedImporter.CATALOG_SEED_ASSET).bufferedReader().use { it.readText() }
        val catalogDto = jsonCodec.decodeFromString<CatalogSeedPackDto>(catalogJsonText)

        val verifiedProdQuestion = QuestionSeedDto(
            questionId = "pack_q_pak_101",
            statement = "In which year was the Lahore Resolution adopted?",
            options = listOf(
                QuestionOptionSeedDto("a", "A", "1940", 0),
                QuestionOptionSeedDto("b", "B", "1947", 1),
                QuestionOptionSeedDto("c", "C", "1930", 2),
                QuestionOptionSeedDto("d", "D", "1956", 3),
            ),
            correctOptionId = "a",
            explanation = "The Lahore Resolution was passed on 23 March 1940.",
            distractorExplanation = "1947 is independence; 1930 is Allahabad Address; 1956 is first Constitution.",
            subjectId = "pak_studies",
            topicId = "pak_freedom_movement",
            difficulty = "EASY",
            sourceReference = "Pakistan Movement Historical Archive",
            sourceTitle = "Official Historical Record",
            verificationStatus = "VERIFIED",
            publicationStatus = "PUBLISHED",
            contentVersion = 1,
            createdAtEpochMs = clock.nowEpochMs(),
            lastVerifiedAtEpochMs = clock.nowEpochMs(),
        )

        // Compiler rejects DEVELOPMENT_SAMPLE pack tier
        val devPackRejected = runCatching {
            ContentPackCompiler.compileFromSeedPack(
                catalog = catalogDto,
                sourcePack = QuestionSeedPackDto(
                    packId = "bad_dev_pack",
                    seedVersion = 1,
                    packTier = "DEVELOPMENT_SAMPLE",
                    questions = listOf(verifiedProdQuestion),
                ),
                title = "Bad Pack",
                description = "Should fail",
                downloadUrl = "https://cadreprep.web.app/packs/bad_dev_pack_v1.json.gz",
                generatedAtEpochMs = clock.nowEpochMs(),
            )
        }
        assertTrue(devPackRejected.isFailure)

        // Compile production verified pack
        val packUrl = "https://cadreprep.web.app/packs/pak_freedom_v1.json.gz"
        val compiled = ContentPackCompiler.compileFromSeedPack(
            catalog = catalogDto,
            sourcePack = QuestionSeedPackDto(
                packId = "pak_freedom_pack",
                seedVersion = 1,
                packTier = "PRODUCTION",
                questions = listOf(verifiedProdQuestion),
            ),
            title = "Pakistan Freedom Movement Pack",
            description = "Verified constitutional & historical MCQs.",
            downloadUrl = packUrl,
            generatedAtEpochMs = clock.nowEpochMs(),
        )
        assertEquals(1, compiled.acceptedQuestionCount)

        val compiledJson = jsonCodec
            .encodeToString(com.azanahmed.cadreprep.feature.packs.domain.CompiledContentPackDto.serializer(), compiled.compiledPack)
        val (sha, size) = container.fakePackDownloader.registerJsonPack(packUrl, compiledJson)
        assertEquals(compiled.sha256, sha)

        container.fakePackCatalogDataSource.nextManifest = Result.success(
            PackCatalogManifestDto(
                schemaVersion = 1,
                catalogVersion = 2,
                generatedAtEpochMs = clock.nowEpochMs(),
                packs = listOf(
                    PackCatalogEntryDto(
                        packId = "pak_freedom_pack",
                        title = "Pakistan Freedom Movement Pack",
                        description = "Verified constitutional & historical MCQs.",
                        packType = "QUESTIONS",
                        isFree = true,
                        latestVersion = 1,
                        downloadUrl = packUrl,
                        sha256 = sha,
                        sizeBytes = size,
                        questionCount = 1,
                        blueprintCount = 0,
                    ),
                ),
            ),
        )

        // Start on cellular while Wi-Fi Only is true -> must block download cleanly
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = false)

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_open_packs_button"))
        composeTestRule.onNodeWithTag("home_open_packs_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("pack_card_pak_freedom_pack").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("packs_wifi_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_download_button_pak_freedom_pack").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Retry Download").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch to Wi-Fi -> download & install succeeds
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
        composeTestRule.onNodeWithTag("pack_download_button_pak_freedom_pack").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("pack_remove_button_pak_freedom_pack").fetchSemanticsNodes().isNotEmpty()
        }

        // Record attempt on installed pack question -> snapshot & history created
        runBlocking {
            val installedQ = container.questionRepository.getQuestionById("pack_q_pak_101")
            assertNotNull(installedQ)
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "pack_sess_1",
                    question = installedQ!!,
                    selectedOptionId = "a",
                    answeringDurationMs = 2_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
        }

        // Remove pack -> question removed from live bank, but snapshot & historical attempt preserved!
        composeTestRule.onNodeWithTag("pack_remove_button_pak_freedom_pack").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("pack_remove_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("pack_remove_confirm_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Download Offline").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            val packRow = container.database.contentPackDao().getPack("pak_freedom_pack")
            assertEquals(ContentPackInstallState.REMOVED, packRow?.installState)
            // Snapshot and attempt history preserved even though active pack questions were cleaned up
            assertNotNull(container.database.contentPackDao().getSnapshot("pack_q_pak_101", 1))
            assertNotNull(container.database.progressDao().getUserProgress("pack_q_pak_101", OwnerScope.GUEST_OWNER_ID))
            assertEquals(1, container.database.progressDao().getAttemptEventsForOwner(OwnerScope.GUEST_OWNER_ID).size)
        }
    }

    @Test
    fun `account deletion reauthenticates erases remote and local workspace and returns to guest`() {
        val clock = FakeAppClock(1_760_400_000_000L)
        val container = createContainer(isDebug = false, clock = clock)
        val uid = "alice_delete_uid"
        val ownerId = OwnerScope.forFirebaseUid(uid)

        container.fakeGoogleAuthGateway.nextSignInResult = GoogleSignInAttemptResult.Success(
            AuthenticatedGoogleUser(
                uid = uid,
                displayName = "Alice Delete",
                email = "alice.delete@example.com",
                photoUrl = null,
            ),
        )

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_workspace_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_workspace_card").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("account_google_signin_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_delete_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Step 1 delete dialog -> advance to Step 2 -> verify & delete
        composeTestRule.onNodeWithTag("account_delete_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("delete_account_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("delete_account_step1_next_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("delete_account_confirm_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("delete_account_confirm_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            assertEquals(1, container.fakeRemoteSyncGateway.deleteUserCloudDataCallCount)
            assertEquals(1, container.fakeGoogleAuthGateway.deleteCallCount)
            assertEquals(OwnerScope.GUEST_OWNER_ID, container.activeOwnerProvider.currentOwnerId())
            assertNull(container.database.accountDao().getProfile(ownerId))
            assertNull(container.database.accountDao().getPreferences(ownerId))
            assertEquals(0, container.database.syncDao().observePendingCount(ownerId).first())
        }
    }
}
