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

    suspend fun register(email: String, password: String, name: String, role: String): User {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val firebaseUser = result.user
            ?: throw IllegalStateException("Registration succeeded but no UID was returned")
        val uid = firebaseUser.uid

        val user = User(uid = uid, name = name, email = email, role = role)
        firestore.collection("users").document(uid)
            .set(user, SetOptions.merge())
            .await()

        // Don't fail the whole registration if the email can't be sent right now
        runCatching { firebaseUser.sendEmailVerification().await() }

        return user
    }

    suspend fun login(email: String, password: String): FirebaseUser {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        return result.user ?: throw IllegalStateException("Login succeeded but no user was returned")
    }

    suspend fun getProfile(uid: String): User? {
        val snapshot = firestore.collection("users").document(uid).get().await()
        return snapshot.toObject(User::class.java)?.copy(uid = uid)
    }

    suspend fun getCurrentProfile(): User? {
        val uid = currentFirebaseUser?.uid ?: return null
        return getProfile(uid)
    }

    suspend fun updateName(newName: String) {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Not logged in")
        firestore.collection("users").document(uid)
            .update("name", newName)
            .await()
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    fun isCurrentUserVerified(): Boolean = auth.currentUser?.isEmailVerified == true

    suspend fun resendVerification() {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    suspend fun isLoggedInAndVerified(): Boolean {
        val current = auth.currentUser ?: return false
        runCatching { current.reload().await() }   // ignore failure when offline
        return auth.currentUser?.isEmailVerified == true
    }
    fun isLoggedIn(): Boolean = auth.currentUser != null
    fun logout() = auth.signOut()
}
