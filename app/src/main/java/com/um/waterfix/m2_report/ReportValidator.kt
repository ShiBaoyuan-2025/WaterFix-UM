package com.um.waterfix.m2_report

import com.um.waterfix.core.Constants
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Outcome of validating a report form.
 *
 * [errors] is keyed by the `KEY_*` constants on [ReportValidator] so the UI can
 * attach each message to the matching input field.
 */
data class ValidationResult(
    val isValid: Boolean,
    val errors: Map<String, String> = emptyMap()
)

/**
 * Geographic helpers for Universiti Malaya.
 *
 * Deliberately free of Android framework imports so it can be unit-tested on a
 * plain JVM.
 */
object UmCampusBounds {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val DEG_TO_RAD = PI / 180.0

    /**
     * True when both values are finite, in their WGS-84 range and not the
     * "no fix" sentinel (0.0, 0.0).
     */
    fun isValidCoordinates(latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude < -90.0 || latitude > 90.0) return false
        if (longitude < -180.0 || longitude > 180.0) return false
        if (latitude == 0.0 && longitude == 0.0) return false
        return true
    }

    /** True when the coordinates are valid and inside the UM campus bounding box. */
    fun isWithinCampus(latitude: Double, longitude: Double): Boolean {
        if (!isValidCoordinates(latitude, longitude)) return false
        return latitude >= Constants.UM_MIN_LAT && latitude <= Constants.UM_MAX_LAT &&
            longitude >= Constants.UM_MIN_LNG && longitude <= Constants.UM_MAX_LNG
    }

    /** Haversine distance, in metres, from the UM campus centre. */
    fun distanceFromCampusCenterMeters(latitude: Double, longitude: Double): Double {
        val startLat = Constants.UM_CENTER_LAT * DEG_TO_RAD
        val endLat = latitude * DEG_TO_RAD
        val deltaLat = (latitude - Constants.UM_CENTER_LAT) * DEG_TO_RAD
        val deltaLng = (longitude - Constants.UM_CENTER_LNG) * DEG_TO_RAD

        val sinHalfLat = sin(deltaLat / 2.0)
        val sinHalfLng = sin(deltaLng / 2.0)
        val a = sinHalfLat * sinHalfLat +
            cos(startLat) * cos(endLat) * sinHalfLng * sinHalfLng
        return 2.0 * EARTH_RADIUS_METERS * asin(min(1.0, sqrt(a)))
    }
}

/**
 * Field-level validation for the report form.
 *
 * Pure Kotlin (no Android imports) so JUnit tests run on the JVM. The rules
 * mirror firestore.rules; keep the length limits in sync with that file.
 */
object ReportValidator {

    const val KEY_TITLE = "title"
    const val KEY_CATEGORY = "category"
    const val KEY_SEVERITY = "severity"
    const val KEY_DESCRIPTION = "description"
    const val KEY_LOCATION = "location"
    const val KEY_PHOTO = "photo"

    const val MIN_TITLE_LENGTH = 3
    const val MAX_TITLE_LENGTH = 80
    const val MIN_DESCRIPTION_LENGTH = 10
    const val MAX_DESCRIPTION_LENGTH = 500

    /**
     * Validates a report submission.
     *
     * A report is accepted when it has a 3..80 character title, a known category,
     * a known severity, a 10..500 character description, valid coordinates and a
     * photo. Being outside the campus bounding box is not an error: it is
     * recorded on the report as `isWithinUmCampus`.
     */
    fun validate(
        title: String,
        category: String,
        severity: String,
        description: String,
        latitude: Double?,
        longitude: Double?,
        hasPhoto: Boolean
    ): ValidationResult {
        val errors = linkedMapOf<String, String>()

        val cleanTitle = title.trim()
        when {
            cleanTitle.isEmpty() ->
                errors[KEY_TITLE] = "Title is required"
            cleanTitle.length < MIN_TITLE_LENGTH ->
                errors[KEY_TITLE] = "Title must be at least $MIN_TITLE_LENGTH characters"
            cleanTitle.length > MAX_TITLE_LENGTH ->
                errors[KEY_TITLE] = "Title must be at most $MAX_TITLE_LENGTH characters"
        }

        val cleanCategory = category.trim()
        when {
            cleanCategory.isEmpty() ->
                errors[KEY_CATEGORY] = "Category is required"
            cleanCategory !in Constants.REPORT_CATEGORIES ->
                errors[KEY_CATEGORY] = "Choose a valid category"
        }

        val cleanSeverity = severity.trim()
        when {
            cleanSeverity.isEmpty() ->
                errors[KEY_SEVERITY] = "Severity is required"
            cleanSeverity !in Constants.REPORT_SEVERITIES ->
                errors[KEY_SEVERITY] = "Choose a valid severity"
        }

        val cleanDescription = description.trim()
        when {
            cleanDescription.isEmpty() ->
                errors[KEY_DESCRIPTION] = "Description is required"
            cleanDescription.length < MIN_DESCRIPTION_LENGTH ->
                errors[KEY_DESCRIPTION] =
                    "Description must be at least $MIN_DESCRIPTION_LENGTH characters"
            cleanDescription.length > MAX_DESCRIPTION_LENGTH ->
                errors[KEY_DESCRIPTION] =
                    "Description must be at most $MAX_DESCRIPTION_LENGTH characters"
        }

        when {
            latitude == null || longitude == null ->
                errors[KEY_LOCATION] = "Location is required — enable GPS and try again"
            !UmCampusBounds.isValidCoordinates(latitude, longitude) ->
                errors[KEY_LOCATION] = "Location is invalid — wait for a GPS fix and try again"
        }

        if (!hasPhoto) {
            errors[KEY_PHOTO] = "A photo of the issue is required"
        }

        return ValidationResult(isValid = errors.isEmpty(), errors = errors)
    }
}
