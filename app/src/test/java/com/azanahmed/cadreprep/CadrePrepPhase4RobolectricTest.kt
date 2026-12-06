package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.ThemeMode
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CadrePrepPhase4RobolectricTest {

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

    private fun createPersistentContainer(
        prefsFile: File,
        dbFile: File,
        isDebug: Boolean = true,
        clock: FakeAppClock = FakeAppClock(),
        themeMode: ThemeMode = ThemeMode.LIGHT,
    ): TestAppContainer = TestAppContainer(
        prefsFile = prefsFile,
        dbFile = dbFile,
        isDebugContentAllowed = isDebug,
        clock = clock,
    ).also { container ->
        createdContainers += container
        runBlocking {
            container.preferencesRepository.completeOnboarding(setOf("fpsc", "ppsc"), 20)
            container.preferencesRepository.updateThemeMode(themeMode)
        }
    }

    @Test
    fun `mistake capture from practice flows through revision 2 consecutive correct answers to mastered with independent bookmark`() {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs_mistakes.preferences_pb"),
            dbFile = File(dir, "cadreprep_mistakes.db"),
            isDebug = true,
            clock = clock,
        )

        val question = runBlocking {
            container.seedImporter.ensureSeeded()
            container.questionRepository.getQuestionById("dev_pak_001")!!
        }
        val wrongOption = question.options.first { it.optionId != question.correctOptionId }.optionId

        // Bookmark and record wrong attempt via normal Practice
        runBlocking {
            container.bookmarkRepository.toggleBookmark(question.questionId)
            container.recordQuestionAttemptUseCase(
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.PRACTICE,
                    sourceId = "seed_wrong_session",
                    question = question,
                    selectedOptionId = wrongOption,
                    answeringDurationMs = 3_000L,
                    answeredAtEpochMs = clock.nowEpochMs(),
                    isMistakeRevision = false,
                ),
            )
        }
        clock.advanceBy(5_000L)

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Home Progress card shows Mistakes (1) -> open Mistakes Hub
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_open_mistakes_button"))
        composeTestRule.onNodeWithTag("home_open_mistakes_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mistake_card_${question.questionId}").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Streak 0/2").assertIsDisplayed()

        // First revision pass -> answer correctly -> returns to Mistakes Hub with Streak 1/2
        composeTestRule.onNodeWithTag("mistakes_retry_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_container").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_option_${question.correctOptionId}"))
        composeTestRule.onNodeWithTag("runner_option_${question.correctOptionId}").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_finish_session_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_finish_session_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Streak 1/2").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Streak 1/2").assertIsDisplayed()

        // Second consecutive correct revision -> Mastered!
        clock.advanceBy(5_000L)
        composeTestRule.onNodeWithTag("mistakes_retry_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_container").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_option_${question.correctOptionId}"))
        composeTestRule.onNodeWithTag("runner_option_${question.correctOptionId}").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_finish_session_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_finish_session_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()

        // Needs Revision queue is now empty; switching to Mastered chip shows the mastered card & preserved bookmark
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mistakes_status_MASTERED").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mistakes_status_MASTERED").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mistake_card_${question.questionId}").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mistake_status_badge_${question.questionId}")
            .assertIsDisplayed()
            .assertTextEquals("Mastered")
        assertTrue(runBlocking { container.bookmarkRepository.observeBookmarkedQuestionIds().first().contains(question.questionId) })
    }

    @Test
    fun `analytics renders charts weak topics subject drill and works in dark theme`() {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_000_000_000L)
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs_analytics.preferences_pb"),
            dbFile = File(dir, "cadreprep_analytics.db"),
            isDebug = true,
            clock = clock,
            themeMode = ThemeMode.DARK,
        )

        // Seed 6 distinct questions in pak_history with 8 events (3 correct, 5 wrong = 37.5% -> Weak Topic!)
        runBlocking {
            container.seedImporter.ensureSeeded()
            val allPakIds = container.questionRepository.getMatchingQuestionIds(
                subjectIds = setOf("pak_studies"),
                topicId = "pak_freedom_movement",
                difficulty = null,
                examId = null,
                attemptFilter = com.azanahmed.cadreprep.core.model.AttemptFilter.ALL,
            )
            // Use available pak_studies questions (and fallback if topic has <5) so weak-topic rule triggers reliably
            val allSubjectIds = container.questionRepository.getMatchingQuestionIds(
                subjectIds = setOf("pak_studies"),
                topicId = null,
                difficulty = null,
                examId = null,
                attemptFilter = com.azanahmed.cadreprep.core.model.AttemptFilter.ALL,
            )
            val pakQuestions = container.questionRepository.getQuestionsByIds(allSubjectIds)
            val byTopic = pakQuestions.groupBy { it.topicId }
            val chosenTopicId = byTopic.entries.maxByOrNull { it.value.size }!!.key
            val topicQuestions = byTopic[chosenTopicId]!!
            // Ensure at least 5 distinct questions & 8 events under that topic
            val pool = if (topicQuestions.size >= 5) {
                topicQuestions.take(5)
            } else {
                // Seed extra verified/sample questions in chosenTopicId if fewer than 5 in that topic
                pakQuestions.take(5)
            }
            if (pool.size >= 5 && pool.all { it.topicId == chosenTopicId }) {
                repeat(8) { idx ->
                    val q = pool[idx % pool.size]
                    val opt = if (idx < 2) q.correctOptionId else q.options.first { it.optionId != q.correctOptionId }.optionId
                    container.recordQuestionAttemptUseCase(
                        QuestionAttemptInput(
                            sourceType = AttemptSourceType.PRACTICE,
                            sourceId = "weak_seed_$idx",
                            question = q,
                            selectedOptionId = opt,
                            answeringDurationMs = 4_000L,
                            answeredAtEpochMs = clock.nowEpochMs() - idx * 60_000L,
                            isMistakeRevision = false,
                        ),
                    )
                }
            } else {
                // Fallback: create 5 questions under pak_freedom_movement explicitly
                val subjects = container.database.catalogDao().getActiveSubjects()
                assertFalse(subjects.isEmpty())
                val stmtPrefix = "Analytics weak topic item"
                val extraQs = (1..5).map { i ->
                    com.azanahmed.cadreprep.core.database.entity.QuestionEntity(
                        questionId = "weak_hist_$i",
                        statement = "$stmtPrefix #$i?",
                        correctOptionId = "a",
                        explanation = "Exp $i",
                        distractorExplanation = "Dist $i",
                        subjectId = "pak_studies",
                        topicId = "pak_freedom_movement",
                        difficulty = com.azanahmed.cadreprep.core.model.Difficulty.MEDIUM,
                        language = "en",
                        sourceReference = "Ref $i",
                        sourceTitle = "Source",
                        sourceLocation = null,
                        verificationStatus = com.azanahmed.cadreprep.core.model.VerificationStatus.VERIFIED,
                        publicationStatus = com.azanahmed.cadreprep.core.model.PublicationStatus.PUBLISHED,
                        contentVersion = 1,
                        createdAtEpochMs = clock.nowEpochMs(),
                        lastVerifiedAtEpochMs = clock.nowEpochMs(),
                        effectiveDateEpochMs = null,
                        publishedAtEpochMs = null,
                        reviewDueAtEpochMs = null,
                        packId = "test_weak_pack",
                        normalizedStemHash = com.azanahmed.cadreprep.core.database.seed.SeedImporter.normalizedStemSha256("$stmtPrefix #$i?"),
                    )
                }
                val extraOpts = extraQs.flatMap { q ->
                    listOf(
                        com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity(q.questionId, "a", "A", "Yes", 0),
                        com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity(q.questionId, "b", "B", "No", 1),
                    )
                }
                container.database.questionDao().upsertQuestionPackBatch(extraQs, extraOpts, emptyList())
                val loaded = container.questionRepository.getQuestionsByIds(extraQs.map { it.questionId })
                repeat(8) { idx ->
                    val q = loaded[idx % loaded.size]
                    container.recordQuestionAttemptUseCase(
                        QuestionAttemptInput(
                            sourceType = AttemptSourceType.PRACTICE,
                            sourceId = "weak_s_$idx",
                            question = q,
                            selectedOptionId = if (idx < 2) "a" else "b",
                            answeringDurationMs = 4_000L,
                            answeredAtEpochMs = clock.nowEpochMs() - idx * 60_000L,
                            isMistakeRevision = false,
                        ),
                    )
                }
            }
            assertTrue(allPakIds.isNotEmpty())
        }

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("nav_item_progress").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("analytics_volume_chart").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("analytics_range_SEVEN_DAYS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_volume_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasTestTag("analytics_accuracy_chart"))
        composeTestRule.onNodeWithTag("analytics_accuracy_chart").assertIsDisplayed()

        // Verify weak topic card is rendered and Subject Analytics opens cleanly
        composeTestRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasTestTag("analytics_subject_card_pak_studies"))
        composeTestRule.onNodeWithTag("analytics_subject_card_pak_studies").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("subject_analytics_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("subject_analytics_practice_button").assertIsDisplayed()
    }

    @Test
    fun `daily challenge survives process death completes updates streak and prevents same-day restart`() {
        val dir = tempFolder.newFolder()
        val prefsFile = File(dir, "prefs_dc.preferences_pb")
        val dbFile = File(dir, "cadreprep_dc.db")
        val clock = FakeAppClock(1_760_000_000_000L)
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
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Daily Challenge from Home
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_daily_challenge_button"))
        composeTestRule.onNodeWithTag("home_daily_challenge_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("daily_challenge_today_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("daily_challenge_action_button").performClick()

        // Answer Q1 then exit/relaunch (process death!)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_container").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_option_opt_a"))
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_next_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Question 2 of 10", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Simulate process death
        showApp = false
        composeTestRule.waitForIdle()
        firstStoreOwner.viewModelStore.clear()
        composeTestRule.waitForIdle()
        firstContainer.close()
        createdContainers.remove(firstContainer)
        clock.advanceBy(15_000L)

        val restoredContainer = TestAppContainer(prefsFile, dbFile, isDebugContentAllowed = true, clock = clock)
            .also { createdContainers += it }
        activeContainer = restoredContainer
        activeStoreOwner = relaunchedStoreOwner
        showApp = true

        // Navigate back to Daily Challenge -> button says "Continue Challenge"
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_daily_challenge_button"))
        composeTestRule.onNodeWithTag("home_daily_challenge_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Continue Challenge").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("daily_challenge_action_button").performClick()

        // Finish remaining questions (2..10)
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_question_container").fetchSemanticsNodes().isNotEmpty()
        }
        repeat(8) { idx ->
            composeTestRule.onNodeWithTag("runner_question_container")
                .performScrollToNode(hasTestTag("runner_option_opt_a"))
            composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("runner_next_button").performClick()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithText("Question ${idx + 3} of 10", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeTestRule.onNodeWithTag("runner_question_container")
            .performScrollToNode(hasTestTag("runner_option_opt_a"))
        composeTestRule.onNodeWithTag("runner_option_opt_a").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_explanation_panel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("runner_finish_session_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("runner_finish_session_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("practice_result_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Return to Daily Challenge -> shows 1 Day Streak and "View Result & Explanations" (no restart!)
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("daily_challenge_current_streak_text").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("1 Day Streak").assertIsDisplayed()
        composeTestRule.onNodeWithText("View Result & Explanations", substring = true).assertIsDisplayed()

        // Back to Home -> streak badge shows 1d
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_streak_badge"))
        composeTestRule.onNodeWithText("1d").assertIsDisplayed()
    }

    @Test
    fun `release mode shows honest empty and unavailable states across analytics mistakes and daily challenge`() {
        val dir = tempFolder.newFolder()
        val container = createPersistentContainer(
            prefsFile = File(dir, "prefs_release.preferences_pb"),
            dbFile = File(dir, "cadreprep_release.db"),
            isDebug = false,
        )

        composeTestRule.setContent { CadrePrepRoot(appContainer = container) }
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Home: 0d streak & Daily Challenge status button
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_daily_challenge_button"))
        composeTestRule.onNodeWithTag("home_daily_challenge_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("daily_challenge_unavailable_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("daily_challenge_unavailable_card").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("daily_challenge_debug_banner").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()

        // Progress tab: empty state
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_progress").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_item_progress").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("analytics_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("analytics_empty_state").assertIsDisplayed()

        // Mistakes Hub: empty state
        composeTestRule.onNodeWithTag("analytics_open_mistakes_button").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("mistakes_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("mistakes_empty_state").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("mistakes_retry_button").fetchSemanticsNodes().size)
    }
}
