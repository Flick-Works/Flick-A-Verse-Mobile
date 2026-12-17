package com.flickworks.flickaverse

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
        super.onCreate(savedInstanceState)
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
        darkColorScheme(background = Color(0xFF070709), surface = Color(0xFF121216), primary = CinemaRed)
    } else {
        lightColorScheme(background = Color(0xFFF6F6F9), surface = Color.White, primary = CinemaRed)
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
                                    posterPath = if (o.isNull("posterPath")) null else o.optString("posterPath")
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
    var activeStatus by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var showAdminStudio by remember { mutableStateOf(false) }
    var showSuperAdmin by remember { mutableStateOf(false) }
    var inspectingUserEmail by remember { mutableStateOf<String?>(null) }
    var showProfile by remember { mutableStateOf(false) }
    var returnToProfile by remember { mutableStateOf(false) }
    var friendProfileEmail by remember { mutableStateOf<String?>(null) }
    var friendSeriesList by remember { mutableStateOf<List<SeriesItem>>(emptyList()) }
    var drawerFriendId by remember { mutableStateOf("") }
    var drawerFriendError by remember { mutableStateOf("") }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1300)
        showSplash = false
    }

    if (showSplash) {
        val logoScale = remember { androidx.compose.animation.core.Animatable(0.55f) }
        val logoAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) {
            scope.launch {
                logoScale.animateTo(
                    1f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    )
                )
            }
            logoAlpha.animateTo(1f, animationSpec = androidx.compose.animation.core.tween(600))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            CinemaRed.copy(alpha = 0.22f),
                            if (isDark) Color(0xFF0A090C) else Color(0xFFF6F6F9)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.flick_logo),
                    contentDescription = "Flick-a-Verse",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Text(
                    "Flick-a-Verse",
                    fontFamily = SyneFont,
                    color = if (isDark) Color.White else Color(0xFF111115),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "YOUR STREAM UNIVERSE",
                    fontFamily = ManropeFont,
                    color = CinemaRed,
                    fontSize = 11.sp,
                    letterSpacing = 2.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    color = CinemaRed,
                    trackColor = CinemaRed.copy(alpha = 0.18f),
                    modifier = Modifier.width(120.dp).height(3.dp).clip(CircleShape)
                )
            }
        }
        return
    }
    var pendingApprovals by remember { mutableIntStateOf(0) }
    var editingItem by remember { mutableStateOf<SeriesItem?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var bottomTab by remember { mutableIntStateOf(0) }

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

    fun reloadSeries() {
        scope.launch {
            try {
                val targetEmail = inspectingUserEmail ?: userEmail
                val fresh = FirebaseRepo.fetchSeries(targetEmail)
                series = fresh
                try {
                    val arr = JSONArray()
                    fresh.forEach { s ->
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
                        })
                    }
                    cacheFile.writeText(arr.toString())
                } catch (_: Exception) {}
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
            onSeriesClick = {
                selectedSeries = it
                showProfile = false
                returnToProfile = true
            },
            onBack = { showProfile = false }
        )
        return
    }

    if (showSuperAdmin && userRole == "super_admin") {
        SuperAdminScreen(
            isDark = isDark,
            adminEmail = userEmail,
            onPendingCountChanged = { pendingApprovals = it },
            onInspectUser = { email ->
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
            onEdit = {
                editingItem = selectedSeries
                selectedSeries = null
                bottomTab = 3
                showAdminStudio = true
            },
            onBack = {
                selectedSeries = null
                if (returnToProfile) {
                    showProfile = true
                    returnToProfile = false
                }
            }
        )
        return
    }

    val statuses = listOf("All", "Plan to Watch", "Watching", "Completed", "On Hold", "Dropped")
    val counts = remember(series) {
        statuses.associateWith { st ->
            if (st == "All") series.size else series.count { it.status == st }
        }
    }
    val filtered = remember(series, activeStatus, searchQuery) {
        val q = searchQuery.trim().lowercase()
        series.filter {
            (activeStatus == "All" || it.status == activeStatus) &&
                (q.isEmpty() || it.title.lowercase().contains(q))
        }
    }

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF1A0609), Color(0xFF070709), Color(0xFF070709)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFF0F2), Color(0xFFF6F6F9), Color(0xFFFFFFFF)))
    }
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val drawerBg = if (isDark) Color(0xFF0E0D11) else Color.White
    val glassBg = if (isDark) Color(0x14FFFFFF) else Color(0xCCFFFFFF)
    val glassBorder = if (isDark) Color(0x33FFFFFF) else Color(0x1F000000)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = drawerBg,
                modifier = Modifier.width(280.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.flick_logo),
                                contentDescription = "Flick-a-Verse",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Text("Flick-a-Verse", fontFamily = SyneFont, color = textPrimary, fontSize = 18.sp)
                        }

                        Surface(
                            onClick = {
                                scope.launch { drawerState.close() }
                                showProfile = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, CinemaRed.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(CinemaRed.copy(alpha = 0.20f), Color.Transparent)
                                    ),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(CinemaRed.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = "Profile", tint = CinemaRed, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("My Profile", fontFamily = SyneFont, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(userEmail, fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }

                        // Find Friend by 6-digit ID
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            OutlinedTextField(
                                value = drawerFriendId,
                                onValueChange = {
                                    drawerFriendId = it.filter { ch -> ch.isDigit() }.take(6)
                                    drawerFriendError = ""
                                },
                                placeholder = { Text("6-digit Friend ID", fontSize = 12.sp) },
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            )
                            IconButton(
                                onClick = {
                                    if (drawerFriendId.length != 6) {
                                        drawerFriendError = "Enter 6 digits"
                                        return@IconButton
                                    }
                                    scope.launch {
                                        val found = FirebaseRepo.findUserByFriendId(drawerFriendId)
                                        if (found == null) {
                                            drawerFriendError = "ID not found"
                                        } else {
                                            friendSeriesList = FirebaseRepo.fetchSeries(found.email)
                                            friendProfileEmail = found.email
                                            drawerState.close()
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(CinemaRed)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Find Friend", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (drawerFriendError.isNotEmpty()) {
                            Text(drawerFriendError, color = Color(0xFFEF4444), fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
                        }

                        Text("CATEGORIES", fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))

                        statuses.forEach { st ->
                            val selected = activeStatus == st
                            NavigationDrawerItem(
                                label = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(st, fontFamily = ManropeFont, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                        Text("${counts[st] ?: 0}", fontFamily = ManropeFont, fontSize = 12.sp)
                                    }
                                },
                                selected = selected,
                                onClick = {
                                    activeStatus = st
                                    bottomTab = when (st) {
                                        "All" -> 0
                                        "Watching" -> 1
                                        "Completed" -> 2
                                        else -> 0
                                    }
                                    scope.launch { drawerState.close() }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = CinemaRed.copy(alpha = 0.16f),
                                    selectedTextColor = CinemaRed,
                                    unselectedTextColor = textPrimary
                                )
                            )
                        }
                    }

                    // Bottom Super Admin (for super_admin) + Settings inside Sidebar
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (userRole == "super_admin") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CinemaRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, CinemaRed.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch { drawerState.close() }
                                        showSuperAdmin = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.SupervisorAccount, contentDescription = "Super Admin", tint = CinemaRed)
                                        Text("Super Admin", fontFamily = ManropeFont, color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    }
                                    if (pendingApprovals > 0) {
                                        Surface(shape = CircleShape, color = CinemaRed) {
                                            Text("$pendingApprovals", fontFamily = ManropeFont, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = glassBg,
                            border = BorderStroke(1.dp, glassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    showSettings = true
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = textPrimary)
                                Column {
                                    Text("Settings", fontFamily = ManropeFont, color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    if (userEmail.isNotBlank()) {
                                        Text(userEmail, fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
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
                .background(bgBrush)
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            if (showAdminStudio) {
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AdminStudioScreen(
                        isDark = isDark,
                        ownerEmail = userEmail,
                        allSeries = series,
                        initialEdit = editingItem,
                        onSaved = {
                            editingItem = null
                            showAdminStudio = false
                            bottomTab = 0
                            reloadSeries()
                        },
                        onBack = {
                            editingItem = null
                            showAdminStudio = false
                            bottomTab = 0
                        }
                    )
                }
            } else {
            Column(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                // Clean App Topbar (No Spotlight)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (inspectingUserEmail != null) {
                            IconButton(onClick = {
                                inspectingUserEmail = null
                                showSuperAdmin = true
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Back to Super Admin", tint = textPrimary)
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = textPrimary)
                            }
                        }
                        Image(
                            painter = painterResource(id = R.drawable.flick_logo),
                            contentDescription = "Flick-a-Verse",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
                        )
                        Text(
                            text = inspectingUserEmail ?: "Flick-a-Verse",
                            fontFamily = SyneFont,
                            color = textPrimary,
                            fontSize = if (inspectingUserEmail != null) 14.sp else 17.sp,
                            maxLines = 1
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = glassBg,
                        border = BorderStroke(1.dp, glassBorder),
                        modifier = Modifier.width(142.dp).height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = textMuted, modifier = Modifier.size(16.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text("Search...", fontFamily = ManropeFont, fontSize = 12.sp, color = textMuted)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(
                                        fontFamily = ManropeFont,
                                        fontSize = 13.sp,
                                        color = textPrimary
                                    ),
                                    cursorBrush = SolidColor(CinemaRed),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Active category header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeStatus, fontFamily = SyneFont, color = textPrimary, fontSize = 20.sp)
                    Text("${filtered.size} titles", fontFamily = ManropeFont, color = textMuted, fontSize = 12.sp)
                }

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CinemaRed)
                    }
                } else if (errorMsg != null) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(errorMsg!!, color = Color(0xFFEF4444), fontFamily = ManropeFont)
                    }
                } else if (filtered.isEmpty()) {
                    val pulse = rememberInfiniteTransition(label = "emptyPulse")
                    val iconScale by pulse.animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.08f,
                        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
                        label = "scale"
                    )
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                Icons.Default.Movie,
                                contentDescription = null,
                                tint = CinemaRed.copy(alpha = 0.85f),
                                modifier = Modifier.size((64 * iconScale).dp)
                            )
                            Text("Nothing to watch", fontFamily = SyneFont, color = textPrimary, fontSize = 20.sp)
                            Text(
                                "Add your 1st series",
                                fontFamily = ManropeFont,
                                color = CinemaRed,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    editingItem = null
                                    bottomTab = 3
                                    showAdminStudio = true
                                }
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            SeriesCard(
                                item = item,
                                isDark = isDark,
                                onClick = { selectedSeries = item }
                            )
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
                    }
                },
                backdrop = backdrop,
                tabsCount = 4,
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
            }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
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
            containerColor = if (isDark) Color(0xFF141216) else Color.White,
            title = { Text("Exit Flick-a-Verse?", fontFamily = SyneFont, color = textPrimary) },
            text = { Text("Are you sure you want to exit?", fontFamily = ManropeFont, color = textMuted) },
            confirmButton = {
                Button(
                    onClick = { (context as? Activity)?.finish() },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Text("Exit", fontFamily = ManropeFont, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Cancel", fontFamily = ManropeFont, color = textPrimary)
                }
            }
        )
    }
}

