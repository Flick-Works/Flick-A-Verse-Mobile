package com.flickworks.flickaverse

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private data class CastMember(val name: String, val role: String, val imageUrl: String?)
private data class TvMazeInfo(
    val rating: Double?,
    val premiered: String?,
    val genres: List<String>,
    val network: String?,
    val runtime: Int?,
    val showStatus: String?,
    val language: String?,
    val imdbId: String?,
    val cast: List<CastMember>
)

@Composable
fun SeriesDetailScreen(
    item: SeriesItem,
    isDark: Boolean,
    ownerEmail: String = "",
    canEdit: Boolean = true,
    onSeasonToggled: ((SeriesItem) -> Unit)? = null,
    onEdit: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = appColors(isDark)
    var currentItem by remember(item.docId, item.id) { mutableStateOf(item) }
    var togglingSeason by remember { mutableStateOf(false) }
    var toggleError by remember { mutableStateOf("") }
    var extra by remember(currentItem.id) { mutableStateOf<TvMazeInfo?>(null) }

    LaunchedEffect(currentItem.title) {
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
                val imdb = json.optJSONObject("externals")?.let { if (it.isNull("imdb")) null else it.optString("imdb") }
                val castArr = json.optJSONObject("_embedded")?.optJSONArray("cast")
                val cast = buildList {
                    if (castArr != null) {
                        for (i in 0 until minOf(10, castArr.length())) {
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
                    genres = genres,
                    network = network?.takeIf { it.isNotBlank() },
                    runtime = runtime,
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

    val pct = if (currentItem.seasonsTotal > 0) ((currentItem.seasonsWatched * 100f) / currentItem.seasonsTotal).toInt().coerceIn(0, 100) else 0
    var progressStarted by remember(currentItem.id) { mutableStateOf(false) }
    LaunchedEffect(currentItem.id) { progressStarted = true }
    val animatedProgress by animateFloatAsState(
        targetValue = if (progressStarted) pct / 100f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "detailProgress"
    )
    val posterModel = decodePosterModel(currentItem.posterPath)
    val badgeColor = statusColor(currentItem.status, colors)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // Editorial Backdrop Hero
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
            ) {
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (isDark) 0.35f else 0.22f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.bg.copy(alpha = 0.25f),
                                    colors.bg.copy(alpha = 0.72f),
                                    colors.bg
                                )
                            )
                        )
                )

                // Top overlay controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.bg.copy(alpha = 0.6f),
                        onClick = onBack
                    ) {
                        Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.bg.copy(alpha = 0.6f),
                        onClick = onEdit
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                            Text("Edit", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Poster + title pinned cleanly at bottom of hero
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(110.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceAlt)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp)
                    ) {
                        Text(
                            item.title,
                            fontFamily = ManropeFont,
                            color = colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 26.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaYear = item.year?.toString() ?: extra?.premiered?.take(4)
                        val metaLine = listOfNotNull(metaYear, extra?.network, extra?.runtime?.let { "${it}m" }).joinToString(" · ")
                        if (metaLine.isNotEmpty()) {
                            Text(
                                metaLine,
                                fontFamily = ManropeFont,
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(badgeColor))
                                Text(currentItem.status, fontFamily = ManropeFont, color = badgeColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            extra?.rating?.let { rating ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                                    Text("$rating", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Primary actions
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val q = URLEncoder.encode("${item.title} official trailer", "UTF-8")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")))
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Trailer", fontFamily = ManropeFont, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(0.5.dp, colors.hairline),
                        onClick = {
                            val uri = if (extra?.imdbId != null) {
                                "https://www.imdb.com/title/${extra!!.imdbId}/"
                            } else {
                                "https://www.google.com/search?q=" + URLEncoder.encode("${item.title} IMDb cast", "UTF-8")
                            }
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                        },
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (extra?.imdbId != null) Icons.AutoMirrored.Filled.OpenInNew else Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (extra?.imdbId != null) "IMDb" else "Search",
                                fontFamily = ManropeFont,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Genres inline
                AnimatedVisibility(
                    visible = extra?.genres?.isNotEmpty() == true,
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (extra?.genres ?: emptyList()).forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colors.surfaceAlt
                            ) {
                                Text(
                                    genre,
                                    fontFamily = ManropeFont,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Progress section (flat, hairline separated)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (currentItem.category == "reality") "Watched seasons" else "Progress",
                            fontFamily = ManropeFont,
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            if (currentItem.seasonsTotal > 0) {
                                "${currentItem.seasonsWatched} of ${currentItem.seasonsTotal}  ·  $pct%"
                            } else {
                                "${currentItem.seasonsWatched} watched"
                            },
                            fontFamily = ManropeFont,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = if (currentItem.status == "Completed") colors.success else colors.accent,
                        trackColor = colors.surfaceAlt
                    )

                    if (currentItem.category == "reality") {
                        val watchedList = normalizeWatchedSeasons(currentItem.watchedSeasons)
                        val maxN = maxOf(
                            currentItem.seasonsTotal,
                            watchedList.maxOrNull() ?: 0
                        )
                        val seasonNums = (1..maxN).toList()
                        val allowToggle = canEdit && currentItem.docId.isNotBlank() && (currentItem.ownerEmail.isNotBlank() || ownerEmail.isNotBlank())
                        Text(
                            text = buildString {
                                if (watchedList.isNotEmpty()) {
                                    append("Watched: ")
                                    append(watchedList.joinToString(", ") { "S$it" })
                                } else {
                                    append("No seasons marked yet")
                                }
                                if (allowToggle) append("  ·  Tap to toggle")
                            },
                            fontFamily = ManropeFont,
                            color = colors.textTertiary,
                            fontSize = 12.sp
                        )
                        if (toggleError.isNotEmpty()) {
                            Text(
                                toggleError,
                                fontFamily = ManropeFont,
                                color = colors.danger,
                                fontSize = 12.sp
                            )
                        }
                        if (seasonNums.isNotEmpty()) {
                            SeasonChecklistGrid(
                                seasonNumbers = seasonNums,
                                watchedSeasons = watchedList,
                                colors = colors,
                                enabled = allowToggle && !togglingSeason,
                                onToggle = { seasonNum ->
                                    val prev = currentItem
                                    val nextList = if (watchedList.contains(seasonNum)) {
                                        watchedList.filterNot { it == seasonNum }
                                    } else {
                                        (watchedList + seasonNum).sorted()
                                    }
                                    val nextCount = nextList.size
                                    val nextStatus = when {
                                        prev.seasonsTotal > 0 && nextCount >= prev.seasonsTotal -> "Completed"
                                        nextCount == 0 && prev.status == "Completed" -> "Plan to Watch"
                                        nextCount > 0 && (prev.status == "Plan to Watch" || prev.status == "Completed") -> "Watching"
                                        else -> prev.status
                                    }
                                    val updated = prev.copy(
                                        category = "reality",
                                        watchedSeasons = nextList,
                                        seasonsWatched = nextCount,
                                        status = nextStatus
                                    )
                                    toggleError = ""
                                    togglingSeason = true
                                    currentItem = updated
                                    onSeasonToggled?.invoke(updated)
                                    scope.launch {
                                        try {
                                            FirebaseRepo.saveSeries(
                                                docId = prev.docId,
                                                ownerEmail = prev.ownerEmail.ifBlank { ownerEmail },
                                                title = updated.title,
                                                seasonsTotal = updated.seasonsTotal,
                                                seasonsWatched = nextCount,
                                                status = nextStatus,
                                                description = updated.description,
                                                posterPath = updated.posterPath,
                                                category = "reality",
                                                watchedSeasons = nextList
                                            )
                                        } catch (e: Exception) {
                                            currentItem = prev
                                            onSeasonToggled?.invoke(prev)
                                            toggleError = e.message ?: "Failed to update season"
                                        } finally {
                                            togglingSeason = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.hairline)

                // Synopsis
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Overview",
                        fontFamily = ManropeFont,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        item.description ?: "No overview added yet.",
                        fontFamily = ManropeFont,
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }

                // Compact key/value metadata
                if (extra?.showStatus != null || extra?.language != null) {
                    HorizontalDivider(color = colors.hairline)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        extra?.showStatus?.let {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Status", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 11.sp)
                                Text(it, fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        extra?.language?.let {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Language", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 11.sp)
                                Text(it, fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Horizontal cast strip
                AnimatedVisibility(
                    visible = extra?.cast?.isNotEmpty() == true,
                    enter = fadeIn(tween(360)) + slideInVertically(tween(360)) { it / 6 }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = colors.hairline)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Cast",
                            fontFamily = ManropeFont,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            (extra?.cast ?: emptyList()).forEach { c ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(74.dp)
                                ) {
                                    AsyncImage(
                                        model = c.imageUrl,
                                        contentDescription = c.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceAlt)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        c.name,
                                        fontFamily = ManropeFont,
                                        color = colors.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (c.role.isNotBlank()) {
                                        Text(
                                            c.role,
                                            fontFamily = ManropeFont,
                                            color = colors.textTertiary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
