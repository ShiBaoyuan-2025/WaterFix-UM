package com.um.waterfix.m5_admin

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.um.waterfix.core.Constants
import kotlinx.coroutines.tasks.await

/**
 * Handles Firestore read, update, and demo-seeding operations for M5.
 */
class AdminReportRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val reportsRef = db.collection(WaterReport.COLLECTION)

    fun observeReports(
        onUpdate: (List<WaterReport>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return reportsRef
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(WaterReport::class.java)?.copy(id = doc.id)
                }.orEmpty()
                onUpdate(list)
            }
    }

    suspend fun updateReport(
        reportId: String,
        status: String,
        severity: String,
        assignedTo: String,
        adminNotes: String
    ) {
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "status" to status,
            "severity" to severity,
            "assignedTo" to assignedTo.trim(),
            "adminNotes" to adminNotes.trim(),
            "updatedAt" to now
        )
        if (status == WaterReport.STATUS_RESOLVED) {
            updates["resolvedAt"] = now
        } else {
            // Leaving Resolved must clear any previous resolution time so it is
            // not counted in the average repair duration.
            updates["resolvedAt"] = FieldValue.delete()
        }
        reportsRef.document(reportId).update(updates).await()
    }

    /**
     * Seeds five demo reports. The Firestore create rule only lets a signed-in
     * user create a report that is owned by them and starts in "Pending", so each
     * sample is created as Pending first and then updated to its demo status by
     * the staff account that pressed the button.
     */
    suspend fun seedSampleReports() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("Sign in as JPPHB/admin before seeding reports")
        val now = System.currentTimeMillis()
        val hour = 3_600_000L

        data class Sample(
            val title: String,
            val description: String,
            val category: String,
            val locationName: String,
            val latitude: Double,
            val longitude: Double,
            val status: String,
            val severity: String,
            val assignedTo: String,
            val adminNotes: String,
            val createdAt: Long,
            val updatedAt: Long
        )

        val samples = listOf(
            Sample(
                title = "Broken water dispenser at KK12",
                description = "Cold water tap does not flow and the base is leaking.",
                category = Constants.CATEGORY_WATER_COOLER,
                locationName = "KK12 Block B Ground Floor",
                latitude = 3.1282,
                longitude = 101.6512,
                status = WaterReport.STATUS_PENDING,
                severity = Constants.SEVERITY_HIGH,
                assignedTo = "",
                adminNotes = "",
                createdAt = now - 2 * hour,
                updatedAt = now - 2 * hour
            ),
            Sample(
                title = "Pipe leak near FSKTM walkway",
                description = "Continuous water dripping from an exposed ceiling pipe.",
                category = Constants.CATEGORY_LEAKING_PIPE,
                locationName = "FSKTM Block A Level 2",
                latitude = 3.1284,
                longitude = 101.6508,
                status = WaterReport.STATUS_IN_PROGRESS,
                severity = Constants.SEVERITY_CRITICAL,
                assignedTo = "Encik Ahmad (JPPHB)",
                adminNotes = "Shut-off valve checked, replacing joint.",
                createdAt = now - 6 * hour,
                updatedAt = now - 1 * hour
            ),
            Sample(
                title = "Loose sink tap in library toilet",
                description = "The tap keeps spinning and drips steadily.",
                category = Constants.CATEGORY_BROKEN_FAUCET,
                locationName = "UM Main Library Level 1",
                latitude = 3.1211,
                longitude = 101.6562,
                status = WaterReport.STATUS_RESOLVED,
                severity = Constants.SEVERITY_LOW,
                assignedTo = "Encik Razak (JPPHB)",
                adminNotes = "Replaced rubber washer and tightened faucet.",
                createdAt = now - 24 * hour,
                updatedAt = now - 12 * hour
            ),
            Sample(
                title = "Blocked drain behind DTC",
                description = "Water pools around the drain cover after rain.",
                category = Constants.CATEGORY_DRAINAGE,
                locationName = "Dewan Tunku Canselor",
                latitude = 3.1218,
                longitude = 101.6537,
                status = WaterReport.STATUS_PENDING,
                severity = Constants.SEVERITY_MEDIUM,
                assignedTo = "",
                adminNotes = "",
                createdAt = now - 10 * hour,
                updatedAt = now - 10 * hour
            ),
            Sample(
                title = "Litter and algae in campus lake",
                description = "Plastic litter is collecting near the lake edge and water looks cloudy.",
                category = Constants.CATEGORY_LAKE_POLLUTION,
                locationName = "UM Lake near Varsity Mall",
                latitude = 3.1225,
                longitude = 101.6548,
                status = WaterReport.STATUS_IN_PROGRESS,
                severity = Constants.SEVERITY_MEDIUM,
                assignedTo = "Encik Faizal (JPPHB)",
                adminNotes = "Clean-up crew scheduled.",
                createdAt = now - 18 * hour,
                updatedAt = now - 5 * hour
            )
        )

        samples.forEach { sample ->
            val docRef = reportsRef.document()
            val createPayload = mapOf(
                "userId" to uid,
                "userName" to "WaterFix Demo",
                "userEmail" to "demo@um.edu.my",
                "title" to sample.title,
                "description" to sample.description,
                "category" to sample.category,
                "locationName" to sample.locationName,
                "latitude" to sample.latitude,
                "longitude" to sample.longitude,
                "imageUrl" to "",
                "status" to WaterReport.STATUS_PENDING,
                "severity" to sample.severity,
                "timestamp" to FieldValue.serverTimestamp(),
                "createdAt" to sample.createdAt,
                "updatedAt" to sample.createdAt
            )
            docRef.set(createPayload).await()

            val updatePayload = mutableMapOf<String, Any>(
                "status" to sample.status,
                "assignedTo" to sample.assignedTo,
                "adminNotes" to sample.adminNotes,
                "updatedAt" to sample.updatedAt
            )
            if (sample.status == WaterReport.STATUS_RESOLVED) {
                updatePayload["resolvedAt"] = sample.updatedAt
            }
            if (sample.status != WaterReport.STATUS_PENDING) {
                docRef.update(updatePayload).await()
            }
        }
    }
}
