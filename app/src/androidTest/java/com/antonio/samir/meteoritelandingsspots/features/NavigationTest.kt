package com.antonio.samir.meteoritelandingsspots.features

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.TAG_ABOUT_BUTTON
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.TAG_BACK_BUTTON
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.TAG_METEORITE_DETAIL
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.TAG_SEARCH_BUTTON
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.TAG_SEARCH_FIELD
import com.antonio.samir.meteoritelandingsspots.features.about.TAG_ABOUT_SCREEN
import com.antonio.samir.meteoritelandingsspots.features.list.TAG_METEORITE_LIST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression test for the navigation flow, the part most likely to break silently: the app went
 * through Nav2 -> Nav3 -> per-entry ViewModel scoping with nothing guarding it.
 *
 * Runs against the real application graph rather than a Hilt test component, so it also covers
 * DI wiring, the Room migration and the prepopulated database.
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun awaitTag(tag: String, timeoutMillis: Long = 15_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitTagGone(tag: String, timeoutMillis: Long = 5_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    /** A system back press, delivered the way the platform delivers it to the Activity. */
    private fun pressSystemBack() {
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun listOpensDetailAndBackReturnsToTheList() {
        awaitTag(TAG_METEORITE_LIST)
        composeRule.onNodeWithTag(TAG_METEORITE_LIST).assertIsDisplayed()

        composeRule.onNodeWithTag(TAG_METEORITE_LIST).onChildren().onFirst().performClick()

        // The detail content rather than the map: a meteorite without recorded coordinates shows
        // a placeholder in the map's place, and which one comes first depends on the ordering.
        awaitTag(TAG_METEORITE_DETAIL, timeoutMillis = 20_000)
        composeRule.onNodeWithTag(TAG_BACK_BUTTON).performClick()

        awaitTag(TAG_METEORITE_LIST)
        composeRule.onNodeWithTag(TAG_METEORITE_LIST).assertIsDisplayed()
    }

    @Test
    fun searchOpensFromTheTopBar() {
        awaitTag(TAG_METEORITE_LIST)

        composeRule.onNodeWithTag(TAG_SEARCH_BUTTON).performClick()

        awaitTag(TAG_SEARCH_FIELD, timeoutMillis = 5_000)
        composeRule.onNodeWithTag(TAG_SEARCH_FIELD).assertIsDisplayed()
    }

    @Test
    fun systemBackClosesSearchInsteadOfLeavingTheApp() {
        awaitTag(TAG_METEORITE_LIST)
        composeRule.onNodeWithTag(TAG_SEARCH_BUTTON).performClick()
        awaitTag(TAG_SEARCH_FIELD, timeoutMillis = 5_000)

        pressSystemBack()

        awaitTagGone(TAG_SEARCH_FIELD)
        // Before the fix this back press finished the Activity from inside the search field.
        assertFalse(composeRule.activity.isFinishing)
        assertEquals(Lifecycle.State.RESUMED, composeRule.activity.lifecycle.currentState)
        composeRule.onNodeWithTag(TAG_SEARCH_BUTTON).assertIsDisplayed()
    }

    @Test
    fun aboutOpensFromTheTopBarAndBackReturnsToTheList() {
        awaitTag(TAG_METEORITE_LIST)

        composeRule.onNodeWithTag(TAG_ABOUT_BUTTON).performClick()

        awaitTag(TAG_ABOUT_SCREEN, timeoutMillis = 5_000)
        composeRule.onNodeWithTag(TAG_ABOUT_SCREEN).assertIsDisplayed()

        pressSystemBack()

        awaitTag(TAG_METEORITE_LIST)
        awaitTagGone(TAG_ABOUT_SCREEN)
        composeRule.onNodeWithTag(TAG_ABOUT_BUTTON).assertIsDisplayed()
    }
}
