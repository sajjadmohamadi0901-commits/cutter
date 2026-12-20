package com.mdfcut.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SheetPreviewRenderingTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun sheetPreviewShowsSummaryAndToolbarActionsWork() {
        val firstPart = Part(
            id = 1L,
            name = "Door",
            width = 600,
            height = 400,
            quantity = 1,
            label = "درب"
        )
        val secondPart = Part(
            id = 2L,
            name = "Side",
            width = 300,
            height = 400,
            quantity = 1,
            label = "پهلو"
        )
        val thirdPart = Part(
            id = 3L,
            name = "Shelf",
            width = 500,
            height = 400,
            quantity = 1,
            label = "طبقه"
        )
        val sheet = SheetResult(
            index = 1,
            placements = listOf(
                Placement(firstPart, 0, 0, 600, 400, false),
                Placement(secondPart, 600, 0, 300, 400, false),
                Placement(thirdPart, 900, 0, 500, 400, false)
            ),
            sheetWidth = 2440,
            sheetHeight = 1220,
            usedArea = 560000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 600.0, 0.0, 600.0, 1220.0, "Door")
            ),
            offcuts = listOf(Offcut(1400, 0, 1040, 1220))
        )

        composeRule.setContent {
            MaterialTheme {
                SheetPreview(
                    sheet = sheet,
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    showLabels = true,
                    unitSystem = MeasurementUnits.CM
                )
            }
        }

        composeRule.onNodeWithText("ورق 1").assertIsDisplayed()
        composeRule.onNodeWithText("3 قطعه").assertIsDisplayed()
        composeRule.onNodeWithText("1 پرت").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("بزرگ‌نمایی").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("کوچک‌نمایی").performClick()
        composeRule.onNodeWithContentDescription("نمایش ابعاد").performClick()
        composeRule.onNodeWithContentDescription("نمایش ابعاد").performClick()
        composeRule.onNodeWithContentDescription("چرخش ۹۰ درجه").performClick()
        composeRule.onNodeWithContentDescription("فعال‌سازی جابه‌جایی و بزرگ‌نمایی").performClick()
        composeRule.waitForIdle()
    }
}
