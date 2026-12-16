package com.flickworks.flickaverse

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class SeriesItem(
    val id: Int,
    val userId: Int,
    val title: String,
    val year: Int?,
    val seasonsTotal: Int,
    val seasonsWatched: Int,
    val status: String,
    val description: String?,
    val posterPath: String?,
    val docId: String = ""
)

data class AppUser(
    val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val status: String,
    val seriesCount: Int
)

data class UserProfile(
    val email: String = "",
    val username: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val friendId: String = ""
)

object FirebaseRepo {
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    const val SUPER_ADMIN_EMAIL = "flick@flickaverse.app"

    suspend fun fetchUserProfile(email: String): UserProfile {
        val norm = email.trim().lowercase()
        val snap = db.collection("users").document(norm).get().await()
        val existingFriendId = snap.getString("friend_id")
        val friendId = if (!existingFriendId.isNullOrBlank()) {
            existingFriendId
        } else {
            val generated = (100000..999999).random().toString()
            db.collection("users").document(norm).update("friend_id", generated).await()
            generated
        }
        return UserProfile(
            email = norm,
            username = snap.getString("username") ?: norm.substringBefore("@"),
            bio = snap.getString("bio") ?: "",
            photoUrl = snap.getString("photo_url") ?: "",
            friendId = friendId
        )
    }

    suspend fun updateUserProfile(email: String, username: String, bio: String, photoUrl: String) {
        val norm = email.trim().lowercase()
        db.collection("users").document(norm).update(
            mapOf(
                "username" to username.trim(),
                "bio" to bio.trim(),
                "photo_url" to photoUrl
            )
        ).await()
    }

    suspend fun ensureUserDoc(email: String, defaultStatus: String = "pending"): Pair<String, String> {
        val clean = email.trim().lowercase()
        val docRef = db.collection("users").document(clean)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val role = if (clean == SUPER_ADMIN_EMAIL) "super_admin" else "user"
            val status = if (clean == SUPER_ADMIN_EMAIL) "approved" else defaultStatus
            docRef.set(
                mapOf(
                    "email" to clean,
                    "role" to role,
                    "status" to status,
                    "created_at" to System.currentTimeMillis()
                )
            ).await()
            return role to status
        }
        val role = snap.getString("role") ?: "user"
        val status = snap.getString("status") ?: "pending"
        return role to status
    }

    suspend fun fetchSeries(ownerEmail: String): List<SeriesItem> {
        val clean = ownerEmail.trim().lowercase()
        val snap = db.collection("series")
            .whereEqualTo("owner_email", clean)
            .get()
            .await()
        return snap.documents.mapNotNull { d ->
            SeriesItem(
                id = d.id.hashCode(),
                userId = 0,
                title = d.getString("title") ?: "",
                year = d.getLong("year")?.toInt(),
                seasonsTotal = d.getLong("seasons_total")?.toInt() ?: 0,
                seasonsWatched = d.getLong("seasons_watched")?.toInt() ?: 0,
                status = d.getString("status") ?: "Plan to Watch",
                description = d.getString("description"),
                posterPath = d.getString("poster_path"),
                docId = d.id
            )
        }.sortedByDescending { it.title }
    }

    suspend fun saveSeries(
        docId: String?,
        ownerEmail: String,
        title: String,
        seasonsTotal: Int,
        seasonsWatched: Int,
        status: String,
        description: String?,
        posterPath: String?
    ) {
        val data = hashMapOf<String, Any?>(
            "owner_email" to ownerEmail.trim().lowercase(),
            "title" to title,
            "seasons_total" to seasonsTotal,
            "seasons_watched" to seasonsWatched,
            "status" to status,
            "description" to description,
            "poster_path" to posterPath,
            "updated_at" to System.currentTimeMillis()
        )
        if (!docId.isNullOrBlank()) {
            db.collection("series").document(docId).update(data).await()
        } else {
            db.collection("series").add(data).await()
        }
    }

    suspend fun deleteSeries(docId: String) {
        db.collection("series").document(docId).delete().await()
    }

    suspend fun listUsers(adminEmail: String): List<AppUser> {
        val cleanAdmin = adminEmail.trim().lowercase()
        val snap = db.collection("users").get().await()
        return snap.documents.mapNotNull { d ->
            val email = d.getString("email") ?: d.id
            if (email.equals(cleanAdmin, ignoreCase = true)) return@mapNotNull null
            AppUser(
                id = email.hashCode(),
                username = email,
                email = email,
                role = d.getString("role") ?: "user",
                status = d.getString("status") ?: "pending",
                seriesCount = 0
            )
        }.sortedBy { if (it.status == "pending") 0 else 1 }
    }

    suspend fun manageUser(email: String, action: String) {
        val docRef = db.collection("users").document(email.trim().lowercase())
        when (action) {
            "approve" -> docRef.update("status", "approved").await()
            "ban" -> docRef.update("status", "banned").await()
            "delete" -> docRef.delete().await()
        }
    }
}
