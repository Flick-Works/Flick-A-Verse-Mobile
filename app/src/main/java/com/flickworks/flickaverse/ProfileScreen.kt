package com.flickworks.flickaverse

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

@Composable
fun ProfileScreen(
    isDark: Boolean,
    userEmail: String,
    seriesList: List<SeriesItem>,
    isReadOnly: Boolean = false,
    onSearchFriend: (String) -> Unit = {},
    onSeriesClick: (SeriesItem) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = appColors(isDark)

    var profile by remember { mutableStateOf(UserProfile(email = userEmail, username = userEmail.substringBefore("@"))) }
    var isEditing by remember { mutableStateOf(false) }
    var editUsername by remember { mutableStateOf("") }
    var editBio by remember { mutableStateOf("") }
    var editPhoto by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var showFriendSearch by remember { mutableStateOf(false) }
    var friendQuery by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf(false) }

    LaunchedEffect(userEmail) {
        try {
            val loaded = FirebaseRepo.fetchUserProfile(userEmail)
            profile = loaded
            editUsername = loaded.username
            editBio = loaded.bio
            editPhoto = loaded.photoUrl
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1600)
            copiedId = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                val bmp = BitmapFactory.decodeStream(input)
                input?.close()
                if (bmp != null) {
                    val maxDim = 256
                    val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height, 1f)
                    val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    editPhoto = "data:image/jpeg;base64,$b64"
                    if (!isEditing) {
                        scope.launch {
                            FirebaseRepo.updateUserProfile(userEmail, profile.username, profile.bio, editPhoto)
                            profile = profile.copy(photoUrl = editPhoto)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimal editorial top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text(
                    text = profile.username,
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isReadOnly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showFriendSearch = !showFriendSearch }) {
                        Icon(
                            if (showFriendSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Find user by ID",
                            tint = colors.textPrimary
                        )
                    }
                    if (isEditing) {
                        TextButton(
                            onClick = {
                                if (saving) return@TextButton
                                saving = true
                                scope.launch {
                                    try {
                                        FirebaseRepo.updateUserProfile(userEmail, editUsername, editBio, editPhoto)
                                        profile = profile.copy(
                                            username = editUsername.trim().ifBlank { profile.username },
                                            bio = editBio.trim(),
                                            photoUrl = editPhoto
                                        )
                                        isEditing = false
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        ) {
                            Text(
                                if (saving) "Saving" else "Save",
                                fontFamily = ManropeFont,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        IconButton(onClick = { isEditing = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Inline 6-digit friend ID lookup
        AnimatedVisibility(
            visible = showFriendSearch && !isReadOnly,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            Column {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceAlt,
                    border = BorderStroke(0.5.dp, colors.hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (friendQuery.isEmpty()) {
                                Text(
                                    "Enter 6-digit ID to view profile",
                                    fontFamily = ManropeFont,
                                    color = colors.textTertiary,
                                    fontSize = 13.sp
                                )
                            }
                            BasicTextField(
                                value = friendQuery,
                                onValueChange = { friendQuery = it.filter { ch -> ch.isDigit() }.take(6) },
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(
                                    fontFamily = ManropeFont,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (friendQuery.length == 6) {
                                            showFriendSearch = false
                                            onSearchFriend(friendQuery)
                                            friendQuery = ""
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (friendQuery.length == 6) {
                            Text(
                                "Open",
                                fontFamily = ManropeFont,
                                color = colors.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    showFriendSearch = false
                                    onSearchFriend(friendQuery)
                                    friendQuery = ""
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        // Profile header
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .border(1.dp, if (isEditing) colors.accent else colors.hairline, CircleShape)
                        .clickable(enabled = !isReadOnly && isEditing) { imagePicker.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    val photoToShow = if (isEditing) editPhoto else profile.photoUrl
                    if (photoToShow.isNotBlank()) {
                        AsyncImage(
                            model = decodePosterModel(photoToShow),
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Upload photo",
                            tint = colors.textTertiary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ProfileStat(seriesList.size.toString(), "Titles", colors)
                    ProfileStat(seriesList.count { it.status == "Watching" }.toString(), "Watching", colors)
                    ProfileStat(seriesList.count { it.status == "Completed" }.toString(), "Finished", colors)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = isEditing,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "profileEditMode"
            ) { editing ->
            Column {
            if (editing) {
                OutlinedTextField(
                    value = editUsername,
                    onValueChange = { editUsername = it },
                    label = { Text("Display name", fontFamily = ManropeFont, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editBio,
                    onValueChange = { editBio = it },
                    label = { Text("Bio", fontFamily = ManropeFont, fontSize = 12.sp) },
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Tap your photo above to change it",
                    fontFamily = ManropeFont,
                    color = colors.textTertiary,
                    fontSize = 11.sp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        profile.username,
                        fontFamily = ManropeFont,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (profile.friendId.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.surfaceAlt,
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(profile.friendId))
                                copiedId = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (copiedId) "Copied" else "#${profile.friendId}",
                                    fontFamily = ManropeFont,
                                    color = if (copiedId) colors.success else colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    if (copiedId) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "Copy ID",
                                    tint = if (copiedId) colors.success else colors.textTertiary,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                }
                if (profile.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        profile.bio,
                        fontFamily = ManropeFont,
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                } else if (!isReadOnly) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "No bio yet",
                        fontFamily = ManropeFont,
                        color = colors.textTertiary,
                        fontSize = 13.sp
                    )
                }
            }
            }
            }
        }

        HorizontalDivider(color = colors.hairline)

        // Tight, cinema-style 3-column poster grid (no footer clutter)
        if (seriesList.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No series yet", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 13.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(seriesList, key = { it.docId.ifBlank { it.title } }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(2f / 3f)
                            .background(colors.surfaceAlt)
                            .clickable { onSeriesClick(item) }
                    ) {
                        if (!item.posterPath.isNullOrBlank()) {
                            AsyncImage(
                                model = decodePosterModel(item.posterPath),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    item.title,
                                    fontFamily = ManropeFont,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: String, colors: AppColors) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            value,
            fontFamily = ManropeFont,
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            label,
            fontFamily = ManropeFont,
            color = colors.textTertiary,
            fontSize = 12.sp
        )
    }
}
