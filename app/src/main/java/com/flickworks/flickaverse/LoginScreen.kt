package com.flickworks.flickaverse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

val SyneFont = FontFamily(Font(R.font.syne_medium, FontWeight.Medium))
val ManropeFont = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_semibold, FontWeight.SemiBold)
)

private const val WEB_CLIENT_ID = "949758250144-25vu1sa75111utqlal5p4ks8tq5gdbnh.apps.googleusercontent.com"

@Composable
fun LoginScreen(
    isDark: Boolean,
    onSuccess: (role: String, email: String, remember: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    var isSignUp by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var pendingNotice by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }

    val cardScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "loginScale"
    )

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF28070C), Color(0xFF070709), Color(0xFF070709)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFECEE), Color(0xFFF6F6F9), Color(0xFFFFFFFF)))
    }
    val textPrimary = if (isDark) Color.White else Color(0xFF111115)
    val textMuted = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val cardGradient = if (isDark) {
        Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0x0AFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xE6FFFFFF), Color(0xCCFFFFFF)))
    }
    val borderBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x18FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x33000000), Color(0x14000000)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 })
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, borderBrush),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .scale(cardScale)
                    .clip(RoundedCornerShape(28.dp))
                    .background(cardGradient)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.flick_logo),
                            contentDescription = "Flick-a-Verse",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Column {
                            Text("Flick-a-Verse", fontFamily = SyneFont, color = textPrimary, fontSize = 20.sp)
                            Text("PERSONAL SERIES VAULT", fontFamily = ManropeFont, color = Color(0xFFE50914), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(if (isDark) Color(0x14FFFFFF) else Color(0x12000000))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to "Sign In", true to "Create Account").forEach { (mode, label) ->
                            val sel = isSignUp == mode
                            Surface(
                                shape = CircleShape,
                                color = if (sel) Color(0xFFE50914) else Color.Transparent,
                                modifier = Modifier.weight(1f).clickable {
                                    isSignUp = mode
                                    error = ""
                                    pendingNotice = ""
                                }
                            ) {
                                Text(
                                    label,
                                    fontFamily = ManropeFont,
                                    color = if (sel) Color.White else textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Text(
                        if (isSignUp) "Join Flick-a-Verse." else "Sign in.",
                        fontFamily = SyneFont,
                        color = textPrimary,
                        fontSize = 26.sp
                    )

                    if (pendingNotice.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x26F59E0B),
                            border = BorderStroke(1.dp, Color(0x88F59E0B))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = Color(0xFFFBBF24))
                                Text(pendingNotice, fontFamily = ManropeFont, color = Color(0xFFFDE68A), fontSize = 12.sp)
                            }
                        }
                    }

                    if (error.isNotEmpty()) {
                        Text(error, fontFamily = ManropeFont, color = Color(0xFFEF4444), fontSize = 12.sp)
                    }

                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it; error = ""; pendingNotice = "" },
                        label = { Text("Email Address", fontFamily = ManropeFont) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = ""; pendingNotice = "" },
                        label = { Text("Password", fontFamily = ManropeFont) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = textMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isSignUp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { rememberMe = !rememberMe }
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFE50914))
                                )
                                Text("Remember me", fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp)
                            }
                            TextButton(onClick = {
                                val email = if (identifier.trim().equals("flick", true)) FirebaseRepo.SUPER_ADMIN_EMAIL else identifier.trim()
                                if (!email.contains("@")) {
                                    error = "Enter your email above to reset password."
                                    return@TextButton
                                }
                                scope.launch {
                                    try {
                                        FirebaseRepo.auth.sendPasswordResetEmail(email).await()
                                        pendingNotice = "Password reset link sent to $email!"
                                        error = ""
                                    } catch (e: Exception) {
                                        error = e.message ?: "Could not send reset email."
                                    }
                                }
                            }) {
                                Text("Forgot?", fontFamily = ManropeFont, color = Color(0xFFE50914), fontSize = 12.sp)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val raw = identifier.trim()
                            val email = if (raw.equals("flick", ignoreCase = true)) FirebaseRepo.SUPER_ADMIN_EMAIL else raw.lowercase()
                            if (!email.contains("@") || password.length < 6) {
                                error = "Enter a valid email and password (6+ chars)."
                                return@Button
                            }
                            checking = true
                            error = ""
                            pendingNotice = ""
                            scope.launch {
                                try {
                                    if (isSignUp) {
                                        val res = FirebaseRepo.auth.createUserWithEmailAndPassword(email, password).await()
                                        res.user?.sendEmailVerification()?.await()
                                        FirebaseRepo.ensureUserDoc(email, defaultStatus = "pending")
                                        FirebaseRepo.auth.signOut()
                                        pendingNotice = "Verification email sent! Account is pending Super Admin approval."
                                        isSignUp = false
                                    } else {
                                        val res = FirebaseRepo.auth.signInWithEmailAndPassword(email, password).await()
                                        val user = res.user ?: throw RuntimeException("Login failed")
                                        if (!user.isEmailVerified && email != FirebaseRepo.SUPER_ADMIN_EMAIL) {
                                            FirebaseRepo.auth.signOut()
                                            error = "Please verify your email first (check inbox)."
                                            return@launch
                                        }
                                        val (role, status) = FirebaseRepo.ensureUserDoc(email, defaultStatus = "pending")
                                        when (status) {
                                            "approved" -> onSuccess(role, email, rememberMe)
                                            "banned" -> {
                                                FirebaseRepo.auth.signOut()
                                                error = "Your account has been banned by Super Admin."
                                            }
                                            else -> {
                                                FirebaseRepo.auth.signOut()
                                                pendingNotice = "Account is pending approval by Super Admin."
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    error = e.message ?: "Authentication failed"
                                } finally {
                                    checking = false
                                }
                            }
                        },
                        enabled = !checking,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (checking) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                if (isSignUp) "Create Account" else "Sign in",
                                fontFamily = ManropeFont,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Modern Bottom-Sheet Google Sign-In (Credential Manager) with Google G Logo
                    OutlinedButton(
                        onClick = {
                            checking = true
                            error = ""
                            pendingNotice = ""
                            scope.launch {
                                try {
                                    val cm = CredentialManager.create(context)
                                    val googleIdOption = GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID)
                                        .build()
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()
                                    val result = cm.getCredential(context, request)
                                    val googleCred = GoogleIdTokenCredential.createFrom(result.credential.data)
                                    val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                                    val authRes = FirebaseRepo.auth.signInWithCredential(firebaseCred).await()
                                    val email = authRes.user?.email?.lowercase() ?: throw RuntimeException("No email")
                                    val (role, status) = FirebaseRepo.ensureUserDoc(email, defaultStatus = "pending")
                                    when (status) {
                                        "approved" -> onSuccess(role, email, rememberMe)
                                        "banned" -> {
                                            FirebaseRepo.auth.signOut()
                                            error = "Your account has been banned by Super Admin."
                                        }
                                        else -> {
                                            FirebaseRepo.auth.signOut()
                                            pendingNotice = "Account is pending approval by Super Admin."
                                        }
                                    }
                                } catch (e: Exception) {
                                    error = e.message ?: "Google sign-in cancelled or failed"
                                } finally {
                                    checking = false
                                }
                            }
                        },
                        enabled = !checking,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (isDark) Color(0x33FFFFFF) else Color(0x22000000)),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        GoogleGLogo(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Continue with Google", fontFamily = ManropeFont, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.22f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFF4285F4), -35f, 80f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), 45f, 100f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), 145f, 70f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFEA4335), 215f, 105f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.5f, size.height * 0.5f),
            end = Offset(size.width * 0.92f, size.height * 0.5f),
            strokeWidth = stroke
        )
    }
}
