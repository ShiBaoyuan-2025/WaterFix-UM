package com.um.waterfix.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.um.waterfix.model.User
import kotlinx.coroutines.tasks.await

/**
 * Handles account creation through Firebase Authentication and profile/role
 * persistence in Cloud Firestore. The Auth UID is used as the document ID.
 */
class UserRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    val currentFirebaseUser: FirebaseUser?
        get() = auth.currentUser

    /** Register a new account and write the matching role document to Firestore. */
    suspend fun register(email: String, password: String, name: String, role: String): User {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user?.uid
            ?: throw IllegalStateException("Registration succeeded but no UID was returned")

        val user = User(uid = uid, name = name, email = email, role = role)
        // merge=true keeps any server-managed fields if the doc already exists
        firestore.collection("users").document(uid)
            .set(user, SetOptions.merge())
            .await()
        return user
    }

    /** Sign in with email/password. */
    suspend fun login(email: String, password: String): FirebaseUser {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        return result.user ?: throw IllegalStateException("Login succeeded but no user was returned")
    }

    /** Load the Firestore profile (including role) for a given Auth UID. */
    suspend fun getProfile(uid: String): User? {
        val snapshot = firestore.collection("users").document(uid).get().await()
        return snapshot.toObject(User::class.java)?.copy(uid = uid)
    }

    /** Load the current user's profile. */
    suspend fun getCurrentProfile(): User? {
        val uid = currentFirebaseUser?.uid ?: return null
        return getProfile(uid)
    }

    fun logout() = auth.signOut()
}
