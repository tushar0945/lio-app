package com.cravita.lio.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object LioColors {
    val Bg = Color(0xFF070A10)
    val Surface = Color(0xFF0F1420)
    val SurfaceElevated = Color(0xFF161D2E)
    val Border = Color(0xFF1E293B)
    val BorderSubtle = Color(0xFF162032)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Cyan = Color(0xFF22D3EE)
    val Violet = Color(0xFFA78BFA)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFF43F5E)
}

object LioSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}

object LioShapes {
    val card = RoundedCornerShape(14.dp)
    val button = RoundedCornerShape(10.dp)
    val input = RoundedCornerShape(12.dp)
    val pill = RoundedCornerShape(99.dp)
    val chip = RoundedCornerShape(8.dp)
}

object LioType {
    val Title = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = LioColors.TextPrimary
    )
    val SectionTitle = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = LioColors.TextPrimary
    )
    val Body = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        color = LioColors.TextPrimary
    )
    val MetricLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    )
    val MonoSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        fontFeatureSettings = "tnum"
    )
    val LabelCaps = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
        color = LioColors.TextMuted
    )
}

private val DarkScheme = darkColorScheme(
    background = LioColors.Bg,
    surface = LioColors.Surface,
    surfaceVariant = LioColors.SurfaceElevated,
    primary = LioColors.Cyan,
    secondary = LioColors.Violet,
    onBackground = LioColors.TextPrimary,
    onSurface = LioColors.TextPrimary,
    outline = LioColors.Border
)

@Composable
fun LioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkScheme, content = content)
}
