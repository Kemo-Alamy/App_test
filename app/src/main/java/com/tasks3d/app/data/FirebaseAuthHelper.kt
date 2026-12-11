package com.tasks3d.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

data class AuthUserInfo(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val isSignedIn: Boolean = false,
    val isFirebaseConfigured: Boolean = false
)

data class CloudTaskList(
    val listKey: String,
    val name: String,
    val isDefault: Boolean,
    val isLocked: Boolean,
    val sortOrder: Int,
    val createdAt: Long
)

data class CloudTask(
    val createdAt: Long,
    val listKey: String,
    val listName: String,
    val parentCreatedAt: Long?,
    val title: String,
    val notes: String,
    val dueDateMillis: Long?,
    val hasTime: Boolean,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val isStarred: Boolean,
    val priority: Int,
    val reminderMode: Int,
    val repeatRule: Int,
    val repeatDaysMask: Int,
    val visibleFromMillis: Long,
    val deletedAt: Long?,
    val alarmSoundUri: String,
    val sortOrder: Int,
    val updatedAt: Long
)

class FirebaseAuthHelper(private val context: Context) {

    private var activeListeners: List<ListenerRegistration> = emptyList()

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
        stopRealtimeSync()
        if (isConfigured()) FirebaseAuth.getInstance().signOut()
    }

    fun stopRealtimeSync() {
        activeListeners.forEach { runCatching { it.remove() } }
        activeListeners = emptyList()
    }

    fun startRealtimeSync(
        onListsChanged: (List<CloudTaskList>) -> Unit,
        onTasksChanged: (List<CloudTask>) -> Unit
    ) {
        stopRealtimeSync()
        if (!isConfigured()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val userDoc = db.collection("users").document(uid)

        val listReg = userDoc.collection("lists").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            val parsed = snap.documents.mapNotNull { parseCloudList(it) }
            onListsChanged(parsed)
        }
        val taskReg = userDoc.collection("tasks").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            val parsed = snap.documents.mapNotNull { parseCloudTask(it) }
            onTasksChanged(parsed)
        }
        activeListeners = listOf(listReg, taskReg)
    }

    suspend fun pullFromCloudOnce(): Pair<List<CloudTaskList>, List<CloudTask>> {
        if (!isConfigured()) return emptyList<CloudTaskList>() to emptyList()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return emptyList<CloudTaskList>() to emptyList()
        val db = FirebaseFirestore.getInstance()
        val userDoc = db.collection("users").document(uid)
        val listsSnap = runCatching { userDoc.collection("lists").get().await() }.getOrNull()
        val tasksSnap = runCatching { userDoc.collection("tasks").get().await() }.getOrNull()
        val lists = listsSnap?.documents?.mapNotNull { parseCloudList(it) }.orEmpty()
        val tasks = tasksSnap?.documents?.mapNotNull { parseCloudTask(it) }.orEmpty()
        return lists to tasks
    }

    suspend fun deleteListFromCloud(list: TaskListEntity) {
        if (!isConfigured() || list.isDefault) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val userDoc = db.collection("users").document(uid)
        val listKey = "list_${list.createdAt}"
        runCatching { userDoc.collection("lists").document(listKey).delete().await() }
        runCatching {
            val snap = userDoc.collection("tasks").whereEqualTo("listKey", listKey).get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    suspend fun syncAllToCloud(lists: List<TaskListEntity>, tasks: List<TaskEntity>) {
        if (!isConfigured()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val userDoc = db.collection("users").document(uid)
        val listsCol = userDoc.collection("lists")
        val tasksCol = userDoc.collection("tasks")

        val listById = lists.associateBy { it.id }
        val taskCreatedAtById = tasks.associate { it.id to it.createdAt }
        val now = System.currentTimeMillis()

        val listBatch = db.batch()
        lists.take(50).forEach { l ->
            val key = if (l.isDefault) "default" else "list_${l.createdAt}"
            listBatch.set(
                listsCol.document(key),
                mapOf(
                    "listKey" to key,
                    "name" to l.name,
                    "isDefault" to l.isDefault,
                    "isLocked" to l.isLocked,
                    "sortOrder" to l.sortOrder,
                    "createdAt" to l.createdAt,
                    "updatedAt" to now
                )
            )
        }
        runCatching { listBatch.commit().await() }

        tasks.chunked(250).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { t ->
                val listObj = listById[t.listId]
                val listKey = if (listObj?.isDefault == true) "default" else "list_${listObj?.createdAt ?: t.listId}"
                val parentCreatedAt = t.parentTaskId?.let { taskCreatedAtById[it] }
                batch.set(
                    tasksCol.document("task_${t.createdAt}"),
                    mapOf(
                        "createdAt" to t.createdAt,
                        "listKey" to listKey,
                        "listName" to (listObj?.name ?: "My Tasks"),
                        "parentCreatedAt" to parentCreatedAt,
                        "title" to t.title,
                        "notes" to t.notes,
                        "dueDateMillis" to t.dueDateMillis,
                        "hasTime" to t.hasTime,
                        "isCompleted" to t.isCompleted,
                        "completedAt" to t.completedAt,
                        "isStarred" to t.isStarred,
                        "priority" to t.priority,
                        "reminderMode" to t.reminderMode,
                        "repeatRule" to t.repeatRule,
                        "repeatDaysMask" to t.repeatDaysMask,
                        "visibleFromMillis" to t.visibleFromMillis,
                        "deletedAt" to t.deletedAt,
                        "alarmSoundUri" to t.alarmSoundUri,
                        "sortOrder" to t.sortOrder,
                        "updatedAt" to now
                    )
                )
            }
            runCatching { batch.commit().await() }
        }
    }

    private fun parseCloudList(doc: DocumentSnapshot): CloudTaskList? {
        val name = doc.getString("name") ?: return null
        val createdAt = doc.getLong("createdAt") ?: return null
        return CloudTaskList(
            listKey = doc.getString("listKey") ?: doc.id,
            name = name,
            isDefault = doc.getBoolean("isDefault") ?: false,
            isLocked = doc.getBoolean("isLocked") ?: false,
            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
            createdAt = createdAt
        )
    }

    private fun parseCloudTask(doc: DocumentSnapshot): CloudTask? {
        val title = doc.getString("title") ?: return null
        val createdAt = doc.getLong("createdAt") ?: return null
        return CloudTask(
            createdAt = createdAt,
            listKey = doc.getString("listKey") ?: "default",
            listName = doc.getString("listName") ?: "My Tasks",
            parentCreatedAt = doc.getLong("parentCreatedAt"),
            title = title,
            notes = doc.getString("notes").orEmpty(),
            dueDateMillis = doc.getLong("dueDateMillis"),
            hasTime = doc.getBoolean("hasTime") ?: false,
            isCompleted = doc.getBoolean("isCompleted") ?: false,
            completedAt = doc.getLong("completedAt"),
            isStarred = doc.getBoolean("isStarred") ?: false,
            priority = (doc.getLong("priority") ?: 0L).toInt(),
            reminderMode = (doc.getLong("reminderMode") ?: 0L).toInt(),
            repeatRule = (doc.getLong("repeatRule") ?: 0L).toInt(),
            repeatDaysMask = (doc.getLong("repeatDaysMask") ?: 0L).toInt(),
            visibleFromMillis = doc.getLong("visibleFromMillis") ?: 0L,
            deletedAt = doc.getLong("deletedAt"),
            alarmSoundUri = doc.getString("alarmSoundUri").orEmpty(),
            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
            updatedAt = doc.getLong("updatedAt") ?: createdAt
        )
    }
}
