package com.azanahmed.cadreprep

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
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
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.model.ThemeMode
import java.io.File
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
class CadrePrepAppRobolectricTest {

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

    private fun createContainer(): TestAppContainer =
        TestAppContainer(File(tempFolder.newFolder(), "cadreprep_test.preferences_pb"))
            .also { createdContainers += it }

    @Test
    fun `application context exposes CadrePrep brand name and package id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CadrePrep", context.getString(R.string.app_name))
        assertEquals("com.azanahmed.cadreprep", context.packageName)
    }

    @Test
    fun `first launch onboarding completes persists preferences and opens home without fake stats`() {
        val container = createContainer()

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("CadrePrep").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Step 1: Welcome + non-affiliation disclaimer
        composeTestRule.onNodeWithText("CadrePrep").assertIsDisplayed()
        composeTestRule.onNodeWithText("Prepare with purpose.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_disclaimer_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: Select FPSC and GB Recruitment
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("onboarding_exam_option_fpsc").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("onboarding_exam_option_fpsc").performClick()
        composeTestRule.onNodeWithTag("onboarding_exam_option_gb_recruitment").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 3: Select 30 questions/day and Start Preparing
        composeTestRule.onNodeWithTag("onboarding_goal_chip_30").performClick()
        composeTestRule.onNodeWithTag("onboarding_start_preparing_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Verify Home dashboard displays zero-data state and pinned exams
        composeTestRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_selected_exam_fpsc").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_selected_exam_gb_recruitment").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("0 of 30 questions today"))
        composeTestRule.onNodeWithText("0 of 30 questions today").assertIsDisplayed()

        // Verify persistence in DataStore
        val saved = runBlocking { container.preferencesRepository.userPreferences.first() }
        assertTrue(saved.onboardingCompleted)
        assertEquals(setOf("fpsc", "gb_recruitment"), saved.selectedExamIds)
        assertEquals(30, saved.dailyQuestionTarget)
    }

    @Test
    fun `completed onboarding skips directly to home on relaunch and navigates across all 5 tabs`() {
        val container = createContainer()
        runBlocking {
            container.preferencesRepository.completeOnboarding(
                selectedExamIds = setOf("ppsc"),
                dailyQuestionTarget = 20,
            )
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("bottom_navigation_bar").fetchSemanticsNodes().isNotEmpty()
        }

        // Should land directly on Home with Bottom Navigation Bar
        composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_item_home").assertIsSelected()

        // Practice Hub
        composeTestRule.onNodeWithTag("nav_item_practice").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_practice").assertIsSelected()
        composeTestRule.onNodeWithTag("practice_hub_screen").assertIsDisplayed()

        // Mocks Hub
        composeTestRule.onNodeWithTag("nav_item_mocks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_mocks").assertIsSelected()
        composeTestRule.onNodeWithTag("mock_hub_screen").assertIsDisplayed()

        // Progress / Analytics Overview
        composeTestRule.onNodeWithTag("nav_item_progress").performClick()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("analytics_overview_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_item_progress").assertIsSelected()
        composeTestRule.onNodeWithTag("analytics_overview_screen").assertIsDisplayed()

        // Navigate to Exams tab
        composeTestRule.onNodeWithTag("nav_item_exams").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_exams").assertIsSelected()
        composeTestRule.onNodeWithTag("directory_search_input").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w900dp-h800dp")
    fun `expanded layout uses NavigationRail and preserves selected navigation state`() {
        val container = createContainer()
        runBlocking {
            container.preferencesRepository.completeOnboarding(emptySet(), 20)
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("side_navigation_rail").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("side_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_item_home").assertIsSelected()

        composeTestRule.onNodeWithTag("nav_item_exams").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_exams").assertIsSelected()
        composeTestRule.onNodeWithTag("directory_search_input").assertIsDisplayed()
    }

    @Test
    fun `directory search category filtering and detail navigation work accurately`() {
        val container = createContainer()
        runBlocking {
            container.preferencesRepository.completeOnboarding(emptySet(), 20)
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("nav_item_exams").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("nav_item_exams").performClick()
        composeTestRule.waitForIdle()

        // Filter by Testing Agencies -> NTS and ETEA visible
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("directory_results_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("category_chip_TESTING_AGENCIES").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("authority_card_nts").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("authority_card_nts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("directory_results_list")
            .performScrollToNode(hasTestTag("authority_card_etea"))
        composeTestRule.onNodeWithTag("authority_card_etea").assertIsDisplayed()

        // Search query yields empty state then clears
        composeTestRule.onNodeWithTag("directory_search_input").performTextInput("zzzzz")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("directory_empty_search").assertIsDisplayed()

        composeTestRule.onNodeWithTag("directory_clear_filters_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to GB Recruitment detail screen and verify unverified notice
        composeTestRule.onNodeWithTag("directory_results_list")
            .performScrollToNode(hasTestTag("authority_card_gb_recruitment"))
        composeTestRule.onNodeWithTag("authority_card_gb_recruitment").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("authority_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("authority_pattern_notice").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "Examination pattern information will be added after official-source verification.",
        ).assertIsDisplayed()
    }

    @Test
    fun `settings screen updates theme mode and daily goal in DataStore`() {
        val container = createContainer()
        runBlocking {
            container.preferencesRepository.completeOnboarding(emptySet(), 20)
        }

        composeTestRule.setContent {
            CadrePrepRoot(appContainer = container)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("home_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("theme_option_DARK").performClick()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_goal_50"))
        composeTestRule.onNodeWithTag("settings_goal_50").performClick()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_disclaimer_banner"))
        composeTestRule.onNodeWithTag("settings_disclaimer_banner").assertIsDisplayed()
        composeTestRule.waitForIdle()

        val updated = runBlocking { container.preferencesRepository.userPreferences.first() }
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertEquals(50, updated.dailyQuestionTarget)
    }
}
