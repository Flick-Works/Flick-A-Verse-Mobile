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
    val docId: String = "",
    val ownerEmail: String = "",
    val category: String = "series",
    val watchedSeasons: List<Int> = emptyList()
)

fun normalizeWatchedSeasons(raw: List<*>?): List<Int> {
    if (raw == null) return emptyList()
    return raw.mapNotNull {
        when (it) {
            is Number -> it.toInt()
            is String -> it.trim().toIntOrNull()
            else -> null
        }
    }.filter { it in 1..255 }.distinct().sorted()
}

data class AppUser(
    val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val status: String,
    val seriesCount: Int,
    val friendId: String = ""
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

    suspend fun findUserByFriendId(friendId: String): UserProfile? {
        val clean = friendId.trim()
        if (!clean.matches(Regex("^\\d{6}$"))) return null
        val snap = db.collection("users").whereEqualTo("friend_id", clean).limit(1).get().await()
        val doc = snap.documents.firstOrNull() ?: return null
        val email = doc.getString("email") ?: doc.id
        return UserProfile(
            email = email,
            username = doc.getString("username") ?: email.substringBefore("@"),
            bio = doc.getString("bio") ?: "",
            photoUrl = doc.getString("photo_url") ?: "",
            friendId = clean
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
            val category = if (d.getString("category") == "reality") "reality" else "series"
            val watchedSeasons = normalizeWatchedSeasons(d.get("watched_seasons") as? List<*>)
            val rawWatched = d.getLong("seasons_watched")?.toInt() ?: 0
            SeriesItem(
                id = d.id.hashCode(),
                userId = 0,
                title = d.getString("title") ?: "",
                year = d.getLong("year")?.toInt(),
                seasonsTotal = d.getLong("seasons_total")?.toInt() ?: 0,
                seasonsWatched = if (category == "reality" && watchedSeasons.isNotEmpty()) watchedSeasons.size else rawWatched,
                status = d.getString("status") ?: "Plan to Watch",
                description = d.getString("description"),
                posterPath = d.getString("poster_path"),
                docId = d.id,
                ownerEmail = d.getString("owner_email")?.trim()?.lowercase() ?: clean,
                category = category,
                watchedSeasons = watchedSeasons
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
        posterPath: String?,
        category: String = "series",
        watchedSeasons: List<Int> = emptyList()
    ) {
        val cleanCategory = if (category == "reality") "reality" else "series"
        val cleanWatchedList = if (cleanCategory == "reality") normalizeWatchedSeasons(watchedSeasons) else emptyList()
        val finalWatchedCount = if (cleanCategory == "reality") cleanWatchedList.size else seasonsWatched
        val data = hashMapOf<String, Any?>(
            "owner_email" to ownerEmail.trim().lowercase(),
            "title" to title,
            "seasons_total" to seasonsTotal,
            "seasons_watched" to finalWatchedCount,
            "status" to status,
            "description" to description,
            "poster_path" to posterPath,
            "category" to cleanCategory,
            "watched_seasons" to cleanWatchedList,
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
        val seriesSnap = db.collection("series").get().await()
        val countsByOwner = mutableMapOf<String, Int>()
        for (sd in seriesSnap.documents) {
            val owner = sd.getString("owner_email")?.trim()?.lowercase() ?: continue
            countsByOwner[owner] = (countsByOwner[owner] ?: 0) + 1
        }
        return snap.documents.mapNotNull { d ->
            val email = (d.getString("email") ?: d.id).trim().lowercase()
            if (email.equals(cleanAdmin, ignoreCase = true)) return@mapNotNull null
            var fid = d.getString("friend_id") ?: ""
            if (fid.isBlank()) {
                fid = (100000..999999).random().toString()
                d.reference.update("friend_id", fid)
            }
            AppUser(
                id = email.hashCode(),
                username = email,
                email = email,
                role = d.getString("role") ?: "user",
                status = d.getString("status") ?: "pending",
                seriesCount = countsByOwner[email] ?: 0,
                friendId = fid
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
