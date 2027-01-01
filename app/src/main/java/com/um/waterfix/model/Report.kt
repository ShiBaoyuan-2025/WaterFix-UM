package com.um.waterfix.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.um.waterfix.core.Constants

/**
 * A water-facility issue report stored in Firestore at reports/{id}.
 *
 * Property names double as Firestore field names because MapActivity and
 * TrackingActivity read the documents by raw field name ("latitude",
 * "longitude", "category", "status", "severity", "description", "imageUrl",
 * "timestamp"). Renaming a property is a breaking change for those screens and
 * for firestore.rules.
 */
data class Report(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val title: String = "",
    val category: String = "",
    val severity: String = Constants.SEVERITY_MEDIUM,
    val description: String = "",
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val gpsAccuracyMeters: Double? = null,
    val isWithinUmCampus: Boolean = false,
    val imageUrl: String = "",
    val imageStoragePath: String = "",
    /** Base64-encoded compressed JPEG stored inline in the report document. */
    val imageBase64: String = "",
    val status: String = Constants.STATUS_PENDING,
    val timestamp: Timestamp? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // M3 AI suggestion (FR3.1-FR3.3); optional and always user-confirmed.
    val aiDepartment: String = "",
    val aiExplanation: String = "",
    val aiNeedsManualReview: Boolean = false
) {

    /**
     * Flattens the report into the map written by ReportRepository.
     *
     * @param serverTimestamp value stored in the "timestamp" field; defaults to
     *   [FieldValue.serverTimestamp] so clients cannot forge report times.
     *
     * Firestore rejects explicit nulls inside a map write, so optional fields
     * that are null (currently only [gpsAccuracyMeters]) are omitted rather than
     * written as null.
     */
    fun toFirestoreMap(serverTimestamp: Any = FieldValue.serverTimestamp()): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>(
            // NOTE: do not write "id" here. The document id is already the Firestore
            // document name; a stored "id" field conflicts with @DocumentId in M5's
            // WaterReport and makes Cloud Firestore's toObject() throw at runtime.
            "userId" to userId,
            "userName" to userName,
            "userEmail" to userEmail,
            "title" to title,
            "category" to category,
            "severity" to severity,
            "description" to description,
            "locationName" to locationName,
            "latitude" to latitude,
            "longitude" to longitude,
            "gpsAccuracyMeters" to gpsAccuracyMeters,
            "isWithinUmCampus" to isWithinUmCampus,
            "imageUrl" to imageUrl,
            "imageStoragePath" to imageStoragePath,
            "imageBase64" to imageBase64,
            "status" to status,
            "timestamp" to serverTimestamp,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt,
            "aiDepartment" to aiDepartment,
            "aiExplanation" to aiExplanation,
            "aiNeedsManualReview" to aiNeedsManualReview
        )
        map.values.removeAll { it == null }
        return map
    }
}
