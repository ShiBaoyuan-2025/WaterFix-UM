package com.um.waterfix.model

/**
 * Represents a WaterFix user profile stored in Firestore at users/{uid}.
 * NOTE: Passwords are NEVER stored here — Firebase Authentication manages credentials.
 */
data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = ROLE_STUDENT,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val ROLE_STUDENT = "student"
        const val ROLE_STAFF = "staff"
        const val ROLE_JPPHB = "jpphb"
        const val ROLE_ADMIN = "admin"

        val ALL_ROLES = listOf(ROLE_STUDENT, ROLE_STAFF, ROLE_JPPHB, ROLE_ADMIN)

        fun roleForEmail(email: String): String = when {
            email.endsWith("@um.edu.my", ignoreCase = true) -> ROLE_STAFF
            else -> ROLE_STUDENT
        }
    }
}
