package com.flickworks.flickaverse

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private data class TvMazeSuggestion(
    val id: Int,
    val title: String,
    val year: String,
    val poster: String?,
    val summary: String
)

@Composable
fun AdminStudioScreen(
    isDark: Boolean,
    ownerEmail: String,
    allSeries: List<SeriesItem>,
    initialEdit: SeriesItem?,
    initialCategory: String = "series",
    onSaved: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = appColors(isDark)
    val statuses = listOf("Plan to Watch", "Watching", "Completed", "On Hold", "Dropped")

    var isEditMode by remember(initialEdit) { mutableStateOf(initialEdit != null) }
    var selectedEdit by remember { mutableStateOf(initialEdit) }
    var pickerQuery by remember { mutableStateOf("") }
    var category by remember(initialEdit, initialCategory) {
        mutableStateOf(
            if (initialEdit != null) initialEdit.category
            else if (initialCategory == "reality") "reality"
            else "series"
        )
    }
    var watchedSeasons by remember(initialEdit) {
        mutableStateOf(normalizeWatchedSeasons(initialEdit?.watchedSeasons))
    }
    var customSeasonInput by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(initialEdit?.title ?: "") }
    var total by remember { mutableStateOf(initialEdit?.seasonsTotal?.toString() ?: "") }
    var watched by remember { mutableStateOf(initialEdit?.seasonsWatched?.toString() ?: "0") }
    var status by remember { mutableStateOf(initialEdit?.status ?: "Plan to Watch") }
    var posterUrl by remember { mutableStateOf(initialEdit?.posterPath ?: "") }
    var desc by remember { mutableStateOf(initialEdit?.description ?: "") }
    var saving by remember { mutableStateOf(false) }
    var fetchingPoster by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    var suggestions by remember { mutableStateOf<List<TvMazeSuggestion>>(emptyList()) }
    var suppressSuggest by remember { mutableStateOf(false) }

    LaunchedEffect(title, selectedEdit) {
        if (selectedEdit != null || suppressSuggest || title.trim().length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        suggestions = withContext(Dispatchers.IO) {
            try {
                val q = URLEncoder.encode(title.trim(), "UTF-8")
                val conn = (URL("https://api.tvmaze.com/search/shows?q=$q").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                val arr = JSONArray(conn.inputStream.bufferedReader().readText())
                buildList {
                    for (i in 0 until minOf(5, arr.length())) {
                        val show = arr.getJSONObject(i).getJSONObject("show")
                        val rawSummary = if (show.isNull("summary")) "" else show.optString("summary", "")
                        val cleanSummary = rawSummary.replace(Regex("<[^>]*>"), "").trim()
                        val premiered = if (show.isNull("premiered")) "" else show.optString("premiered", "")
                        add(
                            TvMazeSuggestion(
                                id = show.getInt("id"),
                                title = show.optString("name", ""),
                                year = premiered.take(4),
                                poster = show.optJSONObject("image")?.optString("original")
                                    ?: show.optJSONObject("image")?.optString("medium"),
                                summary = cleanSummary
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val orig = BitmapFactory.decodeStream(stream) ?: return@withContext null
                        val maxW = 600
                        val bmp = if (orig.width > maxW) {
                            val h = (orig.height * maxW) / orig.width
                            Bitmap.createScaledBitmap(orig, maxW, h, true)
                        } else orig
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                        "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (encoded != null) {
                posterUrl = encoded
                err = ""
            } else {
                err = "Could not read selected image."
            }
        }
    }

    fun loadItem(item: SeriesItem?) {
        selectedEdit = item
        suppressSuggest = true
        category = if (item?.category == "reality") "reality" else if (item == null && initialCategory == "reality") "reality" else "series"
        watchedSeasons = normalizeWatchedSeasons(item?.watchedSeasons)
        customSeasonInput = ""
        title = item?.title ?: ""
        total = item?.seasonsTotal?.toString() ?: ""
        watched = item?.seasonsWatched?.toString() ?: "0"
        status = item?.status ?: "Plan to Watch"
        posterUrl = item?.posterPath ?: ""
        desc = item?.description ?: ""
        suggestions = emptyList()
        err = ""
    }

    val quickMatches = remember(allSeries, pickerQuery) {
        val q = pickerQuery.trim().lowercase()
        if (q.isEmpty()) emptyList() else allSeries.filter { it.title.lowercase().contains(q) }.take(6)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text(
                    text = if (selectedEdit != null) "Edit series" else "Add series",
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (selectedEdit != null) {
                TextButton(onClick = {
                    isEditMode = false
                    loadItem(null)
                    suppressSuggest = false
                }) {
                    Text("New", fontFamily = ManropeFont, color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Single-track segmented control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceAlt)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(false to "Add new", true to "Edit existing").forEach { (editTab, label) ->
                val active = isEditMode == editTab
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) colors.surface else Color.Transparent,
                    shadowElevation = if (active && !isDark) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            isEditMode = editTab
                            if (!editTab) {
                                loadItem(null)
                                suppressSuggest = false
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (editTab) Icons.Default.Edit else Icons.Default.Add,
                            contentDescription = null,
                            tint = if (active) colors.textPrimary else colors.textTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            fontFamily = ManropeFont,
                            color = if (active) colors.textPrimary else colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Quick find list (Edit Existing mode)
        AnimatedVisibility(
            visible = isEditMode,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    placeholder = { Text("Search your library to edit...", fontFamily = ManropeFont, fontSize = 13.sp, color = colors.textTertiary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AnimatedVisibility(
                    visible = quickMatches.isNotEmpty(),
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                    ) {
                        quickMatches.forEachIndexed { idx, m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        loadItem(m)
                                        pickerQuery = ""
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(m.title, fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(m.status, fontFamily = ManropeFont, color = statusColor(m.status, colors), fontSize = 12.sp)
                            }
                            if (idx < quickMatches.lastIndex) {
                                HorizontalDivider(color = colors.hairline)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.hairline)
            }
        }

        if (err.isNotEmpty()) {
            Text(err, color = colors.danger, fontFamily = ManropeFont, fontSize = 13.sp)
        }

        // Show type toggle (TV Series vs Reality Show)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Show type", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceAlt)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf("series" to "TV Series", "reality" to "Reality Show").forEach { (cat, label) ->
                    val active = category == cat
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) colors.surface else Color.Transparent,
                        shadowElevation = if (active && !isDark) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { category = cat }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                fontFamily = ManropeFont,
                                color = if (active) colors.textPrimary else colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Poster + Title row (directly on canvas — no outer box clutter)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceAlt)
                    .clickable { galleryLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = decodePosterModel(posterUrl),
                        contentDescription = "Poster preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Image, contentDescription = "Upload poster", tint = colors.textTertiary, modifier = Modifier.size(26.dp))
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        suppressSuggest = false
                        title = it
                    },
                    label = { Text("Title", fontFamily = ManropeFont, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(0.5.dp, colors.hairline),
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Upload", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(0.5.dp, colors.hairline),
                        onClick = {
                            val q = title.trim()
                            if (q.isBlank() || fetchingPoster) return@Surface
                            fetchingPoster = true
                            scope.launch {
                                try {
                                    val json = withContext(Dispatchers.IO) {
                                        val conn = URL("https://api.tvmaze.com/singlesearch/shows?q=${Uri.encode(q)}").openConnection() as HttpURLConnection
                                        conn.connectTimeout = 6000
                                        conn.readTimeout = 6000
                                        conn.inputStream.bufferedReader().readText()
                                    }
                                    val obj = JSONObject(json)
                                    val imgObj = obj.optJSONObject("image")
                                    val fetchedPoster = imgObj?.optString("original")?.takeIf { it.isNotBlank() }
                                        ?: imgObj?.optString("medium")?.takeIf { it.isNotBlank() }
                                    if (fetchedPoster != null) {
                                        posterUrl = fetchedPoster
                                        err = ""
                                    } else {
                                        err = "No poster found on TVMaze."
                                    }
                                } catch (_: Exception) {
                                    err = "Could not reach TVMaze."
                                } finally {
                                    fetchingPoster = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                if (fetchingPoster) "Fetching..." else "TVMaze",
                                fontFamily = ManropeFont,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // TVMaze Autocomplete Dropdown
        AnimatedVisibility(
            visible = suggestions.isNotEmpty(),
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
            ) {
                suggestions.forEachIndexed { idx, sg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                suppressSuggest = true
                                title = sg.title
                                if (sg.poster != null) posterUrl = sg.poster
                                if (sg.summary.isNotBlank()) desc = sg.summary
                                suggestions = emptyList()
                                scope.launch {
                                    val seasonsCount = withContext(Dispatchers.IO) {
                                        try {
                                            val conn = URL("https://api.tvmaze.com/shows/${sg.id}/seasons").openConnection() as HttpURLConnection
                                            if (conn.responseCode in 200..299) {
                                                JSONArray(conn.inputStream.bufferedReader().readText()).length()
                                            } else 0
                                        } catch (_: Exception) { 0 }
                                    }
                                    if (seasonsCount > 0) total = seasonsCount.toString()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = sg.poster,
                            contentDescription = sg.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 34.dp, height = 48.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors.surfaceAlt)
                        )
                        Column {
                            Text(sg.title, fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (sg.year.isNotBlank()) {
                                Text(sg.year, fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 12.sp)
                            }
                        }
                    }
                    if (idx < suggestions.lastIndex) {
                        HorizontalDivider(color = colors.hairline)
                    }
                }
            }
        }

        // Seasons section (sequential for TV Series, non-sequential picker for Reality Shows)
        if (category == "reality") {
            val totalNum = total.toIntOrNull() ?: 0
            val sortedPicked = normalizeWatchedSeasons(watchedSeasons)
            val maxGrid = maxOf(totalNum, sortedPicked.maxOrNull() ?: 0, 1).coerceAtMost(60)
            val seasonNums = (1..maxGrid).toList()

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = total,
                    onValueChange = { total = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Total seasons (e.g. 20 for Bigg Boss)", fontFamily = ManropeFont, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(0.5.dp, colors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (sortedPicked.isNotEmpty()) {
                                    "Watched: ${sortedPicked.size}${if (totalNum > 0) "/$totalNum" else ""}"
                                } else {
                                    "Pick seasons watched"
                                },
                                fontFamily = ManropeFont,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (totalNum > 0) {
                                    Text(
                                        "Select all",
                                        fontFamily = ManropeFont,
                                        color = colors.success,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            watchedSeasons = (1..totalNum).toList()
                                            status = "Completed"
                                        }
                                    )
                                }
                                if (sortedPicked.isNotEmpty()) {
                                    Text(
                                        "Clear",
                                        fontFamily = ManropeFont,
                                        color = colors.textTertiary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { watchedSeasons = emptyList() }
                                    )
                                }
                            }
                        }

                        if (sortedPicked.isNotEmpty()) {
                            Text(
                                sortedPicked.joinToString(", ") { "S$it" },
                                fontFamily = ManropeFont,
                                color = colors.success,
                                fontSize = 12.sp
                            )
                        }

                        SeasonChecklistGrid(
                            seasonNumbers = seasonNums,
                            watchedSeasons = sortedPicked,
                            colors = colors,
                            enabled = true,
                            onToggle = { num ->
                                val next = if (sortedPicked.contains(num)) {
                                    sortedPicked.filterNot { it == num }
                                } else {
                                    (sortedPicked + num).sorted()
                                }
                                watchedSeasons = next
                                if (totalNum > 0 && next.size >= totalNum) {
                                    status = "Completed"
                                }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customSeasonInput,
                                onValueChange = { customSeasonInput = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("Season # (e.g. 20)", fontFamily = ManropeFont, fontSize = 12.sp, color = colors.textTertiary) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceAlt,
                                border = BorderStroke(0.5.dp, colors.hairline),
                                modifier = Modifier
                                    .height(50.dp)
                                    .clickable {
                                        val n = customSeasonInput.toIntOrNull() ?: return@clickable
                                        if (n !in 1..255) return@clickable
                                        watchedSeasons = normalizeWatchedSeasons(watchedSeasons + n)
                                        if (n > totalNum) total = n.toString()
                                        customSeasonInput = ""
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+ Add", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = total,
                    onValueChange = { total = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Total seasons", fontFamily = ManropeFont, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = watched,
                    onValueChange = { watched = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Watched", fontFamily = ManropeFont, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Status chips
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Status", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statuses.forEach { st ->
                    val sel = status == st
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) colors.accent else colors.surfaceAlt,
                        border = if (sel) null else BorderStroke(0.5.dp, colors.hairline),
                        modifier = Modifier.clickable { status = st }
                    ) {
                        Text(
                            st,
                            fontFamily = ManropeFont,
                            color = if (sel) Color.White else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Poster URL (optional manual link)
        OutlinedTextField(
            value = if (posterUrl.startsWith("data:image")) "Uploaded image ready" else posterUrl,
            onValueChange = { posterUrl = it },
            label = { Text("Poster URL (optional)", fontFamily = ManropeFont, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Notes / overview
        OutlinedTextField(
            value = desc,
            onValueChange = { desc = it },
            label = { Text("Notes / overview", fontFamily = ManropeFont, fontSize = 12.sp) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (selectedEdit != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.danger.copy(alpha = 0.12f),
                    onClick = {
                        if (saving) return@Surface
                        scope.launch {
                            saving = true
                            try {
                                FirebaseRepo.deleteSeries(selectedEdit!!.docId)
                                onSaved(selectedEdit!!.category)
                            } catch (e: Exception) {
                                err = e.message ?: "Delete failed"
                                saving = false
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete series", tint = colors.danger, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Button(
                onClick = {
                    if (title.isBlank()) {
                        err = "Enter a series title."
                        return@Button
                    }
                    val t = total.toIntOrNull() ?: 0
                    val cleanPicked = if (category == "reality") normalizeWatchedSeasons(watchedSeasons) else emptyList()
                    val w = if (category == "reality") cleanPicked.size else (watched.toIntOrNull() ?: 0)
                    if (category != "reality" && t > 0 && w > t) {
                        err = "Watched cannot exceed total seasons."
                        return@Button
                    }
                    val finalStatus = if (t > 0 && w >= t) "Completed" else status
                    val targetOwner = selectedEdit?.ownerEmail?.ifBlank { ownerEmail } ?: ownerEmail
                    scope.launch {
                        saving = true
                        try {
                            FirebaseRepo.saveSeries(
                                docId = selectedEdit?.docId,
                                ownerEmail = targetOwner,
                                title = title.trim(),
                                seasonsTotal = t,
                                seasonsWatched = w,
                                status = finalStatus,
                                description = desc.trim().ifEmpty { null },
                                posterPath = posterUrl.trim().ifEmpty { null },
                                category = category,
                                watchedSeasons = cleanPicked
                            )
                            onSaved(category)
                        } catch (e: Exception) {
                            err = e.message ?: "Save failed"
                            saving = false
                        }
                    }
                },
                enabled = !saving,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text(
                    if (saving) "Saving..." else if (selectedEdit != null) "Save changes" else "Add to library",
                    fontFamily = ManropeFont,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
