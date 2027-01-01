package com.um.waterfix.core

/**
 * Shared identifiers, enum-like string values and tuning parameters used across
 * all WaterFix modules.
 *
 * The status, category and severity strings are persisted in Firestore and are
 * mirrored by firestore.rules / storage.rules and by MapActivity/TrackingActivity.
 * Change a value here only together with those files.
 */
object Constants {

    // ---------------------------------------------------------------- Firestore
    const val COLLECTION_USERS = "users"
    const val COLLECTION_REPORTS = "reports"

    // ------------------------------------------------------- Firebase Storage
    const val STORAGE_REPORTS_PATH = "reports"

    // ------------------------------------------------------------------- Roles
    const val ROLE_STUDENT = "student"
    const val ROLE_STAFF = "staff"
    const val ROLE_JPPHB = "jpphb"
    const val ROLE_ADMIN = "admin"

    // ---------------------------------------------------------------- Statuses
    const val STATUS_PENDING = "Pending"
    const val STATUS_IN_PROGRESS = "In Progress"
    const val STATUS_RESOLVED = "Resolved"

    val ALL_STATUSES = listOf(STATUS_PENDING, STATUS_IN_PROGRESS, STATUS_RESOLVED)

    // -------------------------------------------------------------- Categories
    const val CATEGORY_LEAKING_PIPE = "Leaking Pipe"
    const val CATEGORY_BROKEN_FAUCET = "Broken Faucet"
    const val CATEGORY_WATER_COOLER = "Water Cooler Malfunction"
    const val CATEGORY_DRAINAGE = "Drainage / Flooding"
    const val CATEGORY_LAKE_POLLUTION = "Lake / Stream Pollution"
    const val CATEGORY_OTHER = "Other"

    val REPORT_CATEGORIES = listOf(
        CATEGORY_LEAKING_PIPE,
        CATEGORY_BROKEN_FAUCET,
        CATEGORY_WATER_COOLER,
        CATEGORY_DRAINAGE,
        CATEGORY_LAKE_POLLUTION,
        CATEGORY_OTHER
    )

    // -------------------------------------------------------------- Severities
    const val SEVERITY_LOW = "Low"
    const val SEVERITY_MEDIUM = "Medium"
    const val SEVERITY_HIGH = "High"
    const val SEVERITY_CRITICAL = "Critical"

    val REPORT_SEVERITIES = listOf(SEVERITY_LOW, SEVERITY_MEDIUM, SEVERITY_HIGH, SEVERITY_CRITICAL)

    // -------------------------------------------------------- UM campus bounds
    /** Centre of Universiti Malaya, Kuala Lumpur. */
    const val UM_CENTER_LAT = 3.1209
    const val UM_CENTER_LNG = 101.6538

    /** Approximate bounding box used to flag reports as on/off campus. */
    const val UM_MIN_LAT = 3.1120
    const val UM_MAX_LAT = 3.1330
    const val UM_MIN_LNG = 101.6440
    const val UM_MAX_LNG = 101.6640

    // ------------------------------------------------------------ Image limits
    /** Longest edge, in pixels, after down-scaling a captured photo. */
    const val MAX_IMAGE_DIMENSION_PX = 1280

    /** JPEG compression quality (0..100) used when re-encoding a photo. */
    const val JPEG_QUALITY = 80

    /** Maximum accepted upload size: 5 MB, matching storage.rules. */
    const val MAX_IMAGE_SIZE_BYTES = 5L * 1024L * 1024L

    /**
     * Maximum compressed JPEG size for inline storage in the report document
     * (base64 in Firestore, must stay well below the 1 MiB document limit).
     */
    const val MAX_INLINE_IMAGE_BYTES = 600_000

    // -------------------------------------------------------------- Extras
    const val EXTRA_REPORT_ID = "REPORT_ID"
}
