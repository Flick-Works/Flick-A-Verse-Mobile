package com.flickworks.flickaverse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun SuperAdminScreen(
    isDark: Boolean,
    adminEmail: String,
    onPendingCountChanged: (Int) -> Unit,
    onInspectUser: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf<List<AppUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var filterTab by remember { mutableStateOf("all") }
    var errorMsg by remember { mutableStateOf("") }
    var inspectingEmail by remember { mutableStateOf<String?>(null) }
    var inspectingSeries by remember { mutableStateOf<List<SeriesItem>>(emptyList()) }
    var editingUserSeries by remember { mutableStateOf<SeriesItem?>(null) }

    fun loadUsers() {
        scope.launch {
            loading = true
            errorMsg = ""
            try {
                val list = FirebaseRepo.listUsers(adminEmail)
                users = list
                onPendingCountChanged(list.count { it.status == "pending" })
            } catch (e: Exception) {
                errorMsg = e.message ?: "Failed to load users"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadUsers() }

    if (editingUserSeries != null && inspectingEmail != null) {
        AdminStudioScreen(
            isDark = isDark,
            ownerEmail = inspectingEmail!!,
            allSeries = inspectingSeries,
            initialEdit = editingUserSeries,
            onSaved = {
                editingUserSeries = null
                scope.launch {
                    inspectingSeries = FirebaseRepo.fetchSeries(inspectingEmail!!)
                }
            },
            onBack = { editingUserSeries = null }
        )
        return
    }

    val bg = if (isDark) Color(0xFF070709) else Color(0xFFF6F6F9)
    val cardBg = if (isDark) Color(0x14FFFFFF) else Color.White
    val borderColor = if (isDark) Color(0x28FFFFFF) else Color(0x1A000000)
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val cinemaRed = Color(0xFFE50914)

    val pendingCount = users.count { it.status == "pending" }
    val approvedCount = users.count { it.status == "approved" }
    val bannedCount = users.count { it.status == "banned" }
    val filtered = remember(users, filterTab) {
        when (filterTab) {
            "pending" -> users.filter { it.status == "pending" }
            "banned" -> users.filter { it.status == "banned" }
            else -> users
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textPrimary)
                }
                Column {
                    Text("SUPER ADMIN", fontFamily = ManropeFont, color = cinemaRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("User Control", fontFamily = SyneFont, color = textPrimary, fontSize = 22.sp)
                }
            }
            IconButton(onClick = { loadUsers() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = textPrimary)
            }
        }

        // Stats Row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard("Pending", pendingCount, Color(0xFFFBBF24), cardBg, borderColor, textMuted, Modifier.weight(1f))
            StatCard("Approved", approvedCount, Color(0xFF22C55E), cardBg, borderColor, textMuted, Modifier.weight(1f))
            StatCard("Banned", bannedCount, Color(0xFFEF4444), cardBg, borderColor, textMuted, Modifier.weight(1f))
        }

        // Filter Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All (${users.size})", "pending" to "Pending ($pendingCount)", "banned" to "Banned ($bannedCount)").forEach { (key, label) ->
                val sel = filterTab == key
                FilterChip(
                    selected = sel,
                    onClick = { filterTab = key },
                    label = { Text(label, fontFamily = ManropeFont, fontSize = 12.sp) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cinemaRed, selectedLabelColor = Color.White)
                )
            }
        }

        if (errorMsg.isNotEmpty()) {
            Text(errorMsg, color = Color(0xFFEF4444), fontFamily = ManropeFont, fontSize = 12.sp)
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = cinemaRed)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { u ->
                    val statusColor = when (u.status) {
                        "approved" -> Color(0xFF22C55E)
                        "pending" -> Color(0xFFFBBF24)
                        else -> Color(0xFFEF4444)
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.email.ifBlank { u.username }, fontFamily = SyneFont, color = textPrimary, fontSize = 15.sp)
                                    Text(
                                        "${u.role.uppercase()}  •  ${u.seriesCount} series" + if (u.friendId.isNotBlank()) "  •  ID: #${u.friendId}" else "",
                                        fontFamily = ManropeFont,
                                        color = textMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Surface(shape = CircleShape, color = statusColor.copy(alpha = 0.16f), border = BorderStroke(1.dp, statusColor)) {
                                    Text(u.status.uppercase(), fontFamily = ManropeFont, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                            }

                            if (!u.email.equals(adminEmail, ignoreCase = true)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (u.status == "pending") {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    FirebaseRepo.manageUser(u.email, "approve")
                                                    loadUsers()
                                                }
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                                            modifier = Modifier.weight(1f).height(38.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (u.status == "banned") "Restore" else "Approve",
                                                fontFamily = ManropeFont,
                                                color = Color.White,
                                                fontSize = 12.sp
                                            )
                                        }
                                    } else if (u.status == "banned") {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    FirebaseRepo.manageUser(u.email, "approve")
                                                    loadUsers()
                                                }
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                                            modifier = Modifier.weight(1f).height(38.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore", fontFamily = ManropeFont, color = Color.White, fontSize = 12.sp)
                                        }
                                    }
                                    if (u.status != "banned") {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    FirebaseRepo.manageUser(u.email, "ban")
                                                    loadUsers()
                                                }
                                            },
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                                            modifier = Modifier.weight(1f).height(38.dp)
                                        ) {
                                            Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Ban", fontFamily = ManropeFont, color = Color(0xFFFBBF24), fontSize = 12.sp)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onInspectUser(u.email) },
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, borderColor),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Default.List, contentDescription = "Series", tint = textPrimary, modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                FirebaseRepo.manageUser(u.email, "delete")
                                                loadUsers()
                                            }
                                        },
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (inspectingEmail != null) {
        AlertDialog(
            onDismissRequest = { inspectingEmail = null },
            containerColor = if (isDark) Color(0xFF141216) else Color.White,
            title = { Text("${inspectingEmail}'s Series (${inspectingSeries.size})", fontFamily = SyneFont, color = textPrimary, fontSize = 16.sp) },
            text = {
                if (inspectingSeries.isEmpty()) {
                    Text("No series added yet.", fontFamily = ManropeFont, color = textMuted)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(inspectingSeries, key = { it.docId }) { s ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.title, fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${s.status} · S${s.seasonsWatched}/${s.seasonsTotal}", fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp)
                                }
                                IconButton(onClick = { editingUserSeries = s }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = cinemaRed, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        FirebaseRepo.deleteSeries(s.docId)
                                        inspectingSeries = FirebaseRepo.fetchSeries(inspectingEmail!!)
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingEmail = null }) {
                    Text("Close", fontFamily = ManropeFont, color = textPrimary)
                }
            }
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    textMuted: Color,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(16.dp), color = cardBg, border = BorderStroke(1.dp, borderColor), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", fontFamily = SyneFont, color = accent, fontSize = 20.sp)
            Text(label, fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp)
        }
    }
}
