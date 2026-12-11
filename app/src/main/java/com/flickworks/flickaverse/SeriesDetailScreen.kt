package com.flickworks.flickaverse

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private data class CastMember(val name: String, val role: String, val imageUrl: String?)
private data class TvMazeInfo(
    val rating: Double?,
    val premiered: String?,
    val metaLine: String?,
    val showStatus: String?,
    val language: String?,
    val imdbId: String?,
    val cast: List<CastMember>
)

@Composable
fun SeriesDetailScreen(
    item: SeriesItem,
    isDark: Boolean,
    onEdit: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var extra by remember(item.id) { mutableStateOf<TvMazeInfo?>(null) }

    LaunchedEffect(item.title) {
        extra = withContext(Dispatchers.IO) {
            try {
                val q = URLEncoder.encode(item.title, "UTF-8")
                val conn = (URL("https://api.tvmaze.com/singlesearch/shows?q=$q&embed=cast").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val rating = json.optJSONObject("rating")?.let { if (it.isNull("average")) null else it.optDouble("average") }
                val premiered = if (json.isNull("premiered")) null else json.optString("premiered")
                val genresArr = json.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (i in 0 until genresArr.length()) add(genresArr.getString(i))
                    }
                }
                val network = json.optJSONObject("network")?.optString("name")
                    ?: json.optJSONObject("webChannel")?.optString("name")
                val runtime = if (json.isNull("averageRuntime")) null else json.optInt("averageRuntime")
                val metaParts = listOfNotNull(
                    genres.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                    network?.takeIf { it.isNotBlank() },
                    runtime?.let { "${it}m / ep" }
                )
                val imdb = json.optJSONObject("externals")?.let { if (it.isNull("imdb")) null else it.optString("imdb") }
                val castArr = json.optJSONObject("_embedded")?.optJSONArray("cast")
                val cast = buildList {
                    if (castArr != null) {
                        for (i in 0 until minOf(6, castArr.length())) {
                            val c = castArr.getJSONObject(i)
                            val person = c.optJSONObject("person")
                            val charObj = c.optJSONObject("character")
                            add(
                                CastMember(
                                    name = person?.optString("name") ?: "Unknown",
                                    role = charObj?.optString("name") ?: "",
                                    imageUrl = person?.optJSONObject("image")?.optString("medium")
                                )
                            )
                        }
                    }
                }
                TvMazeInfo(
                    rating = rating,
                    premiered = premiered,
                    metaLine = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" | "),
                    showStatus = if (json.isNull("status")) null else json.optString("status"),
                    language = if (json.isNull("language")) null else json.optString("language"),
                    imdbId = imdb,
                    cast = cast
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    val bg = if (isDark) Color(0xFF070709) else Color(0xFFF6F6F9)
    val cardBg = if (isDark) Color(0x14FFFFFF) else Color.White
    val borderColor = if (isDark) Color(0x28FFFFFF) else Color(0x1A000000)
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val cinemaRed = Color(0xFFE50914)
    val pct = if (item.seasonsTotal > 0) ((item.seasonsWatched * 100f) / item.seasonsTotal).toInt().coerceIn(0, 100) else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textPrimary)
            }
            Button(
                onClick = onEdit,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = cinemaRed)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit in Studio", fontFamily = ManropeFont, color = Color.White, fontSize = 12.sp)
            }
        }

        // Poster + Badges Row
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = decodePosterModel(item.posterPath),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(130.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141418))
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = cinemaRed) {
                        Text(item.status, fontFamily = ManropeFont, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    if (item.year != null) {
                        Surface(shape = CircleShape, color = cardBg, border = BorderStroke(1.dp, borderColor)) {
                            Text("${item.year}", fontFamily = ManropeFont, color = textPrimary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                Text(item.title, fontFamily = SyneFont, color = textPrimary, fontSize = 22.sp)
                extra?.rating?.let {
                    Text("★ $it  •  ${extra?.premiered ?: ""}", fontFamily = ManropeFont, color = Color(0xFFFBBF24), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                extra?.metaLine?.let {
                    Text(it, fontFamily = ManropeFont, color = textMuted, fontSize = 12.sp)
                }
            }
        }

        // Synopsis
        Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderColor)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SYNOPSIS", fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(item.description ?: "No synopsis available yet for this title.", fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // Season Progress
        Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderColor)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Season Progress", fontFamily = ManropeFont, color = textMuted, fontSize = 12.sp)
                    Text("${item.seasonsWatched} of ${item.seasonsTotal} Seasons ($pct%)", fontFamily = ManropeFont, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = cinemaRed,
                    trackColor = if (isDark) Color(0x22FFFFFF) else Color(0x22000000)
                )
            }
        }

        // Quick Facts (Show Status, Language, IMDb)
        if (extra?.showStatus != null || extra?.language != null || extra?.imdbId != null) {
            Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderColor)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    extra?.showStatus?.let {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Show Status", fontFamily = ManropeFont, color = textMuted, fontSize = 12.sp)
                            Text(it, fontFamily = ManropeFont, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    extra?.language?.let {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Language", fontFamily = ManropeFont, color = textMuted, fontSize = 12.sp)
                            Text(it, fontFamily = ManropeFont, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    extra?.imdbId?.let { imdb ->
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.imdb.com/title/$imdb/")))
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("View on IMDb ↗", fontFamily = ManropeFont, color = Color(0xFFFBBF24), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Top Cast & Actors
        if (extra?.cast?.isNotEmpty() == true) {
            Text("TOP CAST & ACTORS", fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                extra!!.cast.forEach { c ->
                    Surface(shape = RoundedCornerShape(14.dp), color = cardBg, border = BorderStroke(1.dp, borderColor)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = c.imageUrl,
                                contentDescription = c.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF1E1E24))
                            )
                            Column {
                                Text(c.name, fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                if (c.role.isNotBlank()) {
                                    Text("as ${c.role}", fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // YouTube Trailer & Google Info Buttons
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val q = URLEncoder.encode("${item.title} official trailer", "UTF-8")
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")))
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = cinemaRed),
                modifier = Modifier.weight(1f).height(46.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Trailer", fontFamily = ManropeFont, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = {
                    val q = URLEncoder.encode("${item.title} IMDb cast", "UTF-8")
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")))
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.weight(1f).height(46.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = textPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Google Info", fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
