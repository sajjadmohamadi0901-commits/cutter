package com.mdfcut.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorCutExporterTest {
    private fun sampleSheet(): SheetResult = SheetResult(
        index = 2,
        placements = listOf(
            Placement(
                Part(1, "Door", 600, 400, 1, label = "Door & <A>"),
                0, 0, 600, 400, false
            )
        ),
        sheetWidth = 1000,
        sheetHeight = 800,
        usedArea = 240000,
        cutSteps = listOf(
            CutStep(1, CutAxis.VERTICAL, 601.5, 0.0, 601.5, 800.0, "Door")
        ),
        offcuts = listOf(Offcut(605, 0, 395, 800))
    )

    @Test fun svgUsesMillimetreCoordinatesAndEscapesPanelLabels() {
        val svg = VectorCutExporter.svgDocument(sampleSheet(), "Kitchen & bath")
        assertTrue(svg.contains("width=\"1000mm\""))
        assertTrue(svg.contains("height=\"800mm\""))
        assertTrue(svg.contains("id=\"offcuts\""))
        assertTrue(svg.contains("id=\"cut-lines\""))
        assertTrue(svg.contains("Door &amp; &lt;A&gt;"))
        assertTrue(svg.contains("Kitchen &amp; bath"))
    }

    @Test fun svgAndDxfIncludeSubtleCentimetreDimensionsForReusableOffcuts() {
        val sheet = sampleSheet()
        val svg = VectorCutExporter.svgDocument(sheet)
        val dxf = VectorCutExporter.dxfDocument(sheet)

        assertTrue(svg.contains("id=\"offcut-labels\""))
        assertTrue(svg.contains("#949da2"))
        assertTrue(svg.contains("39.5×80"))
        assertTrue(dxf.contains("OFFCUT_LABELS"))
        assertTrue(dxf.contains("39.5 x 80 cm"))
    }

    @Test fun svgAndDxfUseTheSelectedUnitAndMarkBandedPanelEdges() {
        val bandedSheet = sampleSheet().copy(
            placements = listOf(
                Placement(
                    Part(
                        1,
                        "Banded door",
                        600,
                        400,
                        1,
                        label = "Door",
                        edgeTop = "PVC 1 mm",
                        edgeRight = "ABS 2 mm"
                    ),
                    0,
                    0,
                    600,
                    400,
                    false
                )
            )
        )

        val svg = VectorCutExporter.svgDocument(
            bandedSheet,
            unit = MeasurementUnits.MM
        )
        val dxf = VectorCutExporter.dxfDocument(
            bandedSheet,
            unit = MeasurementUnits.MM
        )

        assertTrue(svg.contains("id=\"panel-dimensions\""))
        assertTrue(svg.contains("id=\"edge-banding\""))
        assertTrue(svg.contains("stroke=\"#35458A\""))
        assertTrue(svg.contains("stroke-dasharray=\"6 4\""))
        assertTrue(svg.contains("fill=\"#D5E7F0\""))
        assertTrue(dxf.contains("2\nBANDING\n70\n0\n62\n5\n6\nCONTINUOUS"))
        assertTrue(svg.contains(">600</text>"))
        assertTrue(svg.contains(">400</text>"))
        assertTrue(dxf.contains("BANDING"))
        assertTrue(dxf.contains("DIMENSIONS"))
        assertTrue(dxf.contains("395 x 800 mm"))
    }

    @Test fun svgAndDxfDoNotInventPNumberLabels() {
        val noLabelSheet = sampleSheet().copy(
            placements = listOf(
                Placement(Part(9, "Shelf", 300, 200, 1, label = ""), 0, 0, 300, 200, false),
                Placement(Part(10, "Door", 300, 200, 1, label = "P1"), 300, 0, 300, 200, false)
            )
        )
        val svg = VectorCutExporter.svgDocument(noLabelSheet)
        val dxf = VectorCutExporter.dxfDocument(noLabelSheet)
        assertFalse(svg.contains(">P1</text>"))
        assertFalse(svg.contains(">P2</text>"))
        assertFalse(dxf.contains("P1"))
        assertFalse(dxf.contains("P2"))
    }

    @Test fun dxfIsR12AndContainsSeparateLayersForPanelsOffcutsAndCuts() {
        val dxf = VectorCutExporter.dxfDocument(sampleSheet(), "Kitchen")
        assertTrue(dxf.contains("AC1009"))
        assertTrue(dxf.contains("SHEET"))
        assertTrue(dxf.contains("PANELS"))
        assertTrue(dxf.contains("OFFCUTS"))
        assertTrue(dxf.contains("CUTS"))
        assertTrue(dxf.contains("LABELS"))
        assertTrue(dxf.endsWith("0\nEOF\n"))
    }
}
