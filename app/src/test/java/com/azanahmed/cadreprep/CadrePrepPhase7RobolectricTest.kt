package com.azanahmed.cadreprep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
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
import com.azanahmed.cadreprep.core.model.ThemeMode
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CadrePrepPhase7RobolectricTest {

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

    @Test
    fun `settings navigates to Membership screen showing permanent free guarantees and inactive Phase 7B purchases`() {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_600_000_000L)
        val container = TestAppContainer(
            prefsFile = File(dir, "prefs_p7.preferences_pb"),
            dbFile = File(dir, "cadreprep_p7.db"),
            isDebugContentAllowed = true,
            clock = clock,
        ).also { createdContainers += it }

        runBlocking {
            container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
            container.preferencesRepository.updateThemeMode(ThemeMode.LIGHT)
            container.seedImporter.ensureSeeded()
        }

        renderApp(container)

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_settings_button").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_membership_row"))
        composeTestRule.onNodeWithTag("settings_membership_row").performClick()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("membership_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("membership_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Free Core Plan Active").assertIsDisplayed()

        composeTestRule.onNodeWithTag("membership_list")
            .performScrollToNode(hasTestTag("membership_free_guarantee_card"))
        composeTestRule.onNodeWithTag("membership_free_guarantee_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("membership_list")
            .performScrollToNode(hasTestTag("membership_buy_cadreprep_supporter_monthly"))
        composeTestRule.onNodeWithTag("membership_buy_cadreprep_supporter_monthly")
            .assertIsDisplayed()
            .assertIsNotEnabled()

        composeTestRule.onNodeWithTag("membership_list")
            .performScrollToNode(hasTestTag("membership_ad_policy_card"))
        composeTestRule.onNodeWithTag("membership_ad_policy_card").assertIsDisplayed()
        composeTestRule.waitUntil(3_000) {
            composeTestRule.onAllNodesWithText("Ads Status: Disabled in Phase 7B (DISABLED_PHASE_7B)")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
