package com.flickworks.flickaverse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val colors = appColors(isDark)
    var users by remember { mutableStateOf<List<AppUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var filterTab by remember { mutableStateOf("all") }
    var errorMsg by remember { mutableStateOf("") }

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
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // Clean flat header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text(
                    "Users",
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = { loadUsers() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
            }
        }

        // Inline stats bar (no boxed cards)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            InlineStat("Pending", pendingCount, if (pendingCount > 0) colors.warning else colors.textPrimary, colors)
            InlineStat("Approved", approvedCount, colors.textPrimary, colors)
            InlineStat("Banned", bannedCount, if (bannedCount > 0) colors.danger else colors.textPrimary, colors)
        }

        Spacer(Modifier.height(10.dp))

        // Clean single-track segmented filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceAlt)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(
                "all" to "All (${users.size})",
                "pending" to "Pending ($pendingCount)",
                "banned" to "Banned ($bannedCount)"
            ).forEach { (key, label) ->
                val sel = filterTab == key
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) colors.surface else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { filterTab = key }
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            fontFamily = ManropeFont,
                            color = if (sel) colors.textPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.hairline)

        if (errorMsg.isNotEmpty()) {
            Text(
                errorMsg,
                color = colors.danger,
                fontFamily = ManropeFont,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }

        AnimatedContent(
            targetState = Triple(loading, filtered.isEmpty(), filterTab),
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "usersState"
        ) { (isLoading, isEmpty, _) ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        } else if (isEmpty) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No users in this view", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                itemsIndexed(filtered, key = { _, u -> u.id }) { idx, u ->
                    val sColor = statusColor(u.status, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clickable { onInspectUser(u.email) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    u.email.ifBlank { u.username },
                                    fontFamily = ManropeFont,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(sColor))
                                    val meta = buildString {
                                        append(u.status.replaceFirstChar { it.uppercase() })
                                        append(" · ${u.seriesCount} titles")
                                        if (u.friendId.isNotBlank()) append(" · #${u.friendId}")
                                    }
                                    Text(
                                        meta,
                                        fontFamily = ManropeFont,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "View library",
                                tint = colors.textTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (!u.email.equals(adminEmail, ignoreCase = true)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (u.status == "pending") {
                                    ActionButton(
                                        label = "Approve",
                                        icon = Icons.Default.Check,
                                        tint = Color.White,
                                        bg = colors.success,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        scope.launch {
                                            FirebaseRepo.manageUser(u.email, "approve")
                                            loadUsers()
                                        }
                                    }
                                } else if (u.status == "banned") {
                                    ActionButton(
                                        label = "Restore",
                                        icon = Icons.Default.Refresh,
                                        tint = colors.textPrimary,
                                        bg = colors.surfaceAlt,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        scope.launch {
                                            FirebaseRepo.manageUser(u.email, "approve")
                                            loadUsers()
                                        }
                                    }
                                }
                                if (u.status != "banned") {
                                    ActionButton(
                                        label = "Ban",
                                        icon = Icons.Default.Block,
                                        tint = colors.warning,
                                        bg = colors.surfaceAlt,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        scope.launch {
                                            FirebaseRepo.manageUser(u.email, "ban")
                                            loadUsers()
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.danger.copy(alpha = 0.12f),
                                    onClick = {
                                        scope.launch {
                                            FirebaseRepo.manageUser(u.email, "delete")
                                            loadUsers()
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.danger, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (idx < filtered.lastIndex) {
                        HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(horizontal = 18.dp))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun InlineStat(label: String, value: Int, valueColor: Color, colors: AppColors) {
    Column(horizontalAlignment = Alignment.Start) {
        Text("$value", fontFamily = ManropeFont, color = valueColor, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(label, fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 12.sp)
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        onClick = onClick,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontFamily = ManropeFont, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
