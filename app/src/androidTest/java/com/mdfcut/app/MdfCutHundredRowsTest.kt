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
import androidx.compose.ui.test.performScrollToIndex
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
        val cell = composeRule.onNodeWithTag(tag)
        if (tag.startsWith("parts-")) {
            val rowIndex = tag.substringAfterLast('-').toInt()
            composeRule.onNodeWithTag("parts-rows-list").performScrollToIndex(rowIndex)
        } else {
            cell.performScrollTo()
        }
        composeRule.onNodeWithTag(tag).performTextReplacement(value)
    }

    @Test
    fun appProcessesOneThousandDecimalSizedPanelsWithoutFreezing() {
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("منوی جدول").performScrollTo().performClick()
        composeRule.onNodeWithText("حذف همه قطعات").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("منوی موجودی").performScrollTo().performClick()
        composeRule.onNodeWithText("حذف همه موجودی").performClick()
        composeRule.waitForIdle()

        val entryStartedAt = android.os.SystemClock.elapsedRealtime()

        // 20 different decimal-size rows × 50 pieces = exactly 1,000 physical panels.
        repeat(20) { index ->
            val lengthTenths = 241 + index * 5
            val widthTenths = 132 + (index % 10) * 6 + (index / 10) * 3
            val length = "${lengthTenths / 10}.${lengthTenths % 10}"
            val width = "${widthTenths / 10}.${widthTenths % 10}"
            replaceCell("parts-length-$index", length)
            replaceCell("parts-width-$index", width)
            replaceCell("parts-quantity-$index", "50")
        }

        if (composeRule.onAllNodesWithTag("parts-thickness-0").fetchSemanticsNodes().isNotEmpty()) {
            repeat(20) { index -> replaceCell("parts-thickness-$index", "16") }
        }

        // 30 sheets provide enough reserve stock for this stress workload.
        replaceCell("stock-length-0", "280")
        replaceCell("stock-width-0", "207")
        if (composeRule.onAllNodesWithTag("stock-thickness-0").fetchSemanticsNodes().isNotEmpty()) {
            replaceCell("stock-thickness-0", "16")
        }
        replaceCell("stock-quantity-0", "30")
        composeRule.waitForIdle()
        val entryDurationMs = android.os.SystemClock.elapsedRealtime() - entryStartedAt

        val calculationStartedAt = android.os.SystemClock.elapsedRealtime()
        composeRule.onNodeWithContentDescription("محاسبه").performClick()

        // A main-thread freeze/ANR or an optimizer stall will fail this bounded wait.
        composeRule.waitUntil(240_000) {
            composeRule.onAllNodesWithText("نتیجه برش", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val calculationDurationMs = android.os.SystemClock.elapsedRealtime() - calculationStartedAt

        composeRule.onNodeWithText("تعداد قطعات برش‌خورده", substring = true)
            .performScrollTo().assertExists()
        composeRule.onNodeWithText("1000").assertExists()
        composeRule.onNodeWithText("قطعات جا نشده", substring = true).assertDoesNotExist()

        // The app must remain interactive after the large calculation completes.
        composeRule.onNodeWithContentDescription("بزرگ‌نمایی").performClick()
        composeRule.onNodeWithContentDescription("بازنشانی نمایش").assertExists()

        println("MDFCUT_1000_STRESS entry_ms=$entryDurationMs calculation_ms=$calculationDurationMs pieces=1000 decimal=true")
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
