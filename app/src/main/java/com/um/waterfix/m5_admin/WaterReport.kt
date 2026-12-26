package com.um.waterfix.m5_admin

import com.google.firebase.firestore.DocumentId
import com.um.waterfix.core.Constants

/**
 * Firestore model for water facility reports used by the M5 admin dashboard.
 * Collection: "reports"
 *
 * Field names mirror the shared M2/M4 schema (model/Report.kt + Constants.kt):
 * userId, userName, title, description, category, locationName, latitude,
 * longitude, imageUrl, status, severity, createdAt, updatedAt, resolvedAt.
 * M5-only fields: assignedTo, adminNotes.
 */
data class WaterReport(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = Constants.CATEGORY_OTHER,
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val imageUrl: String = "",
    val status: String = Constants.STATUS_PENDING,
    val severity: String = Constants.SEVERITY_MEDIUM,
    val assignedTo: String = "",
    val adminNotes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
) {
    companion object {
        const val COLLECTION = "reports"

        const val STATUS_PENDING = Constants.STATUS_PENDING
        const val STATUS_IN_PROGRESS = Constants.STATUS_IN_PROGRESS
        const val STATUS_RESOLVED = Constants.STATUS_RESOLVED

        const val SEVERITY_LOW = Constants.SEVERITY_LOW
        const val SEVERITY_MEDIUM = Constants.SEVERITY_MEDIUM
        const val SEVERITY_HIGH = Constants.SEVERITY_HIGH
        const val SEVERITY_CRITICAL = Constants.SEVERITY_CRITICAL

        const val CATEGORY_OTHER = Constants.CATEGORY_OTHER

        val ALL_STATUSES = Constants.ALL_STATUSES
        val ALL_SEVERITIES = Constants.REPORT_SEVERITIES
    }
}
