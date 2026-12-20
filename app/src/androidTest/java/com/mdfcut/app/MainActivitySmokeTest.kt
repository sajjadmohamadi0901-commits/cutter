package com.mdfcut.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchShowsPrimaryCuttingSections() {
        composeRule.onNodeWithText("MDFCut").assertIsDisplayed()
        composeRule.onNodeWithText("صفحه‌ها", substring = true).assertExists()
        assertTrue(composeRule.onAllNodesWithText("موجودی", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("گزینه‌ها", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("گزینه‌های نقشه", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun partsTableMenuAddsAnotherEditableRow() {
        composeRule.waitForIdle()
        val editorsBefore = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size

        composeRule.onNodeWithContentDescription("منوی جدول").performClick()
        composeRule.onNodeWithText("افزودن ردیف").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val editorsAfter = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
        assertTrue(
            "Adding a parts row should add editable table cells (before=$editorsBefore, after=$editorsAfter)",
            editorsAfter > editorsBefore
        )
    }

    @Test
    fun stockInventoryMenuAddsAnotherEditableRow() {
        composeRule.waitForIdle()
        val editorsBefore = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size

        composeRule.onNodeWithContentDescription("منوی موجودی").performScrollTo().performClick()
        composeRule.onNodeWithText("افزودن ردیف موجودی").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val editorsAfter = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
        assertTrue(
            "Adding a stock row should add editable inventory cells (before=$editorsBefore, after=$editorsAfter)",
            editorsAfter > editorsBefore
        )
    }
    @Test
    fun emptyOptionalCellsDoNotShowDefaultWordsOrDashes() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مواد را در نظر بگیرد").performScrollTo().performClick()
        composeRule.onNodeWithText("ضخامت را در نظر بگیرد").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithText("MDF").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("16").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("—").fetchSemanticsNodes().isEmpty())
    }

}
