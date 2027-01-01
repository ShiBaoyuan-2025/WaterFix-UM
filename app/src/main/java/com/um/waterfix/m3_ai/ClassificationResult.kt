package com.um.waterfix.m3_ai

import com.um.waterfix.core.Constants

/** M3 values are mapped to the exact strings persisted by M2 and Firestore. */
data class ClassificationResult(
    val category: String,
    val severity: String,
    val department: String,
    val explanation: String,
    val needsManualReview: Boolean,
    val model: String? = null,
    val processingTimeMs: Long? = null
) {
    fun canAutoFillReport(): Boolean = !needsManualReview &&
        category in Constants.REPORT_CATEGORIES &&
        category != Constants.CATEGORY_OTHER &&
        severity in Constants.REPORT_SEVERITIES
}
