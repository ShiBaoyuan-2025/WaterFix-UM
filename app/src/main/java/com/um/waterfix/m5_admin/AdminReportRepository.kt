package com.um.waterfix.m5_admin

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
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
        priority: String,
        assignedTo: String,
        adminNotes: String
    ) {
        val updates = mapOf(
            "status" to status,
            "priority" to priority,
            "assignedTo" to assignedTo.trim(),
            "adminNotes" to adminNotes.trim(),
            "updatedAt" to System.currentTimeMillis()
        )
        reportsRef.document(reportId).update(updates).await()
    }

    suspend fun seedSampleReports() {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val samples = listOf(
            WaterReport(
                title = "Broken water dispenser at KK12",
                description = "Cold water tap does not flow and base is leaking.",
                category = WaterReport.CATEGORY_DISPENSER,
                locationName = "KK12 Block B Ground Floor",
                latitude = 3.1282,
                longitude = 101.6512,
                status = WaterReport.STATUS_PENDING,
                priority = WaterReport.PRIORITY_HIGH,
                reportedBy = "student1@siswa.um.edu.my",
                createdAt = now - 2 * hour,
                updatedAt = now - 2 * hour
            ),
            WaterReport(
                title = "Pipe leak near FSKTM walkway",
                description = "Continuous water dripping from exposed ceiling pipe.",
                category = WaterReport.CATEGORY_PIPE_LEAK,
                locationName = "FSKTM Block A Level 2",
                latitude = 3.1284,
                longitude = 101.6508,
                status = WaterReport.STATUS_IN_PROGRESS,
                priority = WaterReport.PRIORITY_HIGH,
                reportedBy = "staff1@um.edu.my",
                assignedTo = "Encik Ahmad (JPPHB)",
                adminNotes = "Shut-off valve checked, replacing joint.",
                createdAt = now - 6 * hour,
                updatedAt = now - 1 * hour
            ),
            WaterReport(
                title = "Loose sink tap in library toilet",
                description = "Tap keeps spinning and drips steadily.",
                category = WaterReport.CATEGORY_SINK_TAP,
                locationName = "UM Main Library Level 1",
                latitude = 3.1211,
                longitude = 101.6562,
                status = WaterReport.STATUS_RESOLVED,
                priority = WaterReport.PRIORITY_LOW,
                reportedBy = "student2@siswa.um.edu.my",
                assignedTo = "Encik Razak (JPPHB)",
                adminNotes = "Replaced rubber washer and tightened faucet.",
                createdAt = now - 24 * hour,
                updatedAt = now - 12 * hour
            ),
            WaterReport(
                title = "Blocked drain behind DTC",
                description = "Water pools around drain cover after rain.",
                category = WaterReport.CATEGORY_DRAINAGE,
                locationName = "Dewan Tunku Canselor",
                latitude = 3.1218,
                longitude = 101.6537,
                status = WaterReport.STATUS_PENDING,
                priority = WaterReport.PRIORITY_MEDIUM,
                reportedBy = "staff2@um.edu.my",
                createdAt = now - 10 * hour,
                updatedAt = now - 10 * hour
            ),
            WaterReport(
                title = "Toilet flush not working",
                description = "Flush button stays stuck in men's washroom.",
                category = WaterReport.CATEGORY_TOILET,
                locationName = "Faculty of Science Block C",
                latitude = 3.1225,
                longitude = 101.6548,
                status = WaterReport.STATUS_IN_PROGRESS,
                priority = WaterReport.PRIORITY_MEDIUM,
                reportedBy = "student3@siswa.um.edu.my",
                assignedTo = "Encik Faizal (JPPHB)",
                adminNotes = "Replacement flush kit ordered.",
                createdAt = now - 18 * hour,
                updatedAt = now - 5 * hour
            )
        )
        val batch = db.batch()
        samples.forEach { sample ->
            val docRef = reportsRef.document()
            batch.set(docRef, sample)
        }
        batch.commit().await()
    }
}
