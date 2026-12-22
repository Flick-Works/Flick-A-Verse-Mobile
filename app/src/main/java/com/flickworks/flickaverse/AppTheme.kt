package com.flickworks.flickaverse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Editorial, matte design tokens shared across all screens.
 * Keeps surfaces flat, hairlines whisper-quiet, and saves accent red
 * strictly for primary actions and active progress states.
 */
data class AppColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

fun appColors(isDark: Boolean): AppColors = if (isDark) {
    AppColors(
        isDark = true,
        bg = Color(0xFF0D0D0F),
        surface = Color(0xFF151518),
        surfaceAlt = Color(0xFF1D1D22),
        hairline = Color(0x14FFFFFF),
        textPrimary = Color(0xFFF3F3F5),
        textSecondary = Color(0xFF9C9CA6),
        textTertiary = Color(0xFF6B6B75),
        accent = Color(0xFFE50914),
        success = Color(0xFF34C759),
        warning = Color(0xFFF5A623),
        danger = Color(0xFFE5484D)
    )
} else {
    AppColors(
        isDark = false,
        bg = Color(0xFFFAFAFC),
        surface = Color(0xFFFFFFFF),
        surfaceAlt = Color(0xFFF0F0F4),
        hairline = Color(0x14000000),
        textPrimary = Color(0xFF111114),
        textSecondary = Color(0xFF5A5A64),
        textTertiary = Color(0xFF8A8A96),
        accent = Color(0xFFE50914),
        success = Color(0xFF1F9D42),
        warning = Color(0xFFB87400),
        danger = Color(0xFFD9383E)
    )
}

fun statusColor(status: String, colors: AppColors): Color = when (status) {
    "Completed", "approved" -> colors.success
    "Watching" -> colors.accent
    "On Hold", "pending" -> colors.warning
    "Dropped", "banned", "deleted" -> colors.danger
    else -> colors.textSecondary
}

/**
 * Reusable 5-column non-sequential season toggle grid for Reality Shows.
 */
@Composable
fun SeasonChecklistGrid(
    seasonNumbers: List<Int>,
    watchedSeasons: List<Int>,
    colors: AppColors,
    enabled: Boolean,
    onToggle: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        seasonNumbers.chunked(5).forEach { rowNums ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowNums.forEach { num ->
                    val isWatched = watchedSeasons.contains(num)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isWatched) colors.success.copy(alpha = 0.18f) else colors.surfaceAlt,
                        border = BorderStroke(
                            if (isWatched) 1.dp else 0.5.dp,
                            if (isWatched) colors.success.copy(alpha = 0.72f) else colors.hairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clickable(enabled = enabled) { onToggle(num) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "S$num",
                                fontFamily = ManropeFont,
                                color = if (isWatched) colors.success else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isWatched) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                repeat(5 - rowNums.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Clean, understated creator credits block — placed inside Settings
 * rather than crowding the user's personal Profile screen.
 */
@Composable
fun MadeByFlickCredits(colors: AppColors, versionLabel: String = "v${BuildConfig.VERSION_NAME}") {
    val uriHandler = LocalUriHandler.current
    val links = listOf(
        "GitHub" to "https://github.com/Flick-Works",
        "Instagram" to "https://instagram.com/Vansh._.patel31",
        "X" to "https://x.com/FlickForReal69"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = colors.hairline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Flick-A-Verse $versionLabel",
                    fontFamily = ManropeFont,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Made by Flick",
                    fontFamily = ManropeFont,
                    color = colors.textTertiary,
                    fontSize = 12.sp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            links.forEach { (label, url) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.surfaceAlt,
                    border = BorderStroke(0.5.dp, colors.hairline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            try {
                                uriHandler.openUri(url)
                            } catch (_: Exception) { }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontFamily = ManropeFont,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}
