package com.mdfcut.app

import android.os.SystemClock
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MdfCutThousandPieceStressTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun calculatesOneThousandDecimalDimensionPanelsWithoutUiFreeze() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = LocalProjectStore(context)
        val testProjectId = "android-stress-1000-decimal"

        // Load 1,000 independently editable rows. All sizes have one decimal centimetre.
        // This deliberately stresses both the long input table and the cutting engine.
        val parts = (0 until 1_000).map { index ->
            val widthMm = 301 + (index * 37 % 18) * 10 // 30.1–47.1 cm
            val heightMm = 221 + (index * 53 % 15) * 10 // 22.1–36.1 cm
            Part(
                id = 200_000L + index,
                name = "قطعه ${index + 1}",
                width = widthMm,
                height = heightMm,
                quantity = 1,
                canRotate = true,
                label = "P${index + 1}",
                material = "MDF"
            )
        }
        assertTrue("Stress input must contain 1,000 rows and physical parts",
            parts.size == 1_000 && parts.sumOf { it.quantity } == 1_000)
        assertTrue("Every stress size must retain a decimal centimetre value",
            parts.all { it.width % 10 != 0 && it.height % 10 != 0 })

        try {
            store.deleteProject(testProjectId)
            store.deleteAllOffcuts()
            store.saveProject(
                MdfProject(
                    id = testProjectId,
                    name = "تست فشار ۱۰۰۰ قطعه اعشاری",
                    parts = parts,
                    unitSystem = MeasurementUnits.CM,
                    languageCode = "fa",
                    showPanelLabels = false,
                    considerMaterials = false,
                    considerThickness = false,
                    onlyOneStockSheet = false,
                    optimizationPriority = 0
                )
            )
            // Same rectangular stock contract as the inventory screen: Width in widthMm,
            // Length in heightMm. A generous inventory ensures the test measures packing,
            // not an intentionally exhausted stock list.
            store.saveOffcuts(
                (0 until 80).map { index ->
                    StoredOffcut(
                        id = "stress-sheet-${index}",
                        widthMm = 2_070,
                        heightMm = 2_800,
                        material = "MDF",
                        thicknessMm = 16,
                        grainDirection = "UNKNOWN",
                        sourceProjectId = testProjectId,
                        label = "Stress sheet ${index + 1}"
                    )
                }
            )

            // Reload the real screen from persistent storage, then trigger the normal
            // Calculate action. Optimization runs on Dispatchers.Default in production.
            composeRule.activityRule.scenario.recreate()
            composeRule.waitUntil(120_000) {
                runCatching {
                    composeRule.onNodeWithTag("parts-rows-list")
                        .performScrollToNode(hasTestTag("parts-length-999"))
                    composeRule.onNodeWithTag("parts-length-999").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeRule.onNodeWithTag("parts-rows-list")
                .performScrollToNode(hasTestTag("parts-length-999"))
            composeRule.onNodeWithTag("parts-length-999").assertExists()

            val startedAt = SystemClock.elapsedRealtime()
            composeRule.onNodeWithContentDescription("محاسبه").performClick()

            composeRule.waitUntil(180_000) {
                runCatching {
                    composeRule.onNodeWithText("آمار کلی", substring = true).assertExists()
                    true
                }.getOrDefault(false)
            }
            composeRule.onNodeWithText("آمار کلی", substring = true).assertExists()
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt

            // A 3-minute upper bound makes a severe hang or ANR-style stall fail CI.
            assertTrue("1,000-piece calculation exceeded 180 seconds: ${elapsedMs} ms",
                elapsedMs < 180_000L)
            composeRule.onNodeWithText("تعداد قطعات برش‌خورده", substring = true)
                .assertExists()
            composeRule.onNodeWithText("1000").assertExists()
            composeRule.onNodeWithText("قطعات جا نشده", substring = true)
                .assertDoesNotExist()
        } finally {
            store.deleteProject(testProjectId)
            store.deleteAllOffcuts()
        }
    }
}