@Composable
private fun SeriesCard(item: SeriesItem, isDark: Boolean, onClick: () -> Unit) {
    val pct = if (item.seasonsTotal > 0) ((item.seasonsWatched * 100f) / item.seasonsTotal).toInt().coerceIn(0, 100) else 0
    val cardBg = if (isDark) Brush.verticalGradient(listOf(Color(0x1FFFFFFF), Color(0x0AFFFFFF))) else Brush.verticalGradient(listOf(Color.White, Color(0xFFFDFDFE)))
    val borderBrush = if (isDark) Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x18FFFFFF))) else Brush.verticalGradient(listOf(Color(0x22000000), Color(0x10000000)))
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .clickable(onClick = onClick)
    ) {
        Column {
            AsyncImage(
                model = decodePosterModel(item.posterPath),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(if (isDark) Color(0xFF141418) else Color(0xFFE4E4E7))
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    item.title,
                    fontFamily = SyneFont,
                    color = textPrimary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "S${item.seasonsWatched}/${item.seasonsTotal}",
                        fontFamily = ManropeFont,
                        color = textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        item.status,
                        fontFamily = ManropeFont,
                        color = if (item.status == "Completed") Color(0xFF22C55E) else CinemaRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = if (isDark) Color.White else CinemaRed,
                    trackColor = if (isDark) Color(0x22FFFFFF) else Color(0x22000000)
                )
            }
        }
    }
}

