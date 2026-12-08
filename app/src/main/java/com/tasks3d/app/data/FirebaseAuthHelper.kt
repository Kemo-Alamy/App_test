package com.tasks3d.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class AuthUserInfo(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val isSignedIn: Boolean = false,
    val isFirebaseConfigured: Boolean = false
)

class FirebaseAuthHelper(private val context: Context) {

    fun isConfigured(): Boolean = runCatching {
        FirebaseApp.getApps(context).isNotEmpty()
    }.getOrDefault(false)

    fun currentUser(): AuthUserInfo {
        if (!isConfigured()) return AuthUserInfo(isFirebaseConfigured = false)
        val user = FirebaseAuth.getInstance().currentUser
        return if (user != null) {
            AuthUserInfo(
                uid = user.uid,
                name = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                isSignedIn = true,
                isFirebaseConfigured = true
            )
        } else {
            AuthUserInfo(isFirebaseConfigured = true)
        }
    }

    suspend fun signInWithEmail(email: String, pass: String): Result<AuthUserInfo> = runCatching {
        if (!isConfigured()) error("Firebase not configured (add google-services.json)")
        val res = FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), pass).await()
        val u = res.user ?: error("Sign-in failed")
        AuthUserInfo(u.uid, u.displayName.orEmpty(), u.email.orEmpty(), true, true)
    }

    suspend fun signUpWithEmail(name: String, email: String, pass: String): Result<AuthUserInfo> = runCatching {
        if (!isConfigured()) error("Firebase not configured (add google-services.json)")
        val res = FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.trim(), pass).await()
        val u = res.user ?: error("Sign-up failed")
        if (name.isNotBlank()) {
            u.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
        }
        AuthUserInfo(u.uid, name.trim(), u.email.orEmpty(), true, true)
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        if (!isConfigured()) error("Firebase not configured")
        FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun signInWithGoogleToken(idToken: String): Result<AuthUserInfo> = runCatching {
        if (!isConfigured()) error("Firebase not configured")
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        val res = FirebaseAuth.getInstance().signInWithCredential(cred).await()
        val u = res.user ?: error("Google sign-in failed")
        AuthUserInfo(u.uid, u.displayName.orEmpty(), u.email.orEmpty(), true, true)
    }

    suspend fun updateDisplayName(name: String) {
        if (!isConfigured() || name.isBlank()) return
        runCatching {
            FirebaseAuth.getInstance().currentUser
                ?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build())
                ?.await()
        }
    }

    fun signOut() {
        if (isConfigured()) FirebaseAuth.getInstance().signOut()
    }

    suspend fun syncTasksToCloud(tasks: List<TaskEntity>) {
        if (!isConfigured()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val col = db.collection("users").document(uid).collection("tasks")
        val batch = db.batch()
        tasks.take(100).forEach { t ->
            batch.set(
                col.document(t.id.toString()),
                mapOf(
                    "listId" to t.listId,
                    "title" to t.title,
                    "notes" to t.notes,
                    "dueDateMillis" to t.dueDateMillis,
                    "hasTime" to t.hasTime,
                    "isCompleted" to t.isCompleted,
                    "isStarred" to t.isStarred,
                    "priority" to t.priority,
                    "reminderMode" to t.reminderMode,
                    "repeatRule" to t.repeatRule,
                    "deletedAt" to t.deletedAt,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
        }
        runCatching { batch.commit().await() }
    }
}
