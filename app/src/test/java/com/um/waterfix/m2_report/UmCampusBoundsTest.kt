package com.um.waterfix.m2_report

import com.um.waterfix.core.Constants
import org.junit.Assert.*
import org.junit.Test

/** JUnit tests for UM campus coordinate checks and distance calculation. */
class UmCampusBoundsTest {

    @Test fun acceptsValidCoordinatesAndRejectsInvalidOnes() {
        assertTrue(UmCampusBounds.isValidCoordinates(Constants.UM_CENTER_LAT, Constants.UM_CENTER_LNG))
        assertFalse(UmCampusBounds.isValidCoordinates(0.0, 0.0))
        assertFalse(UmCampusBounds.isValidCoordinates(91.0, 101.0))
        assertFalse(UmCampusBounds.isValidCoordinates(3.0, 181.0))
        assertFalse(UmCampusBounds.isValidCoordinates(Double.NaN, 101.0))
        assertFalse(UmCampusBounds.isValidCoordinates(Double.POSITIVE_INFINITY, 101.0))
    }

    @Test fun campusCentreAndCornersAreInsideCampus() {
        assertTrue(UmCampusBounds.isWithinCampus(Constants.UM_CENTER_LAT, Constants.UM_CENTER_LNG))
        assertTrue(UmCampusBounds.isWithinCampus(Constants.UM_MIN_LAT, Constants.UM_MIN_LNG))
        assertTrue(UmCampusBounds.isWithinCampus(Constants.UM_MAX_LAT, Constants.UM_MAX_LNG))
    }

    @Test fun coordinatesOutsideBoundingBoxAreNotInsideCampus() {
        assertFalse(UmCampusBounds.isWithinCampus(1.3521, 103.8198))
        assertFalse(UmCampusBounds.isWithinCampus(0.0, 0.0))
        assertFalse(UmCampusBounds.isWithinCampus(Constants.UM_MAX_LAT + 0.01, Constants.UM_CENTER_LNG))
    }

    @Test fun distanceIsZeroAtCampusCentre() {
        assertEquals(
            0.0,
            UmCampusBounds.distanceFromCampusCenterMeters(
                Constants.UM_CENTER_LAT,
                Constants.UM_CENTER_LNG
            ),
            0.001
        )
    }

    @Test fun distanceGrowsForPointsAwayFromCampusCentre() {
        val oneDegreeNorth = UmCampusBounds.distanceFromCampusCenterMeters(
            Constants.UM_CENTER_LAT + 1.0,
            Constants.UM_CENTER_LNG
        )
        assertTrue(oneDegreeNorth > 110_000.0 && oneDegreeNorth < 112_000.0)
    }
}
