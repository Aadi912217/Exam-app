package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiOutputReportStatus
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.feature.ai.data.AiOutputReportRemoteOutcome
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
class CadrePrepPhase8RobolectricTest {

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
        clock: FakeAppClock = FakeAppClock(1_761_000_000_000L),
    ): TestAppContainer {
        val dir = tempFolder.newFolder()
        return TestAppContainer(
            prefsFile = File(dir, "prefs_p8.preferences_pb"),
            dbFile = File(dir, "cadreprep_p8.db"),
            isDebugContentAllowed = true,
            clock = clock,
        ).also { container ->
            createdContainers += container
            runBlocking {
                container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
                container.preferencesRepository.updateThemeMode(ThemeMode.LIGHT)
                container.preferencesRepository.acceptAiDataConsent(
                    AiPolicyConstants.CURRENT_CONSENT_VERSION,
                    clock.nowEpochMs(),
                )
                container.seedImporter.ensureSeeded()
            }
        }
    }

    @Test
    fun `ai tutor bottom sheet report flow handles submitted offline and failure states cleanly`() {
        val container = createContainer()
        renderApp(container)

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_practice").fetchSemanticsNodes().isNotEmpty()
        }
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

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_option_opt_a").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_ask_ai_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_ask_ai_button"))
        composeTestRule.onNodeWithTag("runner_ask_ai_button").performClick()

        // Wait for AI model response -> Report button appears (>= 48dp touch target)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_report_output_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_tutor_report_output_button").assertHeightIsAtLeast(48.dp)

        // 1. Online Submitted
        container.fakeAiOutputReportGateway.nextOutcome =
            AiOutputReportRemoteOutcome.Sent("Report submitted cleanly.")
        composeTestRule.onNodeWithTag("ai_tutor_report_output_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_report_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_report_reason_${AiOutputReportReason.OUTDATED_INFO.name}").performClick()
        composeTestRule.onNodeWithTag("ai_report_note_input").performTextInput("Reply to student@example.com")
        composeTestRule.onNodeWithTag("ai_report_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_tutor_report_status").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Report submitted cleanly.", substring = true).assertIsDisplayed()

        // 2. Offline Queued
        container.fakeConnectivityMonitor.setConnectivity(online = false, wifi = false)
        composeTestRule.onNodeWithTag("ai_tutor_report_output_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_report_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_report_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("offline", substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Remote Gateway Failure
        container.fakeConnectivityMonitor.setConnectivity(online = true, wifi = true)
        container.fakeAiOutputReportGateway.nextOutcome =
            AiOutputReportRemoteOutcome.Failed("Transmission failed temporarily; saved locally.")
        composeTestRule.onNodeWithTag("ai_tutor_report_output_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_report_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_report_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Transmission failed temporarily", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        val reports = runBlocking {
            container.database.aiArtifactDao().observeOutputReports(OwnerScope.GUEST_OWNER_ID).first()
        }
        assertEquals(3, reports.size)
        assertTrue(reports.any { it.featureSurface == AiOutputFeatureSurface.QUESTION_TUTOR && it.reportStatus == AiOutputReportStatus.SUBMITTED })
        assertTrue(reports.any { it.reportStatus == AiOutputReportStatus.QUEUED_OFFLINE })
        assertTrue(reports.any { it.reportStatus == AiOutputReportStatus.FAILED })
    }

    @Test
    fun `ai study plan and study material screens support reporting generated AI outputs`() {
        val container = createContainer()
        renderApp(container)

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_ai_tutor_card"))
        composeTestRule.onNodeWithTag("home_open_ai_hub_button").performClick()

        // 1. AI Study Plan reporting
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_hub_open_study_plan_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_hub_open_study_plan_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_plan_generate_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_plan_generate_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_plan_draft_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_study_plan_list")
            .performScrollToNode(hasTestTag("ai_plan_report_output_button"))
        composeTestRule.onNodeWithTag("ai_plan_report_output_button").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_report_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_report_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_plan_status_banner").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. AI Study Material reporting
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_hub_open_study_material_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_hub_open_study_material_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_material_generate_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_study_material_list")
            .performScrollToNode(hasTestTag("ai_material_generate_button"))
        composeTestRule.onNodeWithTag("ai_material_generate_button").performClick()
        composeTestRule.waitUntil(5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ai_study_material_list")
                    .performScrollToNode(hasTestTag("ai_material_report_output_button"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("ai_material_report_output_button").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_report_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_report_submit_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("ai_material_status_banner").fetchSemanticsNodes().isNotEmpty()
        }

        val reports = runBlocking {
            container.database.aiArtifactDao().observeOutputReports(OwnerScope.GUEST_OWNER_ID).first()
        }
        assertTrue(reports.any { it.featureSurface == AiOutputFeatureSurface.STUDY_PLAN })
        assertTrue(reports.any { it.featureSurface == AiOutputFeatureSurface.STUDY_MATERIAL })
    }

    @Test
    fun `settings exposes accessible legal dialogs and mock runner enforces confirmation before exit`() {
        val container = createContainer()
        runBlocking {
            val bp = container.mockBlueprintRepository.saveCustomBlueprint(
                CustomMockConfig(
                    title = "Phase 8 Check Mock",
                    durationMinutes = 10,
                    questionCount = 10,
                    positiveMarks = BigDecimal("1.00"),
                    negativeMarks = BigDecimal("0.25"),
                ),
            ).getOrThrow()
            container.startMockAttemptUseCase.startBlueprint(bp.blueprintId).getOrThrow()
        }

        renderApp(container)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Settings -> check all three legal dialogs & direct Account navigation
        composeTestRule.onNodeWithTag("home_settings_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_legal_card"))
        composeTestRule.onNodeWithTag("settings_privacy_policy_button").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_privacy_policy_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_legal_dialog_close").performClick()

        composeTestRule.onNodeWithTag("settings_terms_button").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_terms_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_legal_dialog_close").performClick()

        composeTestRule.onNodeWithTag("settings_deletion_help_button").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_deletion_help_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_open_account_from_deletion").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("account_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Return Home -> Resume Mock -> verify exit confirmation & 48dp option touch targets
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("top_bar_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_resume_mock_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_resume_mock_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_question_statement").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_mark_button").assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("mock_runner_option_a").assertHeightIsAtLeast(48.dp)

        // Attempt back exit -> confirmation dialog intercepts exit cleanly
        composeTestRule.onNodeWithTag("mock_runner_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mock_runner_exit_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mock_runner_exit_dialog").assertIsDisplayed()
    }
}
