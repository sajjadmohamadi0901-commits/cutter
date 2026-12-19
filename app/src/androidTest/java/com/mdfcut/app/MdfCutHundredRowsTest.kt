package com.mdfcut.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MdfCutHundredRowsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun replaceCell(tag: String, value: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
    }

    @Test
    fun appAcceptsOneHundredDifferentPartRowsAndRendersTheOptimizationResult() {
        composeRule.waitForIdle()

        // Start from a clean cutting job on the emulator.
        composeRule.onNodeWithContentDescription("منوی جدول").performScrollTo().performClick()
        composeRule.onNodeWithText("حذف همه قطعات").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("منوی موجودی").performScrollTo().performClick()
        composeRule.onNodeWithText("حذف همه موجودی").performClick()
        composeRule.waitForIdle()

        // Enter 100 independent, realistic cabinet panels in centimetres.
        // Completing each final row exercises the table's automatic row expansion.
        repeat(100) { index ->
            val lengthCm = 38 + (index * 7 % 38)
            val widthCm = 25 + (index * 11 % 35)
            replaceCell("parts-length-$index", lengthCm.toString())
            replaceCell("parts-width-$index", widthCm.toString())
            replaceCell("parts-quantity-$index", "1")
        }

        // When the optional thickness filter is enabled, enter the thickness explicitly
        // instead of relying on an empty/default value.
        if (composeRule.onAllNodesWithTag("parts-thickness-0").fetchSemanticsNodes().isNotEmpty()) {
            repeat(100) { index -> replaceCell("parts-thickness-$index", "16") }
        }

        // Add 30 sheets of 280 × 207 cm stock. The app must convert these to
        // 2800 × 2070 mm on the optimizer's horizontal Length / vertical Width axes.
        replaceCell("stock-length-0", "280")
        replaceCell("stock-width-0", "207")
        if (composeRule.onAllNodesWithTag("stock-thickness-0").fetchSemanticsNodes().isNotEmpty()) {
            replaceCell("stock-thickness-0", "16")
        }
        replaceCell("stock-quantity-0", "30")
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("محاسبه").performClick()

        composeRule.waitUntil(180_000) {
            composeRule.onAllNodesWithText("نتیجه برش", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("طول: 280   عرض: 207").performScrollTo().assertExists()
        composeRule.onNodeWithText("تعداد قطعات برش‌خورده", substring = true)
            .performScrollTo().assertExists()
        composeRule.onNodeWithText("100").assertExists()
        composeRule.onNodeWithText("قطعات جا نشده", substring = true).assertDoesNotExist()

        val controlsBounds = composeRule.onNodeWithTag("sheet-preview-controls")
            .fetchSemanticsNode().boundsInRoot
        val canvasBounds = composeRule.onNodeWithTag("sheet-preview-canvas")
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Zoom controls must stay above the sheet drawing", controlsBounds.bottom < canvasBounds.top)
        composeRule.onNodeWithContentDescription("بزرگ‌نمایی").performClick()
        composeRule.onNodeWithContentDescription("بازنشانی نمایش").assertExists()
    }
}
