package com.mdfcut.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class SheetPreviewRenderingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sheetPreviewShowsSummaryBandingAndToolbarActionsWork() {
        val firstPart = Part(
            id = 1L,
            name = "Door",
            width = 600,
            height = 400,
            quantity = 1,
            label = "درب",
            edgeTop = "PVC 1 mm",
            edgeLeft = "PVC 1 mm",
            edgeBandingConfigured = true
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
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "پیش‌نمایش نقشه برش",
                        color = Color(0xFF263238),
                        fontSize = 15.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    SheetPreview(
                        sheet = sheet,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        showLabels = true,
                        unitSystem = MeasurementUnits.CM,
                        showDimensions = true,
                        filledPanels = true,
                        showCutOrder = true,
                        showBandingMarkers = true
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("ورق 1").assertIsDisplayed()
        composeRule.onNodeWithText("3 قطعه").assertIsDisplayed()
        composeRule.onNodeWithText("1 پرت").assertIsDisplayed()
        composeRule.onNodeWithText("نوار PVC").assertIsDisplayed()

        // Save the real Compose rendering from the emulator so the preview can be reviewed.
        val screenshot = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val screenshotFile = File(context.filesDir, "mdfcut-sheet-preview.png")
        println("MDFCUT_SCREENSHOT_PACKAGE=${context.packageName}")
        FileOutputStream(screenshotFile).use { output ->
            check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "Could not encode sheet preview screenshot"
            }
        }
        println("MDFCUT_SCREENSHOT_BYTES=${screenshotFile.length()}")

        composeRule.onNodeWithContentDescription("نمایش تمام‌صفحه").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("بستن تمام‌صفحه").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("بزرگ‌نمایی").get(1).assertIsDisplayed().performClick()
        composeRule.onAllNodesWithContentDescription("کوچک‌نمایی").get(1).assertIsDisplayed().performClick()
        composeRule.onAllNodesWithContentDescription("نمایش ابعاد").get(1).performClick()
        composeRule.onAllNodesWithContentDescription("نمایش ابعاد").get(1).performClick()
        composeRule.onAllNodesWithContentDescription("چرخش ۹۰ درجه").get(1).performClick()
        composeRule.onAllNodesWithContentDescription("فعال‌سازی جابه‌جایی و بزرگ‌نمایی").get(1).performClick()
        composeRule.onNodeWithContentDescription("بستن تمام‌صفحه").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("نمایش تمام‌صفحه").assertIsDisplayed()
    }

    @Test
    fun increasingTextSizeChangesTheRenderedPanelLabelsAndDimensions() {
        val sheet = SheetResult(
            index = 1,
            placements = listOf(
                Placement(
                    Part(21L, "Door", 900, 600, 1, label = "درب"),
                    0, 0, 900, 600, false
                ),
                Placement(
                    Part(22L, "Side", 700, 600, 1, label = "پهلو"),
                    900, 0, 700, 600, false
                )
            ),
            sheetWidth = 2440,
            sheetHeight = 1220,
            usedArea = 960000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 900.0, 0.0, 900.0, 1220.0, "Door")
            ),
            offcuts = listOf(Offcut(1600, 0, 840, 1220))
        )

        composeRule.setContent {
            MaterialTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(8.dp)
                ) {
                    SheetPreview(
                        sheet = sheet,
                        modifier = Modifier.fillMaxWidth().height(520.dp),
                        showLabels = true,
                        unitSystem = MeasurementUnits.CM,
                        showDimensions = true,
                        filledPanels = true,
                        showCutOrder = true,
                        showBandingMarkers = true
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val before = composeRule.onRoot().captureToImage().asAndroidBitmap()
        composeRule.onNodeWithContentDescription("افزایش اندازه نوشته‌ها").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        val after = composeRule.onRoot().captureToImage().asAndroidBitmap()

        assertTrue(
            "A+ must visibly change the drawing, not only the toolbar control.",
            countDifferentPixels(before, after) > 20
        )
    }

    private fun countDifferentPixels(before: Bitmap, after: Bitmap): Int {
        if (before.width != after.width || before.height != after.height) return Int.MAX_VALUE
        var changed = 0
        for (y in 0 until before.height) {
            for (x in 0 until before.width) {
                if (before.getPixel(x, y) != after.getPixel(x, y)) changed++
            }
        }
        return changed
    }

    @Test
    fun fullScreenSheetUsesTheAvailablePhoneWidthAndHeight() {
        val sheet = SheetResult(
            index = 1,
            placements = listOf(
                Placement(
                    Part(31L, "Tall panel", 700, 1200, 1, label = "پهلو بلند"),
                    0, 0, 700, 1200, false
                ),
                Placement(
                    Part(32L, "Shelf", 900, 400, 1, label = "طبقه"),
                    700, 0, 900, 400, false
                )
            ),
            sheetWidth = 2800,
            sheetHeight = 2070,
            usedArea = 1200000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 700.0, 0.0, 700.0, 2070.0, "Tall panel")
            ),
            offcuts = listOf(Offcut(1600, 0, 1200, 2070))
        )

        composeRule.setContent {
            MaterialTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(8.dp)
                ) {
                    SheetPreview(
                        sheet = sheet,
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        unitSystem = MeasurementUnits.CM,
                        showDimensions = true,
                        filledPanels = true,
                        showCutOrder = true,
                        showBandingMarkers = true
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("نمایش تمام‌صفحه")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        val fullScreenBounds = composeRule
            .onNodeWithTag("mdfcut-fullscreen-sheet")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val displayMetrics = InstrumentationRegistry
            .getInstrumentation()
            .targetContext
            .resources
            .displayMetrics

        assertTrue(
            "Full-screen preview should use almost the whole available display width. " +
                "actual=" + fullScreenBounds.width + ", display=" + displayMetrics.widthPixels,
            fullScreenBounds.width >= displayMetrics.widthPixels * 0.95f
        )
        assertTrue(
            "Full-screen preview should use the available display height, not the embedded card height. " +
                "actual=" + fullScreenBounds.height + ", display=" + displayMetrics.heightPixels,
            fullScreenBounds.height >= displayMetrics.heightPixels * 0.75f
        )

        composeRule.onNodeWithContentDescription("بستن تمام‌صفحه")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun dedicatedResultsPageUsesAlmostTheWholeAvailablePhoneViewport() {
        val sheet = SheetResult(
            index = 1,
            placements = listOf(
                Placement(
                    Part(41L, "Tall side", 700, 1200, 1, label = "پهلو بلند"),
                    0, 0, 700, 1200, false
                ),
                Placement(
                    Part(42L, "Shelf", 900, 400, 1, label = "طبقه"),
                    700, 0, 900, 400, false
                )
            ),
            sheetWidth = 2800,
            sheetHeight = 2070,
            usedArea = 1200000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 700.0, 0.0, 700.0, 2070.0, "Tall side")
            ),
            offcuts = listOf(Offcut(1200, 400, 900, 1670))
        )
        val output = CuttingResult(listOf(sheet), emptyList(), 3)

        composeRule.setContent {
            MaterialTheme {
                FullScreenCuttingResultsPage(
                    output = output,
                    projectName = "Fullscreen test",
                    selectedSheetIndex = 0,
                    stackEqualLayouts = 2,
                    showLabels = true,
                    unitSystem = MeasurementUnits.CM,
                    decimalPlaces = 1,
                    fractionDenominator = 16,
                    showDimensions = true,
                    filledPanels = true,
                    showCutOrder = true,
                    showBandingMarkers = true,
                    bandingEnabled = false,
                    bandingDirection = "ALL",
                    offcutsSaved = false,
                    errorText = "",
                    modifier = Modifier.fillMaxSize(),
                    onExportImage = {},
                    onPrint = {},
                    onExportSvg = {},
                    onExportDxf = {},
                    onSaveOffcuts = {},
                    onExportExcel = {},
                    onStartWorkshop = {}
                )
            }
        }

        composeRule.waitForIdle()
        val bounds = composeRule
            .onNodeWithTag("mdfcut-dedicated-results")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val metrics = InstrumentationRegistry
            .getInstrumentation()
            .targetContext
            .resources
            .displayMetrics

        assertTrue(
            "Dedicated result screen should use almost all phone width. actual=" +
                bounds.width + ", display=" + metrics.widthPixels,
            bounds.width >= metrics.widthPixels * 0.95f
        )
        assertTrue(
            "Dedicated result screen should use almost all available phone height. actual=" +
                bounds.height + ", display=" + metrics.heightPixels,
            bounds.height >= metrics.heightPixels * 0.85f
        )
        composeRule.onNodeWithText("آمار").assertIsDisplayed()
        composeRule.onNodeWithText("ترتیب برش").assertIsDisplayed()
    }


    @Test
    fun sawPathsRemainVisibleWhenCutOrderNumbersAreDisabled() {
        val sheet = SheetResult(
            index = 1,
            placements = listOf(
                Placement(Part(901L, "Panel A", 500, 300, 1, false), 0, 0, 500, 300, false),
                Placement(Part(902L, "Panel B", 500, 300, 1, false), 500, 0, 500, 300, false)
            ),
            sheetWidth = 1000,
            sheetHeight = 600,
            usedArea = 300_000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 500.0, 0.0, 500.0, 600.0, "Panel A"),
                CutStep(2, CutAxis.HORIZONTAL, 0.0, 300.0, 1000.0, 300.0, "Panel A")
            ),
            offcuts = emptyList()
        )

        composeRule.setContent {
            MaterialTheme {
                SheetPreview(
                    sheet = sheet,
                    modifier = Modifier.fillMaxSize(),
                    showDimensions = false,
                    filledPanels = false,
                    showCutOrder = false
                )
            }
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onNodeWithTag("mdfcut-sheet-canvas")
            .assertIsDisplayed()
            .captureToImage()
            .asAndroidBitmap()
        var redPixels = 0
        var bluePixels = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val red = android.graphics.Color.red(pixel)
                val green = android.graphics.Color.green(pixel)
                val blue = android.graphics.Color.blue(pixel)
                if (red > 135 && red > green * 1.35 && red > blue * 1.2) redPixels++
                if (blue > 95 && blue > red * 1.2 && blue > green * 1.05) bluePixels++
            }
        }
        assertTrue("Vertical saw paths should stay visible without sequence numbers.", redPixels > 20)
        assertTrue("Horizontal saw paths should stay visible without sequence numbers.", bluePixels > 20)
    }

    @Test
    fun sharedCuttingImageIncludesTheDiagramStatisticsAndCutTable() {
        val sheet = SheetResult(
            index = 2,
            placements = listOf(
                Placement(Part(911L, "Door", 600, 400, 1, false, label = "درب"), 0, 0, 600, 400, false),
                Placement(Part(912L, "Side", 400, 400, 1, false, label = "پهلو"), 600, 0, 400, 400, false)
            ),
            sheetWidth = 1000,
            sheetHeight = 800,
            usedArea = 400_000L,
            cutSteps = listOf(
                CutStep(1, CutAxis.VERTICAL, 600.0, 0.0, 600.0, 800.0, "Door"),
                CutStep(2, CutAxis.HORIZONTAL, 0.0, 400.0, 600.0, 400.0, "Door")
            ),
            offcuts = listOf(Offcut(600, 400, 400, 400))
        )
        val bitmap = MdfCutPdfExporter.renderSheetImage(
            sheet, "Visual regression", MeasurementUnits.MM, 0, 16
        )
        try {
            assertEquals(1190, bitmap.width)
            assertTrue(
                "The shareable image should contain the drawing, statistics and cut table below it.",
                bitmap.height > 1700
            )
            var redPixels = 0
            var bluePixels = 0
            for (y in 0 until bitmap.height) {
                for (x in 0 until bitmap.width) {
                    val pixel = bitmap.getPixel(x, y)
                    val red = android.graphics.Color.red(pixel)
                    val green = android.graphics.Color.green(pixel)
                    val blue = android.graphics.Color.blue(pixel)
                    if (red > 135 && red > green * 1.35 && red > blue * 1.2) redPixels++
                    if (blue > 95 && blue > red * 1.2 && blue > green * 1.05) bluePixels++
                }
            }
            assertTrue("Exported image should show red vertical cut paths.", redPixels > 20)
            assertTrue("Exported image should show blue horizontal cut paths.", bluePixels > 20)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun savedStockQuantityCellIsEasyToTapAndOpensItsEditor() {
        val clicks = AtomicInteger(0)
        composeRule.setContent {
            MaterialTheme {
                StockInventoryBatchQuantityCell(
                    quantity = 1,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    testTag = "stock-quantity-cell-test",
                    onClick = { clicks.incrementAndGet() }
                )
            }
        }
        composeRule.onNodeWithTag("stock-quantity-cell-test")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, clicks.get())
    }

}