@Composable
private fun SeriesDetailDialog(
    item: SeriesItem,
    isDark: Boolean,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val bg = if (isDark) Color(0xFF141216) else Color.White
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textBody = if (isDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.title, fontFamily = SyneFont, color = textPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = textPrimary)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${item.status} · Season ${item.seasonsWatched} of ${item.seasonsTotal}",
                    fontFamily = ManropeFont,
                    color = CinemaRed,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    item.description ?: "No synopsis available.",
                    fontFamily = ManropeFont,
                    color = textBody,
                    fontSize = 13.sp
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onEdit,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Text("Edit in Studio", fontFamily = ManropeFont, color = Color.White)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", fontFamily = ManropeFont, color = textPrimary)
                }
            }
        }
    )
}

@Composable
private fun SettingsDialog(
    isDark: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    val bg = if (isDark) Color(0xFF141216) else Color.White
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    var confirmLogout by remember { mutableStateOf(false) }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = bg,
            title = { Text("Logout?", fontFamily = SyneFont, color = textPrimary) },
            text = { Text("Are you sure you want to logout?", fontFamily = ManropeFont, color = textPrimary.copy(alpha = 0.75f)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Text("Logout", fontFamily = ManropeFont, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("Cancel", fontFamily = ManropeFont, color = textPrimary)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bg,
        title = { Text("Settings", fontFamily = SyneFont, color = textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = null, tint = textPrimary)
                        Text(if (isDark) "Night Mode" else "Day (White) Mode", fontFamily = ManropeFont, color = textPrimary)
                    }
                    Switch(
                        checked = isDark,
                        onCheckedChange = onToggleTheme,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CinemaRed)
                    )
                }

                Button(
                    onClick = { confirmLogout = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Logout", fontFamily = ManropeFont, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontFamily = ManropeFont, color = textPrimary)
            }
        }
    )
}
