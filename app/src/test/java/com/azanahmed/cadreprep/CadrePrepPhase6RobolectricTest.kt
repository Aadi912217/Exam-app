package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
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
class CadrePrepPhase6RobolectricTest {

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

    private fun renderApp(container: TestAppContainer) {
        val storeOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore().also { createdStores += it }
        }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides storeOwner) {
                CadrePrepRoot(appContainer = container)
            }
        }
    }

    private fun createContainer(
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(1_760_500_000_000L),
        acceptConsent: Boolean = false,
    ): TestAppContainer {
        val dir = tempFolder.newFolder()
        return TestAppContainer(
            prefsFile = File(dir, "prefs_p6.preferences_pb"),
            dbFile = File(dir, "cadreprep_p6.db"),
            isDebugContentAllowed = isDebug,
            clock = clock,
        ).also { container ->
            createdContainers += container
            runBlocking {
                container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
                container.preferencesRepository.updateThemeMode(ThemeMode.LIGHT)
                if (acceptConsent) {
                    container.preferencesRepository.acceptAiDataConsent(
                        AiPolicyConstants.CURRENT_CONSENT_VERSION,
                        clock.nowEpochMs(),
                    )
                }
                container.seedImporter.ensureSeeded()
            }
        }
    }

    @Test
    fun `first use consent gate streams question tutor follow-up cancellation and error states`() {
        val container = createContainer(isDebug = true, acceptConsent = false)

        renderApp(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_practice").fetchSemanticsNodes().isNotEmpty()
        }

        // Start a quick Subject Practice session
        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_mode_card_SUBJECT").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_mode_card_SUBJECT").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("start_practice_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("start_practice_button").performClick()

        // Answer Q1 -> Immediate feedback -> Ask AI Tutor button appears
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_option_opt_a").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_ask_ai_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_ask_ai_button"))

        // First tap opens Consent Modal -> declining sends ZERO requests
        composeTestRule.onNodeWithTag("runner_ask_ai_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_consent_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_consent_decline_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_consent_dialog").fetchSemanticsNodes().isEmpty()
        }
        assertTrue(container.fakeAiTutorGateway.recordedTextRequests.isEmpty())

        // Re-open -> Accept Consent -> Streams explanation cleanly
        composeTestRule.onNodeWithTag("runner_ask_ai_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_consent_accept_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_consent_accept_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_disclaimer_banner").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("correct choice directly satisfies", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, container.fakeAiTutorGateway.recordedTextRequests.size)

        // Follow-up input bounded to 500 chars + submits cleanly
        composeTestRule.onNodeWithTag("ai_followup_input").performTextInput("Can you summarize in 2 bullets?")
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_followup_send_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("ai_followup_send_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_followup_send_button").performClick()
        composeTestRule.waitUntil(5_000) {
            container.fakeAiTutorGateway.recordedTextRequests.size >= 2 ||
                composeTestRule.onAllNodesWithTag("ai_tutor_error_card").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "Expected 2nd text request, but had ${container.fakeAiTutorGateway.recordedTextRequests.size} (followUpInput still in UI?)",
            container.fakeAiTutorGateway.recordedTextRequests.size >= 2,
        )

        // Streaming Cancel test
        container.fakeAiTutorGateway.artificialDelayMs = 2_000L
        composeTestRule.onNodeWithTag("ai_quick_prompt_COMMON_TRAP").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_cancel_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_tutor_cancel_button").performClick()
        container.fakeAiTutorGateway.artificialDelayMs = 0L
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_streaming_card").fetchSemanticsNodes().isEmpty()
        }

        // Offline error state
        container.fakeConnectivityMonitor.setConnectivity(online = false, wifi = false)
        composeTestRule.onNodeWithTag("ai_quick_prompt_SIMPLIFY_CONCEPT").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_error_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("needs an internet connection", substring = true).assertIsDisplayed()

        // Back online: HTTP 429 Quota error UI state
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
        container.fakeAiTutorGateway.nextTextError = IllegalStateException("HTTP 429 Resource Exhausted")
        composeTestRule.onNodeWithTag("ai_quick_prompt_WHY_OTHERS_WRONG").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("quota is temporarily busy", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // HTTP 403 App Check error UI state
        container.fakeAiTutorGateway.nextTextError = IllegalStateException("403 App Check token invalid")
        composeTestRule.onNodeWithTag("ai_quick_prompt_WHY_CORRECT").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("HTTP 403", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Close bottom sheet and verify Practice Result screen also exposes Ask AI Tutor
        composeTestRule.onNodeWithTag("ai_tutor_close_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_bottom_sheet").fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithTag("runner_finish_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("runner_confirm_finish_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }
        val firstResultQId = runBlocking {
            val latest = container.practiceRepository.observeCompletedSessions().first().first()
            container.practiceRepository.observeSessionDetail(latest.sessionId).first()!!.items.first().question.questionId
        }
        composeTestRule.onNodeWithTag("result_review_list")
            .performScrollToNode(hasTestTag("result_ask_ai_$firstResultQId"))
        composeTestRule.onNodeWithTag("result_ask_ai_$firstResultQId").assertIsDisplayed()
    }

    @Test
    fun `active timed mock runner forbids AI tutor while submitted mock review and mistakes hub allow it`() {
        val clock = FakeAppClock(1_760_600_000_000L)
        val container = createContainer(isDebug = true, clock = clock, acceptConsent = true)

        val attemptId = runBlocking {
            val bp = container.mockBlueprintRepository.saveCustomBlueprint(
                CustomMockConfig(
                    title = "Integrity Check Mock",
                    durationMinutes = 10,
                    questionCount = 10,
                    positiveMarks = BigDecimal("1.00"),
                    negativeMarks = BigDecimal("0.25"),
                ),
            ).getOrThrow()
            container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow().attemptId
        }

        renderApp(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_resume_mock_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_resume_mock_button").performClick()

        // Active MockRunnerScreen must NEVER show Ask AI Tutor or open AI Tutor sheet
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_question_statement").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeTestRule.onAllNodesWithText("Ask AI Tutor", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("ai_tutor_bottom_sheet").fetchSemanticsNodes().size)

        // Answer Q1 with wrong option ("b") to populate Mistakes Hub too, then submit mock
        composeTestRule.onNodeWithTag("mock_runner_option_b").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mock_runner_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_confirm_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_confirm_submit_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_result_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_result_list")
            .performScrollToNode(hasTestTag("mock_result_review_button"))
        composeTestRule.onNodeWithTag("mock_result_review_button").performClick()

        // MockReviewScreen exposes Ask AI Tutor for submitted review items
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_review_list").fetchSemanticsNodes().isNotEmpty()
        }
        val firstMockQuestionId = runBlocking {
            container.mockAttemptRepository.observeAttemptDetail(attemptId).first()!!.questions.first().question.questionId
        }
        composeTestRule.onNodeWithTag("mock_review_list")
            .performScrollToNode(hasTestTag("mock_review_ask_ai_$firstMockQuestionId"))
        composeTestRule.onNodeWithTag("mock_review_ask_ai_$firstMockQuestionId").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_bottom_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_tutor_close_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_bottom_sheet").fetchSemanticsNodes().isEmpty()
        }

        // Seed a deterministic wrong attempt & verify MistakesHubScreen also offers Ask AI Tutor
        val mistakeQId = runBlocking {
            val anyQ = container.questionRepository.getQuestionById(firstMockQuestionId)!!
            val wrongOpt = anyQ.options.first { it.optionId != anyQ.correctOptionId }.optionId
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "p6_mistake_sess",
                    question = anyQ,
                    selectedOptionId = wrongOpt,
                    answeringDurationMs = 3_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
            anyQ.questionId
        }

        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_result_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_result_list")
            .performScrollToNode(hasTestTag("mock_result_done_button"))
        composeTestRule.onNodeWithTag("mock_result_done_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_progress").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_item_progress").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("analytics_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasTestTag("analytics_open_mistakes_button"))
        composeTestRule.onNodeWithTag("analytics_open_mistakes_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mistakes_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mistakes_list")
            .performScrollToNode(hasTestTag("mistake_ask_ai_$mistakeQId"))
        composeTestRule.onNodeWithTag("mistake_ask_ai_$mistakeQId").assertIsDisplayed()
    }

    @Test
    fun `ai study plan and study material save delete temporal caution and settings disable toggle work end to end`() {
        val container = createContainer(isDebug = true, acceptConsent = true)

        renderApp(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll Home to AI Tutor Card -> open AI Hub
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_ai_tutor_card"))
        composeTestRule.onNodeWithTag("home_open_ai_hub_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_hub_open_study_plan_button").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Open AI Study Plan -> generate -> edit day 1 minutes -> save -> delete
        composeTestRule.onNodeWithTag("ai_hub_open_study_plan_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_plan_generate_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_plan_generate_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_plan_draft_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_study_plan_list")
            .performScrollToNode(hasTestTag("ai_plan_plus_mins_1"))
        composeTestRule.onNodeWithTag("ai_plan_plus_mins_1").performClick()
        composeTestRule.onNodeWithTag("ai_study_plan_list")
            .performScrollToNode(hasTestTag("ai_plan_save_button"))
        composeTestRule.onNodeWithTag("ai_plan_save_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Study plan saved offline on this device.").fetchSemanticsNodes().isNotEmpty() ||
                runCatching {
                    composeTestRule.onNodeWithTag("ai_study_plan_list")
                        .performScrollToNode(hasText("Saved Study Plans (1)"))
                    true
                }.getOrDefault(false)
        }
        // Daily goal remains untouched (20)
        runBlocking {
            assertEquals(20, container.preferencesRepository.userPreferences.first().dailyQuestionTarget)
        }
        val savedPlanId = runBlocking {
            container.manageSavedAiArtifactsUseCase.observeStudyPlans().first().first().artifactId
        }
        composeTestRule.onNodeWithTag("ai_study_plan_list")
            .performScrollToNode(hasTestTag("ai_plan_delete_$savedPlanId"))
        composeTestRule.onNodeWithTag("ai_plan_delete_$savedPlanId").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_study_plan_list")
                    .performScrollToNode(hasTestTag("ai_plan_saved_empty_state"))
                true
            }.getOrDefault(false)
        }
        // Re-save plan so Settings "Clear AI Plans" later has 1 item to clear
        composeTestRule.onNodeWithTag("ai_study_plan_list")
            .performScrollToNode(hasTestTag("ai_plan_save_button"))
        composeTestRule.onNodeWithTag("ai_plan_save_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_study_plan_list")
                    .performScrollToNode(hasText("Saved Study Plans (1)"))
                true
            }.getOrDefault(false)
        }

        // Return to AI Hub -> open Study Material
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_hub_open_study_material_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_hub_open_study_material_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_material_disclaimer_banner").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll horizontal subject row & select current_affairs -> verify temporal caution appears -> generate & save offline
        composeTestRule.onNodeWithTag("ai_material_subject_row")
            .performScrollToNode(hasTestTag("ai_material_subject_current_affairs"))
        composeTestRule.onNodeWithTag("ai_material_subject_current_affairs").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_material_temporal_caution").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_material_temporal_caution").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_study_material_list")
            .performScrollToNode(hasTestTag("ai_material_generate_button"))
        composeTestRule.onNodeWithTag("ai_material_generate_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_study_material_list")
                    .performScrollToNode(hasTestTag("ai_material_save_button"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("ai_material_save_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_study_material_list")
                    .performScrollToNode(hasText("Saved Study Notes (1)"))
                true
            }.getOrDefault(false)
        }

        // Navigate back to Home -> Settings -> test AI disable toggle & local Clear AI Plans / Clear AI Notes
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_settings_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_clear_ai_plans_button"))
        composeTestRule.onNodeWithTag("settings_clear_ai_plans_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Clear AI Plans (0)").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_clear_ai_notes_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Clear AI Notes (0)").fetchSemanticsNodes().isNotEmpty()
        }

        // Disable AI Tutor -> Home AI card hides & offline Practice tab stays usable
        composeTestRule.onNodeWithTag("settings_ai_toggle").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("AI Study Assistant turned off", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_ai_tutor_card").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_hub_screen").assertIsDisplayed()
    }
}
