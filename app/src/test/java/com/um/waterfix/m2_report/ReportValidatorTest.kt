package com.um.waterfix.m2_report

import com.um.waterfix.core.Constants
import org.junit.Assert.*
import org.junit.Test

/** JUnit tests for M2 field validation; rules mirror firestore.rules. */
class ReportValidatorTest {

    private fun validInput(
        title: String = "Leaking pipe near library",
        category: String = Constants.CATEGORY_LEAKING_PIPE,
        severity: String = Constants.SEVERITY_HIGH,
        description: String = "Water is leaking steadily from the pipe beside the entrance.",
        latitude: Double? = Constants.UM_CENTER_LAT,
        longitude: Double? = Constants.UM_CENTER_LNG,
        hasPhoto: Boolean = true
    ) = ReportValidator.validate(
        title = title,
        category = category,
        severity = severity,
        description = description,
        latitude = latitude,
        longitude = longitude,
        hasPhoto = hasPhoto
    )

    @Test fun acceptsCompleteValidReport() {
        val result = validInput()
        assertTrue(result.isValid)
        assertTrue(result.errors.isEmpty())
    }

    @Test fun rejectsTitleShorterThanMinimumOrLongerThanMaximum() {
        val short = validInput(title = "ab")
        assertFalse(short.isValid)
        assertEquals("Title must be at least 3 characters", short.errors[ReportValidator.KEY_TITLE])

        val long = validInput(title = "x".repeat(ReportValidator.MAX_TITLE_LENGTH + 1))
        assertFalse(long.isValid)
        assertTrue(long.errors.containsKey(ReportValidator.KEY_TITLE))
    }

    @Test fun rejectsUnknownCategory() {
        val result = validInput(category = "Not a category")
        assertFalse(result.isValid)
        assertEquals("Choose a valid category", result.errors[ReportValidator.KEY_CATEGORY])
    }

    @Test fun rejectsUnknownSeverity() {
        val result = validInput(severity = "Urgent")
        assertFalse(result.isValid)
        assertEquals("Choose a valid severity", result.errors[ReportValidator.KEY_SEVERITY])
    }

    @Test fun descriptionLengthMatchesFirestoreRules() {
        val shortestAllowed = "a".repeat(ReportValidator.MIN_DESCRIPTION_LENGTH)
        assertTrue(validInput(description = shortestAllowed).isValid)

        val tooShort = validInput(description = "a".repeat(ReportValidator.MIN_DESCRIPTION_LENGTH - 1))
        assertFalse(tooShort.isValid)
        assertTrue(tooShort.errors.containsKey(ReportValidator.KEY_DESCRIPTION))

        val tooLong = validInput(description = "a".repeat(ReportValidator.MAX_DESCRIPTION_LENGTH + 1))
        assertFalse(tooLong.isValid)
        assertTrue(tooLong.errors.containsKey(ReportValidator.KEY_DESCRIPTION))
    }

    @Test fun requiresGpsFixAndRejectsZeroSentinel() {
        val missing = validInput(latitude = null, longitude = null)
        assertFalse(missing.isValid)
        assertTrue(missing.errors.containsKey(ReportValidator.KEY_LOCATION))

        val sentinel = validInput(latitude = 0.0, longitude = 0.0)
        assertFalse(sentinel.isValid)
        assertTrue(sentinel.errors.containsKey(ReportValidator.KEY_LOCATION))
    }

    @Test fun allowsValidCoordinatesOutsideCampus() {
        val result = validInput(latitude = 1.3521, longitude = 103.8198)
        assertTrue(result.isValid)
        assertTrue(result.errors.isEmpty())
    }

    @Test fun requiresPhotoEvidence() {
        val result = validInput(hasPhoto = false)
        assertFalse(result.isValid)
        assertEquals("A photo of the issue is required", result.errors[ReportValidator.KEY_PHOTO])
    }

    @Test fun reportsAllFieldErrorsAtOnce() {
        val result = ReportValidator.validate(
            title = "",
            category = "",
            severity = "",
            description = "",
            latitude = null,
            longitude = null,
            hasPhoto = false
        )
        assertFalse(result.isValid)
        assertEquals(6, result.errors.size)
    }
}
