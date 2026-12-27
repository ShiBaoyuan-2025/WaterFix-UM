package com.um.waterfix.data

import android.util.Base64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.um.waterfix.core.Constants
import com.um.waterfix.core.FirebaseModule
import com.um.waterfix.model.Report
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Persists issue reports in Firestore (reports/{reportId}) and their photos in
 * Cloud Storage (reports/{userId}/{reportId}.jpg).
 *
 * The constructor takes its Firebase dependencies as parameters so unit tests can
 * supply fakes; production callers use the defaults from [FirebaseModule].
 */
class ReportRepository(
    private val firestore: FirebaseFirestore = FirebaseModule.firestore,
    private val storage: FirebaseStorage = FirebaseModule.storage
) {

    private val reportsCollection
        get() = firestore.collection(Constants.COLLECTION_REPORTS)

    /** Client-generated document id, so the storage path can be derived before the write. */
    fun generateReportId(): String = reportsCollection.document().id

    /**
     * Uploads a JPEG photo for a report and returns `downloadUrl to storagePath`.
     *
     * Progress is reported as 0..100 via [onProgress], ending with a 100 callback
     * once the bytes are on the server and the download URL has been resolved.
     *
     * @throws IllegalArgumentException when the payload is empty or larger than
     *   [Constants.MAX_IMAGE_SIZE_BYTES] (storage.rules enforces the same limit).
     */
    suspend fun uploadReportImage(
        userId: String,
        reportId: String,
        imageBytes: ByteArray,
        onProgress: ((Int) -> Unit)? = null
    ): Pair<String, String> {
        require(userId.isNotBlank()) { "userId must not be blank" }
        require(reportId.isNotBlank()) { "reportId must not be blank" }
        require(imageBytes.isNotEmpty()) { "Image data is empty" }
        require(imageBytes.size <= Constants.MAX_IMAGE_SIZE_BYTES) {
            "Image is too large: ${imageBytes.size} bytes (max ${Constants.MAX_IMAGE_SIZE_BYTES})"
        }

        val storagePath = "${Constants.STORAGE_REPORTS_PATH}/$userId/$reportId.jpg"
        val ref = storage.reference.child(storagePath)
        val metadata = StorageMetadata.Builder()
            .setContentType(CONTENT_TYPE_JPEG)
            .build()

        val uploadTask = ref.putBytes(imageBytes, metadata)
        uploadTask.addOnProgressListener { snapshot ->
            val total = snapshot.totalByteCount
            if (total > 0L) {
                val percent = (100.0 * snapshot.bytesTransferred / total).toInt().coerceIn(0, 100)
                onProgress?.invoke(percent)
            }
        }

        suspendCancellableCoroutine<Unit> { continuation ->
            continuation.invokeOnCancellation { uploadTask.cancel() }
            uploadTask.addOnSuccessListener {
                if (continuation.isActive) continuation.resume(Unit)
            }.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }

        val downloadUrl = ref.downloadUrl.await().toString()
        onProgress?.invoke(100)
        return downloadUrl to storagePath
    }

    /**
     * Writes [report] to Firestore, embedding [imageBytes] as base64 in the
     * report document (no Firebase Storage bucket required).
     *
     * A blank [Report.id] is replaced with a freshly generated document id.
     * The compressed photo must stay within [Constants.MAX_INLINE_IMAGE_BYTES]
     * so the document remains below Firestore's 1 MiB document limit.
     */
    suspend fun submitReport(
        report: Report,
        imageBytes: ByteArray?,
        onProgress: ((Int) -> Unit)? = null
    ): Report {
        val reportId = report.id.ifBlank { generateReportId() }

        var imageBase64 = report.imageBase64
        if (imageBytes != null && imageBytes.isNotEmpty()) {
            require(imageBytes.size <= Constants.MAX_INLINE_IMAGE_BYTES) {
                "Image is too large to store in Firestore: ${imageBytes.size} bytes " +
                    "(max ${Constants.MAX_INLINE_IMAGE_BYTES})"
            }
            imageBase64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            onProgress?.invoke(100)
        }

        val toWrite = report.copy(
            id = reportId,
            imageBase64 = imageBase64
        )

        reportsCollection.document(reportId)
            .set(toWrite.toFirestoreMap())
            .await()

        return toWrite
    }

    /** Loads a single report, or null when the document does not exist. */
    suspend fun getReport(reportId: String): Report? {
        if (reportId.isBlank()) return null
        val snapshot = reportsCollection.document(reportId).get().await()
        if (!snapshot.exists()) return null
        return snapshot.toReport()
    }

    /** All reports authored by [userId], newest first. */
    suspend fun getReportsByUser(userId: String): List<Report> {
        if (userId.isBlank()) return emptyList()
        val snapshot = reportsCollection
            .whereEqualTo("userId", userId)
            .get()
            .await()
        return snapshot.documents
            .map { it.toReport() }
            .sortedByDescending { it.createdAt }
    }

    /**
     * Reads a document field-by-field instead of using `toObject`, because the
     * `isWithinUmCampus` boolean would otherwise be mapped to the property name
     * `withinUmCampus` by Firestore's bean mapper.
     */
    private fun DocumentSnapshot.toReport(): Report = Report(
        id = id,
        userId = getString("userId").orEmpty(),
        userName = getString("userName").orEmpty(),
        userEmail = getString("userEmail").orEmpty(),
        title = getString("title").orEmpty(),
        category = getString("category").orEmpty(),
        severity = getString("severity") ?: Constants.SEVERITY_MEDIUM,
        description = getString("description").orEmpty(),
        locationName = getString("locationName").orEmpty(),
        latitude = getDouble("latitude") ?: 0.0,
        longitude = getDouble("longitude") ?: 0.0,
        gpsAccuracyMeters = getDouble("gpsAccuracyMeters"),
        isWithinUmCampus = getBoolean("isWithinUmCampus") ?: false,
        imageUrl = getString("imageUrl").orEmpty(),
        imageStoragePath = getString("imageStoragePath").orEmpty(),
        imageBase64 = getString("imageBase64").orEmpty(),
        status = getString("status") ?: Constants.STATUS_PENDING,
        timestamp = getTimestamp("timestamp"),
        createdAt = getLong("createdAt") ?: 0L,
        updatedAt = getLong("updatedAt") ?: 0L,
        aiDepartment = getString("aiDepartment").orEmpty(),
        aiExplanation = getString("aiExplanation").orEmpty(),
        aiNeedsManualReview = getBoolean("aiNeedsManualReview") ?: false
    )

    private companion object {
        const val CONTENT_TYPE_JPEG = "image/jpeg"
    }
}
