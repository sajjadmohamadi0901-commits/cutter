package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SupportedUnitsTest {
    @Test fun newProjectsDefaultToCentimetres() {
        assertEquals(MeasurementUnits.CM, MdfProject(id = "new", name = "New project").unitSystem)
    }

    @Test fun onlySimpleUnitsAreOffered() {
        assertEquals(listOf(MeasurementUnits.GENERIC, MeasurementUnits.MM, MeasurementUnits.CM), MeasurementUnits.options.map { it.id })
    }

    @Test fun legacyInchProjectsFallBackToMillimetres() {
        assertEquals(MeasurementUnits.MM, MeasurementUnits.supportedUnit(MeasurementUnits.INCHES))
        assertEquals(MeasurementUnits.MM, MeasurementUnits.supportedUnit(MeasurementUnits.FEET_INCHES_FRAC))
        assertEquals(MeasurementUnits.CM, MeasurementUnits.supportedUnit(MeasurementUnits.CM))
    }
}
