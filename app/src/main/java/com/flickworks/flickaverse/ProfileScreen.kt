package com.flickworks.flickaverse

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
    val scope = rememberCoroutineScope()
    val bgColor = if (isDark) Color(0xFF0A090C) else Color(0xFFF6F6F9)
    val cardColor = if (isDark) Color(0xFF141216) else Color.White
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFF9A9AA6) else Color(0xFF666672)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val cinemaRed = Color(0xFFE50914)

    var profile by remember { mutableStateOf(UserProfile(email = userEmail, username = userEmail.substringBefore("@"))) }
    var isEditing by remember { mutableStateOf(false) }
    var editUsername by remember { mutableStateOf("") }
    var editBio by remember { mutableStateOf("") }
    var editPhoto by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var showFriendSearch by remember { mutableStateOf(false) }
    var friendQuery by remember { mutableStateOf("") }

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
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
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
            .background(bgColor)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.Close, contentDescription = "Back", tint = textPrimary)
                }
                Text(
                    text = "@${profile.username}",
                    fontFamily = SyneFont,
                    color = textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isReadOnly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showFriendSearch = !showFriendSearch }) {
                        Icon(Icons.Default.Search, contentDescription = "Find Friend", tint = cinemaRed)
                    }
                    if (isEditing) {
                        IconButton(
                            onClick = {
                                if (saving) return@IconButton
                                saving = true
                                scope.launch {
                                    try {
                                        FirebaseRepo.updateUserProfile(userEmail, editUsername, editBio, editPhoto)
                                        profile = profile.copy(username = editUsername.trim(), bio = editBio.trim(), photoUrl = editPhoto)
                                        isEditing = false
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Save", tint = cinemaRed)
                        }
                    } else {
                        IconButton(onClick = { isEditing = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Profile", tint = textPrimary)
                        }
                    }
                }
            }
        }

        if (showFriendSearch && !isReadOnly) {
            OutlinedTextField(
                value = friendQuery,
                onValueChange = { friendQuery = it.filter { ch -> ch.isDigit() }.take(6) },
                placeholder = { Text("Enter 6-digit Friend ID & press Enter", fontSize = 13.sp) },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (friendQuery.length == 6) {
                            showFriendSearch = false
                            onSearchFriend(friendQuery)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }

        // Profile Header (Instagram-style)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .border(2.dp, cinemaRed, CircleShape)
                        .clickable(enabled = !isReadOnly) { imagePicker.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    val photoToShow = if (isEditing) editPhoto else profile.photoUrl
                    if (photoToShow.isNotBlank()) {
                        AsyncImage(
                            model = decodePosterModel(photoToShow),
                            contentDescription = "Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.Person, contentDescription = "Upload Photo", tint = textMuted, modifier = Modifier.size(38.dp))
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStat(seriesList.size.toString(), "Series", textPrimary, textMuted)
                    ProfileStat(seriesList.count { it.status == "Watching" }.toString(), "Watching", textPrimary, textMuted)
                    ProfileStat(seriesList.count { it.status == "Completed" }.toString(), "Completed", textPrimary, textMuted)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isEditing) {
                OutlinedTextField(
                    value = editUsername,
                    onValueChange = { editUsername = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = editBio,
                    onValueChange = { editBio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(profile.username, fontFamily = SyneFont, color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (profile.friendId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = cinemaRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, cinemaRed.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "ID: #${profile.friendId}",
                            fontFamily = ManropeFont,
                            color = textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                if (profile.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(profile.bio, fontFamily = ManropeFont, color = textMuted, fontSize = 13.sp)
                } else if (!isReadOnly) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Tap edit to add your bio...", fontFamily = ManropeFont, color = textMuted.copy(alpha = 0.6f), fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = borderColor)
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Posts / Series Grid
        if (seriesList.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No series posted yet.", fontFamily = ManropeFont, color = textMuted)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(seriesList, key = { it.docId.ifBlank { it.title } }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardColor)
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
                            Box(modifier = Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                                Text(item.title, fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        MadeByFlickFooter(
            cardColor = cardColor,
            borderColor = borderColor,
            textPrimary = textPrimary,
            textMuted = textMuted
        )
    }
}

@Composable
private fun MadeByFlickFooter(
    cardColor: Color,
    borderColor: Color,
    textPrimary: Color,
    textMuted: Color
) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Made by Flick",
            fontFamily = SyneFont,
            color = textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "GitHub" to "https://github.com/Flick-Works",
                "Instagram" to "https://instagram.com/Vansh._.patel31",
                "X" to "https://x.com/FlickForReal69"
            ).forEach { (label, url) ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.clickable {
                        try {
                            uriHandler.openUri(url)
                        } catch (_: Exception) { }
                    }
                ) {
                    Text(
                        text = label,
                        fontFamily = ManropeFont,
                        color = textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: String, textPrimary: Color, textMuted: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = SyneFont, color = textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, fontFamily = ManropeFont, color = textMuted, fontSize = 11.sp)
    }
}

private fun decodePosterModel(path: String): Any {
    if (path.startsWith("data:image") && path.contains(",")) {
        return try {
            val b64 = path.substringAfter(",")
            Base64.decode(b64, Base64.DEFAULT)
        } catch (_: Exception) {
            path
        }
    }
    return path
}
