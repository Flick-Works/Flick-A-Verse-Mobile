package com.flickworks.flickaverse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
    val colors = appColors(isDark)

    var isSignUp by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var pendingNotice by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.weight(1f, fill = true))

        // Clean brand mark + editorial heading directly on canvas
        Image(
            painter = painterResource(id = R.drawable.flick_logo),
            contentDescription = "Flick-A-Verse",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
        )

        Spacer(Modifier.height(22.dp))

        AnimatedContent(
            targetState = isSignUp,
            transitionSpec = { (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 6 }) togetherWith fadeOut(tween(140)) },
            label = "authHeading"
        ) { signUp ->
            Column {
                Text(
                    if (signUp) "Create account" else "Sign in",
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (signUp) "Start tracking every series you watch." else "Welcome back to Flick-A-Verse.",
                    fontFamily = ManropeFont,
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        // Subtle single-track mode switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceAlt)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(false to "Sign in", true to "Create account").forEach { (mode, label) ->
                val sel = isSignUp == mode
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (sel) colors.surface else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            isSignUp = mode
                            error = ""
                            pendingNotice = ""
                        }
                ) {
                    Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            fontFamily = ManropeFont,
                            color = if (sel) colors.textPrimary else colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        AnimatedVisibility(
            visible = pendingNotice.isNotEmpty(),
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.warning.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.HourglassTop, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                    Text(pendingNotice, fontFamily = ManropeFont, color = colors.textPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }

        AnimatedVisibility(
            visible = error.isNotEmpty(),
            enter = expandVertically(tween(180)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(100))
        ) {
            Text(
                error,
                fontFamily = ManropeFont,
                color = colors.danger,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        OutlinedTextField(
            value = identifier,
            onValueChange = { identifier = it; error = ""; pendingNotice = "" },
            label = { Text("Email", fontFamily = ManropeFont, fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; error = ""; pendingNotice = "" },
            label = { Text("Password", fontFamily = ManropeFont, fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPass = !showPass }) {
                    Icon(
                        if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle password",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(
            visible = !isSignUp,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Column {
            Spacer(Modifier.height(6.dp))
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
                        colors = CheckboxDefaults.colors(checkedColor = colors.accent)
                    )
                    Text("Keep me signed in", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 13.sp)
                }
                TextButton(onClick = {
                    val email = if (identifier.trim().equals("flick", true)) FirebaseRepo.SUPER_ADMIN_EMAIL else identifier.trim()
                    if (!email.contains("@")) {
                        error = "Enter your email first to reset password."
                        return@TextButton
                    }
                    scope.launch {
                        try {
                            FirebaseRepo.auth.sendPasswordResetEmail(email).await()
                            pendingNotice = "Password reset link sent to $email."
                            error = ""
                        } catch (e: Exception) {
                            error = e.message ?: "Could not send reset email."
                        }
                    }
                }) {
                    Text("Forgot?", fontFamily = ManropeFont, color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            }
        }

        Spacer(Modifier.height(18.dp))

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
                            pendingNotice = "Verification email sent. Account is pending approval."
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
                                    error = "Your account has been banned."
                                }
                                else -> {
                                    FirebaseRepo.auth.signOut()
                                    pendingNotice = "Account is pending approval."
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
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (checking) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(
                    if (isSignUp) "Create account" else "Continue",
                    fontFamily = ManropeFont,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(color = colors.hairline, modifier = Modifier.weight(1f))
            Text("or", fontFamily = ManropeFont, color = colors.textTertiary, fontSize = 12.sp)
            HorizontalDivider(color = colors.hairline, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.surfaceAlt,
            border = BorderStroke(0.5.dp, colors.hairline),
            onClick = {
                if (checking) return@Surface
                checking = true
                error = ""
                pendingNotice = ""
                scope.launch {
                    try {
                        val cm = CredentialManager.create(context)
                        val googleIdOption = GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build()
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
                                error = "Your account has been banned."
                            }
                            else -> {
                                FirebaseRepo.auth.signOut()
                                pendingNotice = "Account is pending approval."
                            }
                        }
                    } catch (e: Exception) {
                        error = e.message ?: "Google sign-in cancelled or failed"
                    } finally {
                        checking = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoogleGLogo(modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Continue with Google",
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.weight(1f, fill = true))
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
