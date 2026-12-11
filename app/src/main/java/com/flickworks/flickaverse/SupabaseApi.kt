package com.flickworks.flickaverse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SeriesItem(
    val id: Int,
    val userId: Int,
    val title: String,
    val year: Int?,
    val seasonsTotal: Int,
    val seasonsWatched: Int,
    val status: String,
    val description: String?,
    val posterPath: String?
)

data class LoginResult(
    val ok: Boolean,
    val status: String,
    val message: String,
    val userId: Int = 0,
    val username: String = "",
    val email: String = "",
    val role: String = "user"
)

data class RegisterResult(
    val ok: Boolean,
    val message: String
)

data class AppUser(
    val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val status: String,
    val seriesCount: Int
)

object SupabaseApi {
    const val SUPABASE_URL = "https://fpshbmsaluyfwihbmlhj.supabase.co"
    const val SUPABASE_ANON_KEY = "sb_publishable_GtQFTB1UyYO0wK6Z4vFpOw_OBqtxb51"

    private fun postRpc(fn: String, payload: JSONObject): String {
        val url = URL("$SUPABASE_URL/rest/v1/rpc/$fn")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("apikey", SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText() ?: ""
        if (code !in 200..299) throw RuntimeException("RPC $fn failed ($code): $text")
        return text
    }

    suspend fun loginUser(identifier: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val raw = postRpc(
            "login_user",
            JSONObject().apply {
                put("p_identifier", identifier.trim())
                put("p_password", password)
            }
        )
        val json = JSONObject(raw)
        LoginResult(
            ok = json.optBoolean("ok", false),
            status = json.optString("status", "invalid"),
            message = json.optString("message", ""),
            userId = json.optInt("id", 0),
            username = json.optString("username", ""),
            email = json.optString("email", ""),
            role = json.optString("role", "user")
        )
    }

    suspend fun registerUser(email: String, password: String): RegisterResult = withContext(Dispatchers.IO) {
        val raw = postRpc(
            "register_user",
            JSONObject().apply {
                put("p_email", email.trim())
                put("p_password", password)
            }
        )
        val json = JSONObject(raw)
        RegisterResult(
            ok = json.optBoolean("ok", false),
            message = json.optString("message", "")
        )
    }

    suspend fun fetchSeries(userId: Int): List<SeriesItem> = withContext(Dispatchers.IO) {
        val url = URL("$SUPABASE_URL/rest/v1/series?user_id=eq.$userId&select=*&order=updated_at.desc,id.desc")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("apikey", SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.readText() ?: "HTTP $code"
            throw RuntimeException("Supabase error ($code): $err")
        }
        val arr = JSONArray(conn.inputStream.bufferedReader().readText())
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    SeriesItem(
                        id = obj.getInt("id"),
                        userId = obj.optInt("user_id", userId),
                        title = obj.optString("title", ""),
                        year = if (obj.isNull("year")) null else obj.optInt("year"),
                        seasonsTotal = obj.optInt("seasons_total", 0),
                        seasonsWatched = obj.optInt("seasons_watched", 0),
                        status = obj.optString("status", "Plan to Watch"),
                        description = if (obj.isNull("description")) null else obj.optString("description"),
                        posterPath = if (obj.isNull("poster_path")) null else obj.optString("poster_path")
                    )
                )
            }
        }
    }

    suspend fun saveSeries(
        id: Int?,
        userId: Int,
        title: String,
        seasonsTotal: Int,
        seasonsWatched: Int,
        status: String,
        description: String?,
        posterPath: String?
    ) = withContext(Dispatchers.IO) {
        val isEdit = id != null && id > 0
        val url = URL(
            if (isEdit) "$SUPABASE_URL/rest/v1/series?id=eq.$id&user_id=eq.$userId"
            else "$SUPABASE_URL/rest/v1/series"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = if (isEdit) "PATCH" else "POST"
            doOutput = true
            setRequestProperty("apikey", SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Prefer", "return=minimal")
        }
        val json = JSONObject().apply {
            put("user_id", userId)
            put("title", title)
            put("seasons_total", seasonsTotal)
            put("seasons_watched", seasonsWatched)
            put("status", status)
            put("description", description ?: JSONObject.NULL)
            put("poster_path", posterPath ?: JSONObject.NULL)
        }
        conn.outputStream.use { it.write(json.toString().toByteArray()) }
        val code = conn.responseCode
        if (code !in 200..299) throw RuntimeException("Save failed ($code)")
    }

    suspend fun deleteSeries(id: Int, userId: Int) = withContext(Dispatchers.IO) {
        val url = URL("$SUPABASE_URL/rest/v1/series?id=eq.$id&user_id=eq.$userId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"
            setRequestProperty("apikey", SUPABASE_ANON_KEY)
            setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
        }
        val code = conn.responseCode
        if (code !in 200..299) throw RuntimeException("Delete failed ($code)")
    }

    suspend fun adminListUsers(adminId: Int): List<AppUser> = withContext(Dispatchers.IO) {
        val raw = postRpc("admin_list_users", JSONObject().apply { put("p_admin_id", adminId) })
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    AppUser(
                        id = obj.getInt("id"),
                        username = obj.optString("username", ""),
                        email = obj.optString("email", ""),
                        role = obj.optString("role", "user"),
                        status = obj.optString("status", "pending"),
                        seriesCount = obj.optInt("series_count", 0)
                    )
                )
            }
        }
    }

    suspend fun adminManageUser(adminId: Int, targetId: Int, action: String): Boolean = withContext(Dispatchers.IO) {
        val raw = postRpc(
            "admin_manage_user",
            JSONObject().apply {
                put("p_admin_id", adminId)
                put("p_target_id", targetId)
                put("p_action", action)
            }
        )
        raw.trim() == "true"
    }
}
