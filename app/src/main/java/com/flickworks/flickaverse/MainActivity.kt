package com.flickworks.flickaverse

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val CinemaRed = Color(0xFFE50914)

internal fun decodePosterModel(posterPath: String?): Any? {
    if (posterPath.isNullOrBlank()) return null
    if (posterPath.startsWith("data:image")) {
        val commaIdx = posterPath.indexOf(',')
        if (commaIdx != -1) {
            return try {
                Base64.decode(posterPath.substring(commaIdx + 1), Base64.DEFAULT)
            } catch (_: Exception) {
                null
            }
        }
    }
    return posterPath
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Twitter / X style single seamless exit animation (zero double-splash)
        splashScreen.setOnExitAnimationListener { splashView ->
            val icon = splashView.iconView
            val root = splashView.view

            val shrinkX = ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 0.82f).apply {
                duration = 140L
                interpolator = DecelerateInterpolator()
            }
            val shrinkY = ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 0.82f).apply {
                duration = 140L
                interpolator = DecelerateInterpolator()
            }

            val zoomX = ObjectAnimator.ofFloat(icon, View.SCALE_X, 0.82f, 10f).apply {
                duration = 320L
                interpolator = AccelerateInterpolator()
            }
            val zoomY = ObjectAnimator.ofFloat(icon, View.SCALE_Y, 0.82f, 10f).apply {
                duration = 320L
                interpolator = AccelerateInterpolator()
            }
            val iconFade = ObjectAnimator.ofFloat(icon, View.ALPHA, 1f, 0f).apply {
                duration = 220L
                startDelay = 80L
            }
            val bgFade = ObjectAnimator.ofFloat(root, View.ALPHA, 1f, 0f).apply {
                duration = 240L
                startDelay = 80L
            }

            val shrinkSet = AnimatorSet().apply {
                playTogether(shrinkX, shrinkY)
                startDelay = 100L
            }
            val expandSet = AnimatorSet().apply {
                playTogether(zoomX, zoomY, iconFade, bgFade)
            }
            AnimatorSet().apply {
                playSequentially(shrinkSet, expandSet)
                doOnEnd { splashView.remove() }
                start()
            }
        }

        enableEdgeToEdge()
        setContent {
            FlickAVerseRoot()
        }
    }
}

@Composable
fun FlickAVerseRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("flick_prefs", Context.MODE_PRIVATE) }
    var isDark by remember { mutableStateOf(prefs.getBoolean("is_dark", true)) }
    var isLoggedIn by remember { mutableStateOf(prefs.getBoolean("remember_me", false) && !prefs.getString("user_email", "").isNullOrBlank()) }
    var userRole by remember { mutableStateOf(prefs.getString("user_role", "user") ?: "user") }
    var userEmail by remember { mutableStateOf(prefs.getString("user_email", "") ?: "") }

    val colorScheme = if (isDark) {
        darkColorScheme(
            background = Color(0xFF0D0D0F),
            surface = Color(0xFF151518),
            surfaceVariant = Color(0xFF1D1D22),
            primary = CinemaRed
        )
    } else {
        lightColorScheme(
            background = Color(0xFFFAFAFC),
            surface = Color.White,
            surfaceVariant = Color(0xFFF0F0F4),
            primary = CinemaRed
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        if (!isLoggedIn) {
            LoginScreen(
                isDark = isDark,
                onSuccess = { role, email, remember ->
                    userRole = role
                    userEmail = email
                    prefs.edit()
                        .putBoolean("remember_me", remember)
                        .putString("user_role", role)
                        .putString("user_email", email)
                        .apply()
                    isLoggedIn = true
                }
            )
        } else {
            FlickAVerseHome(
                isDark = isDark,
                userRole = userRole,
                userEmail = userEmail,
                onToggleTheme = { dark ->
                    isDark = dark
                    prefs.edit().putBoolean("is_dark", dark).apply()
                },
                onLogout = {
                    FirebaseRepo.auth.signOut()
                    prefs.edit()
                        .putBoolean("remember_me", false)
                        .remove("user_role")
                        .remove("user_email")
                        .apply()
                    userRole = "user"
                    userEmail = ""
                    isLoggedIn = false
                }
            )
        }
    }
}

