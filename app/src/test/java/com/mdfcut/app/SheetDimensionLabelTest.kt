package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun centimetreInputIsConvertedToMillimetresAndDisplayedWithoutScaleLoss() {
        val widthMm = requireNotNull(MeasurementUnits.toMillimetres("35", MeasurementUnits.CM))
        val heightMm = requireNotNull(MeasurementUnits.toMillimetres("55", MeasurementUnits.CM))
        assertEquals(350, widthMm)
        assertEquals(550, heightMm)
        assertEquals("35×55", MeasurementUnits.panelDimensionsLabel(widthMm, heightMm))
    }

    @Test fun sheetLengthAndWidthLabelsFollowAxesRatherThanWhicheverSideIsLonger() {
        val landscape = sheetDimensionDisplay(sheetLengthMm = 1200, sheetWidthMm = 2400)
        assertEquals(1200, landscape.horizontalMm)
        assertEquals(2400, landscape.verticalMm)
        assertEquals("طول", landscape.horizontalLabel)
        assertEquals("عرض", landscape.verticalLabel)

        val rotated = sheetDimensionDisplay(sheetLengthMm = 1200, sheetWidthMm = 2400, rotated90 = true)
        assertEquals(2400, rotated.horizontalMm)
        assertEquals(1200, rotated.verticalMm)
        assertEquals("عرض", rotated.horizontalLabel)
        assertEquals("طول", rotated.verticalLabel)
    }

    @Test fun zoomedSheetAndOuterDimensionsCanBothBePannedFullyIntoView() {
        val viewportWidth = 340f
        val viewportHeight = 240f
        val centered = sheetPreviewGeometry(
            viewportWidthPx = viewportWidth,
            viewportHeightPx = viewportHeight,
            sheetLengthMm = 2800,
            sheetWidthMm = 2070,
            zoom = 4f,
            labelScale = 1.15f,
            rotated90 = false,
            dimensionsVisible = true,
            panX = 0f,
            panY = 0f
        )
        assertTrue(centered.contentWidthPx > viewportWidth)
        assertTrue(centered.contentHeightPx > viewportHeight)

        val leftTop = sheetPreviewGeometry(
            viewportWidth, viewportHeight, 2800, 2070, 4f, 1.15f,
            false, true, 100_000f, 100_000f
        )
        assertEquals(0f, leftTop.originX, 0.05f)
        assertEquals(0f, leftTop.originY, 0.05f)

        val rightBottom = sheetPreviewGeometry(
            viewportWidth, viewportHeight, 2800, 2070, 4f, 1.15f,
            false, true, -100_000f, -100_000f
        )
        assertEquals(viewportWidth, rightBottom.originX + rightBottom.contentWidthPx, 0.05f)
        assertEquals(viewportHeight, rightBottom.originY + rightBottom.contentHeightPx, 0.05f)
    }

    @Test fun dimensionNumbersGrowWithZoomInsteadOfStoppingAtTheOldFixedMaximum() {
        val normal = previewPanelDimensionFontSize(42f, 30f, 1.15f)
        val zoomed = previewPanelDimensionFontSize(168f, 120f, 1.15f)
        assertTrue("Dimension labels should become larger as the panel is zoomed", zoomed > normal)
    }

    @Test fun panelDimensionsAreCombinedOnOneCompactLine() {
        assertEquals("279×207", MeasurementUnits.panelDimensionsLabel(2790, 2070))
        assertEquals("40.2×20.5", MeasurementUnits.panelDimensionsLabel(402, 205))
    }

    @Test fun removesTrailingZeroAndKeepsAtMostOneDecimal() {
        assertEquals("40", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.CM))
        assertEquals("279", MeasurementUnits.fromMillimetresForSheetLabel(2790, MeasurementUnits.CM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.CM))
        assertEquals("40.5", MeasurementUnits.fromMillimetresForSheetLabel(405, MeasurementUnits.CM))
        assertEquals("40.3", MeasurementUnits.fromMillimetresForSheetLabel(403, MeasurementUnits.CM))
        assertEquals("0.1", MeasurementUnits.fromMillimetresForSheetLabel(1, MeasurementUnits.CM))
    }

    @Test fun alwaysUsesCentimetresRegardlessOfSelectedAppUnit() {
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.MM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES_FRAC))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.FEET_INCHES))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.FEET_INCHES_FRAC))
    }
}
