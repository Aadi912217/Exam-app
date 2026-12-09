package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintSourceEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CadrePrepPhase3RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val createdContainers = mutableListOf<TestAppContainer>()
    private val createdStores = mutableListOf<ViewModelStore>()

    @After
    fun tearDown() {
        createdStores.forEach { it.clear() }
        createdStores.clear()
        createdContainers.forEach { it.close() }
        createdContainers.clear()
    }

    private fun setManagedContent(container: TestAppContainer) {
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore().also { createdStores += it }
        }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                CadrePrepRoot(appContainer = container)
            }
        }
    }

    private fun createPersistentContainer(
        prefsFile: File,
        dbFile: File,
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(),
    ): TestAppContainer = TestAppContainer(
        prefsFile = prefsFile,
        dbFile = dbFile,
        isDebugContentAllowed = isDebug,
        clock = clock,
    ).also {
        createdContainers += it
        runBlocking {
            it.preferencesRepository.completeOnboarding(setOf("fpsc", "ppsc"), 20)
        }
    }

    private suspend fun insertSyntheticVerifiedQuestions(
        container: TestAppContainer,
        count: Int,
        packId: String = "synthetic_mock_pack",
    ) {
        container.seedImporter.ensureSeeded()
        val subjects = container.database.catalogDao().getActiveSubjects()
        val topicsBySubj = container.database.catalogDao().getAllActiveTopics().groupBy { it.subjectId }
        val questions = mutableListOf<QuestionEntity>()
        val options = mutableListOf<QuestionOptionEntity>()
        repeat(count) { idx ->
            val subject = subjects[idx % subjects.size]
            val topic = topicsBySubj[subject.subjectId]!!.first()
            val qId = "${packId}_q_$idx"
            val stmt = "Mock simulation verified item #$idx covering ${subject.name}?"
            questions += QuestionEntity(
                questionId = qId,
                statement = stmt,
                correctOptionId = "a",
                explanation = "Detailed verified explanation for item #$idx.",
                distractorExplanation = "Why other choices B, C, and D are incorrect for #$idx.",
                subjectId = subject.subjectId,
                topicId = topic.topicId,
                difficulty = Difficulty.entries[idx % 3],
                language = "en",
                sourceReference = "Authoritative Compendium #$idx",
                sourceTitle = "Verified Mock Bank",
                sourceLocation = "Unit ${(idx % 10) + 1}",
                verificationStatus = VerificationStatus.VERIFIED,
                publicationStatus = PublicationStatus.PUBLISHED,
                contentVersion = 1,
                createdAtEpochMs = 1_760_000_000_000L,
                lastVerifiedAtEpochMs = 1_760_000_000_000L,
                effectiveDateEpochMs = null,
                publishedAtEpochMs = null,
                reviewDueAtEpochMs = null,
                packId = packId,
                normalizedStemHash = SeedImporter.normalizedStemSha256(stmt),
            )
            listOf("A", "B", "C", "D").forEachIndexed { oIdx, lbl ->
                options += QuestionOptionEntity(
                    questionId = qId,
                    optionId = lbl.lowercase(),
                    label = lbl,
                    text = "Choice $lbl for item #$idx",
                    orderIndex = oIdx,
                )
            }
        }
        questions.chunked(200).forEach { batch ->
            val ids = batch.map { it.questionId }.toSet()
            container.database.questionDao().upsertQuestionPackBatch(
                questions = batch,
                options = options.filter { it.questionId in ids },
                examLinks = emptyList(),
            )
        }
    }

    @Test
    fun `mock hub honestly marks unverified patterns across all six authorities`() {
        val dir = tempFolder.newFolder()
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs.preferences_pb"),
            dbFile = File(dir, "cadreprep.db"),
            isDebug = true,
        )

        setManagedContent(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_mocks").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("nav_item_mocks").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_hub_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_hub_debug_banner").assertIsDisplayed()

        listOf("fpsc", "ppsc", "nts", "etea", "kppsc", "gb_recruitment").forEach { authId ->
            composeTestRule.onNodeWithTag("mock_hub_list")
                .performScrollToNode(hasTestTag("mock_hub_unverified_notice_$authId"))
            composeTestRule.onNodeWithTag("mock_hub_unverified_notice_$authId").assertIsDisplayed()
        }
    }

    @Test
    fun `release build hides dev sample mocks and shows editorial pending banner`() {
        val dir = tempFolder.newFolder()
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs.preferences_pb"),
            dbFile = File(dir, "cadreprep.db"),
            isDebug = false,
        )

        setManagedContent(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_mocks").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("nav_item_mocks").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_hub_release_empty_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_hub_release_empty_banner").assertIsDisplayed()

        // Release mode with 0 verified questions disables custom simulation creation
        composeTestRule.onNodeWithTag("mock_hub_create_custom_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("mock_hub_list")
            .performScrollToNode(hasTestTag("mock_hub_custom_for_fpsc"))
        composeTestRule.onNodeWithTag("mock_hub_custom_for_fpsc").assertIsNotEnabled()
    }

    @Test
    fun `full 50-question custom mock survives process death restores state and completes review and history`() {
        val dir = tempFolder.newFolder()
        val prefsFile = File(dir, "prefs_proc_death.preferences_pb")
        val dbFile = File(dir, "cadreprep_proc_death.db")
        val clock = FakeAppClock(currentEpochMs = 1_760_000_000_000L, currentElapsedMs = 20_000L, currentBootCount = 1)
        val firstContainer = createPersistentContainer(prefsFile, dbFile, isDebug = true, clock = clock)

        val firstStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
        val relaunchedStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
        var activeContainer by mutableStateOf(firstContainer)
        var activeStoreOwner by mutableStateOf<ViewModelStoreOwner>(firstStoreOwner)
        var showApp by mutableStateOf(true)

        composeTestRule.setContent {
            if (showApp) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides activeStoreOwner) {
                    CadrePrepRoot(appContainer = activeContainer)
                }
            }
        }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_mocks").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to Mocks -> Custom Mock Setup -> 50 Qs, 30m
        composeTestRule.onNodeWithTag("nav_item_mocks").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_hub_create_custom_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_hub_create_custom_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("custom_mock_setup_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("custom_mock_setup_list")
            .performScrollToNode(hasTestTag("custom_mock_count_50"))
        composeTestRule.onNodeWithTag("custom_mock_count_50").performClick()
        composeTestRule.onNodeWithTag("custom_mock_setup_list")
            .performScrollToNode(hasTestTag("custom_mock_continue_button"))
        composeTestRule.onNodeWithTag("custom_mock_continue_button").performClick()

        // Briefing requires checkbox confirmation before start
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_briefing_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_briefing_list")
            .performScrollToNode(hasTestTag("mock_briefing_start_button"))
        composeTestRule.onNodeWithTag("mock_briefing_start_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("mock_briefing_confirm_checkbox").performClick()
        composeTestRule.onNodeWithTag("mock_briefing_start_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("mock_briefing_start_button").performClick()

        // Mock Runner: fullscreen (bottom bar hidden), countdown shown
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_option_a").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_navigation_bar").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("mock_runner_timer_badge").assertIsDisplayed()

        // Answer Q1, Mark Q1, Move to Q2, Answer Q2 then Clear Q2, open Palette & jump to Q15 & Answer Q15
        composeTestRule.onNodeWithTag("mock_runner_option_a").performClick()
        composeTestRule.onNodeWithTag("mock_runner_mark_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("mock_runner_clear_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("mock_runner_next_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Q 2/50").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_option_b").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("mock_runner_clear_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("mock_runner_clear_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("mock_runner_clear_button").assertIsNotEnabled()
                true
            }.getOrDefault(false)
        }

        composeTestRule.onNodeWithTag("mock_runner_palette_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_palette_grid").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_palette_grid")
            .performScrollToNode(hasTestTag("mock_palette_item_15"))
        composeTestRule.onNodeWithTag("mock_palette_item_15").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Q 15/50").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_option_c").performClick()

        // Wait for async answer write & index update
        composeTestRule.waitUntil(5_000) {
            runBlocking {
                val active = firstContainer.mockAttemptRepository.observeActiveInProgressAttempt().first()
                active != null && active.currentQuestionIndex == 14
            }
        }

        // Simulate process death: tear down UI + ViewModels, advance clock by 5 minutes (25:00 left), close first container, open fresh container on same files
        showApp = false
        composeTestRule.waitForIdle()
        firstStoreOwner.viewModelStore.clear()
        composeTestRule.waitForIdle()
        firstContainer.close()
        createdContainers.remove(firstContainer)
        clock.advanceBy(300_000L)

        val restoredContainer = TestAppContainer(
            prefsFile = prefsFile,
            dbFile = dbFile,
            isDebugContentAllowed = true,
            clock = clock,
        ).also { createdContainers += it }

        activeContainer = restoredContainer
        activeStoreOwner = relaunchedStoreOwner
        showApp = true
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_resume_mock_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_resume_mock_button").performClick()

        // Restored on Q15 (index 14) with 25:00 (or 24:59) remaining
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Q 15/50").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Q 15/50").assertIsDisplayed()

        // Submit examination
        composeTestRule.onNodeWithTag("mock_runner_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_confirm_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_confirm_submit_button").performClick()

        // Mock Result screen
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_result_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_result_dev_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mock_result_list")
            .performScrollToNode(hasTestTag("mock_result_review_button"))
        composeTestRule.onNodeWithTag("mock_result_review_button").performClick()

        // Mock Review screen: filter Marked (1 item: Q1), toggle Bookmark, open Report dialog
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_review_list").fetchSemanticsNodes().isNotEmpty()
        }
        val markedQuestionId = runBlocking {
            val latest = restoredContainer.mockAttemptRepository.observeLatestSubmittedAttempt().first()!!
            restoredContainer.mockAttemptRepository.observeAttemptDetail(latest.attemptId)
                .first()!!.questions.first().question.questionId
        }
        composeTestRule.onNodeWithTag("mock_review_filter_MARKED").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_review_bookmark_$markedQuestionId").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_review_bookmark_$markedQuestionId").performClick()
        composeTestRule.onNodeWithTag("mock_review_report_$markedQuestionId").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("report_details_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("report_details_input").performTextInput("Wording verification")
        composeTestRule.onNodeWithTag("report_submit_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate back to Result -> Mock History
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_result_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_result_list")
            .performScrollToNode(hasTestTag("mock_result_history_button"))
        composeTestRule.onNodeWithTag("mock_result_history_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_history_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_history_list").assertIsDisplayed()
    }

    @Test
    fun `200-question palette renders smoothly and jumps cleanly to question 195`() {
        val dir = tempFolder.newFolder()
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs_200.preferences_pb"),
            dbFile = File(dir, "cadreprep_200.db"),
            isDebug = false,
        )
        val attemptId = runBlocking {
            insertSyntheticVerifiedQuestions(container, 200)
            val bp = container.mockBlueprintRepository.saveCustomBlueprint(
                CustomMockConfig(
                    title = "Full 200 Question Paper",
                    durationMinutes = 180,
                    questionCount = 200,
                    positiveMarks = BigDecimal("1.00"),
                    negativeMarks = BigDecimal("0.25"),
                ),
            ).getOrThrow()
            container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow().attemptId
        }

        setManagedContent(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_resume_mock_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_resume_mock_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_palette_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_palette_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_palette_grid").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_palette_grid")
            .performScrollToNode(hasTestTag("mock_palette_item_195"))
        composeTestRule.onNodeWithTag("mock_palette_item_195").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Q 195/200").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Q 195/200").assertIsDisplayed()
        assertTrue(attemptId.isNotBlank())
    }

    @Test
    fun `expired active mock auto-submits when clock passes deadline while backgrounded`() {
        val dir = tempFolder.newFolder()
        val prefsFile = File(dir, "prefs_exp.preferences_pb")
        val dbFile = File(dir, "cadreprep_exp.db")
        val clock = FakeAppClock(currentEpochMs = 1_760_000_000_000L, currentElapsedMs = 10_000L, currentBootCount = 1)
        val first = createPersistentContainer(prefsFile, dbFile, isDebug = true, clock = clock)

        val attemptId = runBlocking {
            first.seedImporter.ensureSeeded()
            val bp = first.mockBlueprintRepository.saveCustomBlueprint(
                CustomMockConfig(
                    title = "10m Expiring Mock",
                    durationMinutes = 10,
                    questionCount = 10,
                    positiveMarks = BigDecimal("1.00"),
                    negativeMarks = BigDecimal("0.25"),
                ),
            ).getOrThrow()
            first.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow().attemptId
        }
        first.close()
        createdContainers.remove(first)

        // Advance past 10m deadline
        clock.advanceBy(660_000L)
        val second = TestAppContainer(prefsFile, dbFile, isDebugContentAllowed = true, clock = clock)
            .also { createdContainers += it }

        setManagedContent(second)
        composeTestRule.waitUntil(30_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitUntil(30_000) {
            runCatching {
                composeTestRule.onNodeWithTag("home_dashboard_list")
                    .performScrollToIndex(0)
                    .performScrollToNode(hasTestTag("home_recent_mock_card"))
                true
            }.getOrDefault(false)
        }
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_resume_mock_card").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("home_recent_mock_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Recent Mock Result • Auto-Submitted").assertIsDisplayed()

        val savedAttempt = runBlocking {
            second.mockAttemptRepository.observeAttemptDetail(attemptId).first()!!.attempt
        }
        assertEquals(MockAttemptStatus.AUTO_SUBMITTED, savedAttempt.status)
    }

    @Test
    fun `verified official blueprint shows authoritative citation passing threshold and section breakdown`() {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock()
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs_official.preferences_pb"),
            dbFile = File(dir, "cadreprep_official.db"),
            isDebug = false,
            clock = clock,
        )

        val bpId = "bp_verified_fpsc_sample"
        runBlocking<Unit> {
            insertSyntheticVerifiedQuestions(container, 60)
            container.database.mockExamDao().saveFullBlueprint(
                blueprint = MockBlueprintEntity(
                    blueprintId = bpId,
                    examId = "fpsc_general_recruitment",
                    authorityId = "fpsc",
                    title = "FPSC Verified Model Paper",
                    description = "Verified official pattern from gazette notice.",
                    blueprintType = MockBlueprintType.OFFICIAL_VERIFIED,
                    verificationStatus = MockBlueprintVerificationStatus.VERIFIED,
                    publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
                    durationSeconds = 1200,
                    totalQuestions = 10,
                    defaultPositiveMarks = "1.00",
                    defaultNegativeMarks = "0.25",
                    unattemptedMarks = "0",
                    passingPercentage = "40.00",
                    allowPauseExit = false,
                    allowSectionJumping = true,
                    sectionLocked = false,
                    shuffleQuestions = true,
                    instructionsText = "Official rules apply.",
                    contentVersion = 1,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
                sources = listOf(
                    MockBlueprintSourceEntity(
                        sourceId = "src_fpsc_gazette",
                        blueprintId = bpId,
                        sourceTitle = "FPSC General Recruitment Standing Order",
                        issuingAuthority = "Federal Public Service Commission",
                        officialUrl = "https://www.fpsc.gov.pk/",
                        documentSection = "Annexure-A",
                        verificationDateEpochMs = clock.nowEpochMs(),
                        applicableExamNote = "BS-16 / BS-17 One Paper MCQ",
                    ),
                ),
                sections = listOf(
                    MockSectionEntity("sec_off_1", bpId, 0, "English", 5, "1.00", "0.25", "0", null, "eng_grammar", null, null, null),
                    MockSectionEntity("sec_off_2", bpId, 1, "Pakistan Studies", 5, "1.00", "0.25", "0", null, "pak_studies", null, null, null),
                ),
            )
        }

        setManagedContent(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_mocks").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_item_mocks").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_hub_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_hub_list")
            .performScrollToNode(hasTestTag("mock_blueprint_launch_$bpId"))
        composeTestRule.onNodeWithTag("mock_blueprint_launch_$bpId").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_briefing_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("FPSC Verified Model Paper").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mock_briefing_list")
            .performScrollToNode(hasText("FPSC General Recruitment Standing Order", substring = true))
        composeTestRule.onNodeWithText("FPSC General Recruitment Standing Order", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("mock_briefing_list")
            .performScrollToNode(hasTestTag("mock_briefing_confirm_checkbox"))
        composeTestRule.onNodeWithTag("mock_briefing_confirm_checkbox").performClick()
        composeTestRule.onNodeWithTag("mock_briefing_start_button").performClick()

        // Answer first 5 correctly (passes 40% threshold since 5/10 = 50%), submit
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_option_a").fetchSemanticsNodes().isNotEmpty()
        }
        repeat(5) { idx ->
            composeTestRule.onNodeWithTag("mock_runner_option_a").performClick()
            composeTestRule.waitUntil(5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("mock_runner_clear_button").assertIsEnabled()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.onNodeWithTag("mock_runner_next_button").performClick()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithText("Q ${idx + 2}/10", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeTestRule.onNodeWithTag("mock_runner_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_confirm_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_confirm_submit_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_result_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Threshold Met (40%)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mock_result_list")
            .performScrollToNode(hasText("Pakistan Studies"))
        composeTestRule.onNodeWithText("Pakistan Studies").assertIsDisplayed()
    }
}