@Composable
fun FlickAVerseHome(
    isDark: Boolean,
    userRole: String,
    userEmail: String,
    onToggleTheme: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val backdrop = rememberLayerBackdrop()

    val cacheFile = remember(userEmail) { File(context.filesDir, "series_cache_${userEmail.hashCode()}.json") }
    var series by remember {
        mutableStateOf<List<SeriesItem>>(
            try {
                if (cacheFile.exists()) {
                    val arr = JSONArray(cacheFile.readText())
                    buildList {
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            add(
                                SeriesItem(
                                    id = o.getInt("id"),
                                    userId = 0,
                                    title = o.optString("title", ""),
                                    year = if (o.isNull("year")) null else o.optInt("year"),
                                    seasonsTotal = o.optInt("seasonsTotal", 0),
                                    seasonsWatched = o.optInt("seasonsWatched", 0),
                                    status = o.optString("status", "Plan to Watch"),
                                    description = if (o.isNull("description")) null else o.optString("description"),
                                    posterPath = if (o.isNull("posterPath")) null else o.optString("posterPath"),
                                    docId = o.optString("docId", ""),
                                    ownerEmail = o.optString("ownerEmail", userEmail),
                                    category = if (o.optString("category", "series") == "reality") "reality" else "series",
                                    watchedSeasons = o.optJSONArray("watchedSeasons")?.let { ws ->
                                        buildList {
                                            for (j in 0 until ws.length()) add(ws.optInt(j))
                                        }.filter { it in 1..255 }.distinct().sorted()
                                    } ?: emptyList()
                                )
                            )
                        }
                    }
                } else emptyList()
            } catch (_: Exception) { emptyList() }
        )
    }
    var loading by remember { mutableStateOf(series.isEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeSection by remember { mutableStateOf("series") }
    var studioDefaultCategory by remember { mutableStateOf("series") }
    var activeStatus by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var selectedIsReadOnly by remember { mutableStateOf(false) }
    var showAdminStudio by remember { mutableStateOf(false) }
    var showSuperAdmin by remember { mutableStateOf(false) }
    var inspectingUserEmail by remember { mutableStateOf<String?>(null) }
    var showProfile by remember { mutableStateOf(false) }
    var returnToProfile by remember { mutableStateOf(false) }
    var friendProfileEmail by remember { mutableStateOf<String?>(null) }
    var friendSeriesList by remember { mutableStateOf<List<SeriesItem>>(emptyList()) }
    var drawerFriendId by remember { mutableStateOf("") }
    var drawerFriendError by remember { mutableStateOf("") }
    var pendingApprovals by remember { mutableIntStateOf(0) }
    var editingItem by remember { mutableStateOf<SeriesItem?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var bottomTab by remember { mutableIntStateOf(0) }

    val colors = appColors(isDark)

    BackHandler {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            selectedSeries != null -> selectedSeries = null
            showSuperAdmin -> showSuperAdmin = false
            showAdminStudio -> {
                editingItem = null
                showAdminStudio = false
                bottomTab = 0
            }
            else -> showExitConfirm = true
        }
    }

    fun writeSeriesCache(list: List<SeriesItem>) {
        if (inspectingUserEmail != null) return
        try {
            val arr = JSONArray()
            list.forEach { s ->
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("userId", s.userId)
                    put("title", s.title)
                    put("year", s.year ?: JSONObject.NULL)
                    put("seasonsTotal", s.seasonsTotal)
                    put("seasonsWatched", s.seasonsWatched)
                    put("status", s.status)
                    put("description", s.description ?: JSONObject.NULL)
                    put("posterPath", s.posterPath ?: JSONObject.NULL)
                    put("docId", s.docId)
                    put("ownerEmail", s.ownerEmail)
                    put("category", s.category)
                    put("watchedSeasons", JSONArray(s.watchedSeasons))
                })
            }
            cacheFile.writeText(arr.toString())
        } catch (_: Exception) {}
    }

    fun reloadSeries() {
        scope.launch {
            try {
                val targetEmail = inspectingUserEmail ?: userEmail
                val fresh = FirebaseRepo.fetchSeries(targetEmail)
                series = fresh
                writeSeriesCache(fresh)
                if (userRole == "super_admin") {
                    pendingApprovals = FirebaseRepo.listUsers(userEmail).count { it.status == "pending" }
                }
            } catch (e: Exception) {
                if (series.isEmpty()) errorMsg = e.message ?: "Failed to load"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(userEmail, inspectingUserEmail) { reloadSeries() }

    if (friendProfileEmail != null) {
        ProfileScreen(
            isDark = isDark,
            userEmail = friendProfileEmail!!,
            seriesList = friendSeriesList,
            isReadOnly = true,
            onSeriesClick = {
                selectedSeries = it
                selectedIsReadOnly = true
                returnToProfile = true
            },
            onBack = { friendProfileEmail = null }
        )
        return
    }

    if (showProfile) {
        ProfileScreen(
            isDark = isDark,
            userEmail = userEmail,
            seriesList = series,
            onSearchFriend = { fid ->
                scope.launch {
                    val found = FirebaseRepo.findUserByFriendId(fid)
                    if (found != null) {
                        friendSeriesList = FirebaseRepo.fetchSeries(found.email)
                        friendProfileEmail = found.email
                    }
                }
            },
            onSeriesClick = {
                selectedSeries = it
                selectedIsReadOnly = false
                showProfile = false
                returnToProfile = true
            },
            onBack = {
                showProfile = false
                bottomTab = when (activeStatus) {
                    "Watching" -> 1
                    "Completed" -> 2
                    else -> 0
                }
            }
        )
        return
    }

    if (showSuperAdmin && userRole == "super_admin") {
        SuperAdminScreen(
            isDark = isDark,
            adminEmail = userEmail,
            onPendingCountChanged = { pendingApprovals = it },
            onInspectUser = { email ->
                searchQuery = ""
                activeStatus = "All"
                inspectingUserEmail = email
                showSuperAdmin = false
            },
            onBack = { showSuperAdmin = false }
        )
        return
    }

    if (selectedSeries != null) {
        SeriesDetailScreen(
            item = selectedSeries!!,
            isDark = isDark,
            ownerEmail = inspectingUserEmail ?: userEmail,
            canEdit = !selectedIsReadOnly,
            onSeasonToggled = { updated ->
                selectedSeries = updated
                val nextList = series.map { if (it.docId == updated.docId && updated.docId.isNotBlank()) updated else it }
                series = nextList
                writeSeriesCache(nextList)
            },
            onEdit = {
                editingItem = selectedSeries
                studioDefaultCategory = selectedSeries!!.category
                selectedSeries = null
                bottomTab = 3
                showAdminStudio = true
            },
            onBack = {
                selectedSeries = null
                selectedIsReadOnly = false
                if (returnToProfile) {
                    showProfile = true
                    returnToProfile = false
                }
            }
        )
        return
    }

    val statuses = listOf("All", "Plan to Watch", "Watching", "Completed", "On Hold", "Dropped")
    val sectionSeries = remember(series, activeSection) {
        series.filter { if (activeSection == "reality") it.category == "reality" else it.category != "reality" }
    }
    val realityCount = remember(series) { series.count { it.category == "reality" } }
    val counts = remember(sectionSeries) {
        statuses.associateWith { st ->
            if (st == "All") sectionSeries.size else sectionSeries.count { it.status == st }
        }
    }
    val filtered = remember(sectionSeries, activeStatus, searchQuery) {
        val q = searchQuery.trim().lowercase()
        sectionSeries.filter {
            (activeStatus == "All" || it.status == activeStatus) &&
                (q.isEmpty() || it.title.lowercase().contains(q))
        }
    }

    val textPrimary = colors.textPrimary
    val textMuted = colors.textSecondary
    val drawerBg = colors.surface

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = drawerBg,
                modifier = Modifier.width(276.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.flick_logo),
                                contentDescription = "Flick-A-Verse",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                            )
                            Column {
                                Text("Flick-A-Verse", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text("v${BuildConfig.VERSION_NAME}", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 11.sp)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = colors.hairline)
                        Spacer(Modifier.height(10.dp))

                        statuses.forEach { st ->
                            val selected = activeStatus == st
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.surfaceAlt else Color.Transparent)
                                    .clickable {
                                        activeStatus = st
                                        bottomTab = when (st) {
                                            "All" -> 0
                                            "Watching" -> 1
                                            "Completed" -> 2
                                            else -> 0
                                        }
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) colors.accent else colors.textTertiary.copy(alpha = 0.45f))
                                    )
                                    Text(
                                        st,
                                        fontFamily = ManropeFont,
                                        color = if (selected) colors.textPrimary else colors.textSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                                Text(
                                    "${counts[st] ?: 0}",
                                    fontFamily = ManropeFont,
                                    color = if (selected) colors.textPrimary else colors.textTertiary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // Bottom flat actions
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        HorizontalDivider(color = colors.hairline)
                        Spacer(Modifier.height(6.dp))

                        if (userRole == "super_admin") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        scope.launch { drawerState.close() }
                                        showSuperAdmin = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Default.SupervisorAccount, contentDescription = "Users", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                                    Text("Manage users", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (pendingApprovals > 0) {
                                    Surface(shape = CircleShape, color = colors.accent) {
                                        Text("$pendingApprovals", fontFamily = ManropeFont, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    showSettings = true
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Settings", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                if (userEmail.isNotBlank()) {
                                    Text(userEmail, fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            AnimatedContent(
                targetState = showAdminStudio,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "mainContentSwitch",
                modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)
            ) { inStudio ->
            if (inStudio) {
                AdminStudioScreen(
                    isDark = isDark,
                    ownerEmail = userEmail,
                    allSeries = series,
                    initialEdit = editingItem,
                    initialCategory = studioDefaultCategory,
                    onSaved = { savedCategory ->
                        editingItem = null
                        studioDefaultCategory = "series"
                        activeSection = if (savedCategory == "reality") "reality" else "series"
                        activeStatus = "All"
                        showAdminStudio = false
                        bottomTab = 0
                        reloadSeries()
                    },
                    onBack = {
                        editingItem = null
                        studioDefaultCategory = "series"
                        showAdminStudio = false
                        bottomTab = 0
                    }
                )
            } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Flat editorial topbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (inspectingUserEmail != null) {
                            IconButton(onClick = {
                                searchQuery = ""
                                activeStatus = "All"
                                inspectingUserEmail = null
                                showSuperAdmin = true
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Back to users", tint = colors.textPrimary)
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = colors.textPrimary)
                            }
                        }
                        if (inspectingUserEmail == null) {
                            Image(
                                painter = painterResource(id = R.drawable.flick_logo),
                                contentDescription = "Flick-A-Verse",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                            )
                        }
                        Text(
                            text = inspectingUserEmail ?: "Flick-A-Verse",
                            fontFamily = ManropeFont,
                            color = colors.textPrimary,
                            fontSize = if (inspectingUserEmail != null) 14.sp else 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceAlt,
                        modifier = Modifier.width(138.dp).height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text("Search", fontFamily = ManropeFont, fontSize = 13.sp, color = colors.textTertiary)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(
                                        fontFamily = ManropeFont,
                                        fontSize = 13.sp,
                                        color = colors.textPrimary
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Minimal Series / Reality Shows section toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceAlt)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(
                        "series" to "Series (${series.size - realityCount})",
                        "reality" to "Reality Shows ($realityCount)"
                    ).forEach { (key, label) ->
                        val active = activeSection == key
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) colors.surface else Color.Transparent,
                            shadowElevation = if (active && !isDark) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    activeSection = key
                                    activeStatus = "All"
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    fontFamily = ManropeFont,
                                    color = if (active) colors.textPrimary else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Quiet section header + hairline divider
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        activeStatus,
                        fontFamily = ManropeFont,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${filtered.size}",
                        fontFamily = ManropeFont,
                        color = colors.textTertiary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(horizontal = 16.dp))

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                } else if (errorMsg != null) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(errorMsg!!, color = colors.danger, fontFamily = ManropeFont, fontSize = 13.sp)
                    }
                } else if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Default.Movie,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text("Nothing here yet", fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (activeSection == "reality") "Add your first reality show" else "Add your first series",
                                fontFamily = ManropeFont,
                                color = colors.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    editingItem = null
                                    studioDefaultCategory = activeSection
                                    bottomTab = 3
                                    showAdminStudio = true
                                }
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.docId.ifBlank { "${it.id}_${it.title}" } }) { item ->
                            SeriesCard(
                                item = item,
                                colors = colors,
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    selectedIsReadOnly = false
                                    selectedSeries = item
                                }
                            )
                        }
                    }
                }
            }
            }
            }

            // Bottom Liquid Glass Navbar with Hold & Drag (hidden when Super Admin inspects a user)
            if (inspectingUserEmail == null) {
                LiquidBottomTabs(
                selectedTabIndex = { bottomTab },
                onTabSelected = { idx ->
                    bottomTab = idx
                    when (idx) {
                        0 -> { showAdminStudio = false; activeStatus = "All" }
                        1 -> { showAdminStudio = false; activeStatus = "Watching" }
                        2 -> { showAdminStudio = false; activeStatus = "Completed" }
                        3 -> {
                            editingItem = null
                            showAdminStudio = true
                        }
                        4 -> {
                            showAdminStudio = false
                            showProfile = true
                        }
                    }
                },
                backdrop = backdrop,
                tabsCount = 5,
                isDark = isDark,
                accentColor = CinemaRed,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
            ) {
                LiquidBottomTab(onClick = { bottomTab = 0; showAdminStudio = false; activeStatus = "All" }) {
                    Icon(Icons.Default.Home, contentDescription = "Library", tint = if (bottomTab == 0) CinemaRed else textPrimary, modifier = Modifier.size(20.dp))
                    Text("Library", fontFamily = ManropeFont, fontSize = 10.sp, color = if (bottomTab == 0) CinemaRed else textMuted)
                }
                LiquidBottomTab(onClick = { bottomTab = 1; showAdminStudio = false; activeStatus = "Watching" }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Watching", tint = if (bottomTab == 1) CinemaRed else textPrimary, modifier = Modifier.size(20.dp))
                    Text("Watching", fontFamily = ManropeFont, fontSize = 10.sp, color = if (bottomTab == 1) CinemaRed else textMuted)
                }
                LiquidBottomTab(onClick = { bottomTab = 2; showAdminStudio = false; activeStatus = "Completed" }) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = if (bottomTab == 2) CinemaRed else textPrimary, modifier = Modifier.size(20.dp))
                    Text("Done", fontFamily = ManropeFont, fontSize = 10.sp, color = if (bottomTab == 2) CinemaRed else textMuted)
                }
                LiquidBottomTab(onClick = {
                    bottomTab = 3
                    editingItem = null
                    showAdminStudio = true
                }) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = "Studio", tint = if (bottomTab == 3) CinemaRed else textPrimary, modifier = Modifier.size(20.dp))
                    Text("Studio", fontFamily = ManropeFont, fontSize = 10.sp, color = if (bottomTab == 3) CinemaRed else textMuted)
                }
                LiquidBottomTab(onClick = {
                    bottomTab = 4
                    showAdminStudio = false
                    showProfile = true
                }) {
                    Icon(Icons.Default.Person, contentDescription = "Profile", tint = if (bottomTab == 4) CinemaRed else textPrimary, modifier = Modifier.size(20.dp))
                    Text("Profile", fontFamily = ManropeFont, fontSize = 10.sp, color = if (bottomTab == 4) CinemaRed else textMuted)
                }
            }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            colors = colors,
            isDark = isDark,
            onToggleTheme = onToggleTheme,
            onLogout = {
                showSettings = false
                onLogout()
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = colors.surface,
            title = { Text("Exit Flick-A-Verse?", fontFamily = ManropeFont, color = colors.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = { Text("Are you sure you want to close the app?", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = { (context as? Activity)?.finish() },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                ) {
                    Text("Exit", fontFamily = ManropeFont, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Cancel", fontFamily = ManropeFont, color = colors.textSecondary)
                }
            }
        )
    }
}

/**
 * Borderless, editorial poster card (Letterboxd / Serializd style).
 */
@Composable
private fun SeriesCard(
    item: SeriesItem,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pct = if (item.seasonsTotal > 0) ((item.seasonsWatched * 100f) / item.seasonsTotal).toInt().coerceIn(0, 100) else 0
    val sColor = statusColor(item.status, colors)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "cardPress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        val watchedList = remember(item.watchedSeasons) { normalizeWatchedSeasons(item.watchedSeasons) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceAlt)
        ) {
            AsyncImage(
                model = decodePosterModel(item.posterPath),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Whisper-thin progress line tucked neatly along bottom edge of poster
            if (pct > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(pct / 100f)
                            .background(if (item.status == "Completed") colors.success else colors.accent)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                item.title,
                fontFamily = ManropeFont,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.category == "reality" && watchedList.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    watchedList.take(3).forEach { num ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = colors.success.copy(alpha = 0.16f)
                        ) {
                            Text(
                                "S$num",
                                fontFamily = ManropeFont,
                                color = colors.success,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (watchedList.size > 3) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = colors.surfaceAlt
                        ) {
                            Text(
                                "+${watchedList.size - 3}",
                                fontFamily = ManropeFont,
                                color = colors.textTertiary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    "S${item.seasonsWatched}/${item.seasonsTotal}",
                    fontFamily = ManropeFont,
                    color = colors.textTertiary,
                    fontSize = 11.sp
                )
                Text("·", color = colors.textTertiary, fontSize = 11.sp)
                Text(
                    item.status,
                    fontFamily = ManropeFont,
                    color = sColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean ModalBottomSheet for Settings — also houses the creator credits
 * ("Made by Flick", GitHub, Instagram, X) moved out of the user Profile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    colors: AppColors,
    isDark: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmLogout by remember { mutableStateOf(false) }
    val isPasswordUser = remember {
        FirebaseRepo.auth.currentUser?.providerData?.any { it.providerId == "password" } == true
    }
    var resetMsg by remember { mutableStateOf("") }
    var resetIsError by remember { mutableStateOf(false) }
    val sheetScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = colors.surface,
            title = { Text("Sign out?", fontFamily = ManropeFont, color = colors.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = { Text("You can sign back in anytime.", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger)
                ) {
                    Text("Sign out", fontFamily = ManropeFont, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("Cancel", fontFamily = ManropeFont, color = colors.textSecondary)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.textTertiary.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Settings",
                fontFamily = ManropeFont,
                color = colors.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Appearance toggle row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Dark mode",
                        fontFamily = ManropeFont,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = isDark,
                    onCheckedChange = onToggleTheme,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accent
                    )
                )
            }

            // Account actions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPasswordUser) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceAlt)
                            .clickable {
                                val email = FirebaseRepo.auth.currentUser?.email ?: return@clickable
                                sheetScope.launch {
                                    try {
                                        FirebaseRepo.auth.sendPasswordResetEmail(email).await()
                                        resetIsError = false
                                        resetMsg = "Reset link sent to $email"
                                    } catch (e: Exception) {
                                        resetIsError = true
                                        resetMsg = e.localizedMessage ?: "Failed to send reset link"
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.LockReset, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        Text(
                            "Reset password",
                            fontFamily = ManropeFont,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (resetMsg.isNotEmpty()) {
                        Text(
                            resetMsg,
                            fontFamily = ManropeFont,
                            color = if (resetIsError) colors.danger else colors.success,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.danger.copy(alpha = 0.1f))
                        .clickable { confirmLogout = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = colors.danger, modifier = Modifier.size(20.dp))
                    Text(
                        "Sign out",
                        fontFamily = ManropeFont,
                        color = colors.danger,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Creator credits (moved cleanly out of ProfileScreen)
            Spacer(Modifier.height(2.dp))
            MadeByFlickCredits(colors = colors)
        }
    }
}
