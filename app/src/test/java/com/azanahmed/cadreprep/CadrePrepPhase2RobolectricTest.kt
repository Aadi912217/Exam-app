package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CadrePrepPhase2RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val containers = mutableListOf<TestAppContainer>()

    @After
    fun tearDown() {
        containers.forEach { it.close() }
        containers.clear()
    }

    private fun createPersistentFileContainer(
        dir: File,
        isDebugContentAllowed: Boolean = true,
    ): TestAppContainer {
        return TestAppContainer(
            prefsFile = File(dir, "prefs.preferences_pb"),
            dbFile = File(dir, "cadreprep_test.db"),
            isDebugContentAllowed = isDebugContentAllowed,
        ).also { containers += it }
    }

    @Test
    fun `immediate feedback practice bookmark report and process death resume flow`() {
        val dir = tempFolder.newFolder()
        val firstContainer = createPersistentFileContainer(dir)
        runBlocking {
            firstContainer.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
            firstContainer.seedImporter.ensureSeeded()
        }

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
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_practice").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to Practice Hub
        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_debug_sample_banner").assertIsDisplayed()

        // Open Subject Practice Setup
        composeTestRule.onNodeWithTag("practice_mode_card_SUBJECT").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("start_practice_button").assertIsEnabled()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("start_practice_button").performClick()

        // Runner opens on Question 1 of 10
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_statement").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_debug_sample_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Question 1 of 10", substring = true).assertIsDisplayed()

        // Answer Question 1 -> immediate feedback appears
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }

        // Bookmark Question 1
        composeTestRule.onNodeWithTag("runner_bookmark_button").performClick()
        composeTestRule.waitForIdle()

        // Report Question 1 locally
        composeTestRule.onNodeWithTag("runner_report_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_question_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_reason_${QuestionReportReason.TYPO_GRAMMAR.name}").performClick()
        composeTestRule.onNodeWithTag("report_details_input").performTextInput("Test wording check")
        composeTestRule.onNodeWithTag("report_submit_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("report_question_dialog").fetchSemanticsNodes().isEmpty()
        }

        // Advance to Question 2 and answer
        composeTestRule.onNodeWithTag("runner_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Question 2 of 10", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("runner_option_opt_b").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }

        // Advance to Question 3
        composeTestRule.onNodeWithTag("runner_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Question 3 of 10", substring = true).assertIsDisplayed()

        // Capture session ID & order prior to simulated process death
        val savedBeforeDeath = runBlocking {
            firstContainer.practiceRepository.observeInProgressSession().first()
        }
        assertNotNull(savedBeforeDeath)
        assertEquals(2, savedBeforeDeath!!.currentQuestionIndex)
        assertEquals(2, savedBeforeDeath.answeredCount)

        // Simulate process death by tearing down UI, clearing ViewModels, closing container, then relaunching over same files
        showApp = false
        composeTestRule.waitForIdle()
        firstStoreOwner.viewModelStore.clear()
        composeTestRule.waitForIdle()
        firstContainer.close()

        val relaunchedContainer = createPersistentFileContainer(dir)
        activeContainer = relaunchedContainer
        activeStoreOwner = relaunchedStoreOwner
        showApp = true
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("home_resume_practice_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Resume directly from Home card
        composeTestRule.onNodeWithTag("home_resume_practice_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_statement").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify exact question index & order restored
        composeTestRule.onNodeWithText("Question 3 of 10", substring = true).assertIsDisplayed()

        // Navigate back to Q1 and verify immediate feedback & answer are still restored
        composeTestRule.onNodeWithTag("runner_previous_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("runner_previous_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Question 1 of 10", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("runner_explanation_panel").assertIsDisplayed()

        // Finish session (8 unanswered -> confirmation dialog)
        composeTestRule.onNodeWithTag("runner_finish_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("runner_finish_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("runner_confirm_finish_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("result_accuracy_text").assertIsDisplayed()

        // Verify bookmark and report persisted across process restart
        val persistedReports = runBlocking {
            relaunchedContainer.questionReportRepository.observeReports().first()
        }
        assertEquals(1, persistedReports.size)
        val persistedBookmarks = runBlocking {
            relaunchedContainer.bookmarkRepository.observeBookmarks().first()
        }
        assertEquals(1, persistedBookmarks.size)

        // Verify Home daily goal updated from 0 to 2
        composeTestRule.onNodeWithTag("result_review_list")
            .performScrollToNode(hasTestTag("result_done_button"))
        composeTestRule.onNodeWithTag("result_done_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_item_home").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("2 of 20 questions today"))
        composeTestRule.onNodeWithText("2 of 20 questions today").assertIsDisplayed()
    }

    @Test
    fun `check at end bookmarks drill and practice history journeys work end to end`() {
        val dir = tempFolder.newFolder()
        val container = createPersistentFileContainer(dir)
        runBlocking {
            container.preferencesRepository.completeOnboarding(setOf("nts"), 10)
            container.seedImporter.ensureSeeded()
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_practice").fetchSemanticsNodes().isNotEmpty()
        }

        // Go to Practice -> Exam-Specific Setup -> verify mandatory notice -> switch to Check at End
        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_hub_list")
            .performScrollToNode(hasTestTag("practice_mode_card_EXAM"))
        composeTestRule.onNodeWithTag("practice_mode_card_EXAM").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_setup_list").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("practice_setup_list")
            .performScrollToNode(hasTestTag("practice_setup_exam_notice"))
        composeTestRule.onNodeWithTag("practice_setup_exam_notice").assertIsDisplayed()

        composeTestRule.onNodeWithTag("practice_setup_list")
            .performScrollToNode(hasTestTag("setup_feedback_CHECK_AT_END"))
        composeTestRule.onNodeWithTag("setup_feedback_CHECK_AT_END").performClick()
        composeTestRule.onNodeWithTag("start_practice_button").performClick()

        // Answer Q1 in CHECK_AT_END -> NO explanation panel during run
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_statement").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isEmpty(),
        )

        // Bookmark Q1 then finish session
        composeTestRule.onNodeWithTag("runner_bookmark_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("runner_finish_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("runner_confirm_finish_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Done -> Practice Hub -> Practice History -> open session result
        composeTestRule.onNodeWithTag("result_review_list")
            .performScrollToNode(hasTestTag("result_done_button"))
        composeTestRule.onNodeWithTag("result_done_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_hub_list")
            .performScrollToNode(hasTestTag("practice_hub_history_button"))
        composeTestRule.onNodeWithTag("practice_hub_history_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("practice_history_screen").assertIsDisplayed()

        val completed = runBlocking { container.practiceRepository.observeCompletedSessions().first() }
        assertEquals(1, completed.size)
        composeTestRule.onNodeWithTag("history_session_${completed.first().sessionId}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("practice_result_screen").assertIsDisplayed()

        // Back -> Back to Hub -> Open Bookmarks -> Practice Bookmarked Questions
        composeTestRule.onNodeWithTag("result_review_list")
            .performScrollToNode(hasTestTag("result_done_button"))
        composeTestRule.onNodeWithTag("result_done_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_hub_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_hub_list")
            .performScrollToNode(hasTestTag("practice_hub_bookmarks_button"))
        composeTestRule.onNodeWithTag("practice_hub_bookmarks_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bookmarks_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_bookmarked_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_runner_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Question 1 of 1", substring = true).assertIsDisplayed()
    }

    @Test
    fun `release build mode hides dev samples and shows editorial empty state on Practice Hub`() {
        val dir = tempFolder.newFolder()
        val releaseContainer = createPersistentFileContainer(dir, isDebugContentAllowed = false)
        runBlocking {
            releaseContainer.preferencesRepository.completeOnboarding(emptySet(), 20)
            releaseContainer.seedImporter.ensureSeeded()
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = releaseContainer)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_practice").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("practice_release_empty_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("practice_release_empty_banner").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithTag("practice_debug_sample_banner").fetchSemanticsNodes().isEmpty(),
        )
    }
}
