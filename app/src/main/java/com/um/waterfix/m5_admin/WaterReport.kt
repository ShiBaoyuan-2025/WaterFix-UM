package com.um.waterfix.m5_admin

import com.google.firebase.firestore.DocumentId

/**
 * Firestore model for water facility reports used by M5 Admin Dashboard.
 * Collection: "reports"
 *
 * Note: Align field names with M2 once M2 finalizes its Report model.
 */
data class WaterReport(
    @DocumentId
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = CATEGORY_OTHER,
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val photoUrl: String = "",
    val status: String = STATUS_PENDING,
    val priority: String = PRIORITY_MEDIUM,
    val reportedBy: String = "",
    val assignedTo: String = "",
    val adminNotes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val COLLECTION = "reports"

        const val STATUS_PENDING = "Pending"
        const val STATUS_IN_PROGRESS = "In Progress"
        const val STATUS_RESOLVED = "Resolved"

        const val PRIORITY_LOW = "Low"
        const val PRIORITY_MEDIUM = "Medium"
        const val PRIORITY_HIGH = "High"

        const val CATEGORY_PIPE_LEAK = "Pipe Leak"
        const val CATEGORY_DISPENSER = "Water Dispenser"
        const val CATEGORY_SINK_TAP = "Sink / Tap"
        const val CATEGORY_TOILET = "Toilet Flush"
        const val CATEGORY_DRAINAGE = "Drainage"
        const val CATEGORY_OTHER = "Other"

        val ALL_STATUSES = listOf(STATUS_PENDING, STATUS_IN_PROGRESS, STATUS_RESOLVED)
        val ALL_PRIORITIES = listOf(PRIORITY_LOW, PRIORITY_MEDIUM, PRIORITY_HIGH)
    }
}
