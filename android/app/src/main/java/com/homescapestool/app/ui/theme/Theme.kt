package com.homescapestool.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Deep-black studio palette with a gold/teal accent pair. */
object Palette {
    val Bg = Color(0xFF05060A)
    val BgElev = Color(0xFF0B0E15)
    val Surface = Color(0xFF11151F)
    val SurfaceHi = Color(0xFF161C29)
    val Stroke = Color(0xFF232A3A)
    val Gold = Color(0xFFFFC24B)
    val GoldDeep = Color(0xFFF09A28)
    val Teal = Color(0xFF4EE1C1)
    val Violet = Color(0xFF8C7BFF)
    val Text = Color(0xFFF2F5FC)
    val Muted = Color(0xFF8B94A8)
    val Dim = Color(0xFF5D6577)
    val Ok = Color(0xFF43D98B)
    val Warn = Color(0xFFFFB020)
    val Err = Color(0xFFFF5C6C)
}

private val scheme = darkColorScheme(
    primary = Palette.Gold,
    onPrimary = Color(0xFF1A1204),
    primaryContainer = Color(0xFF3A2A08),
    onPrimaryContainer = Palette.Gold,
    secondary = Palette.Teal,
    onSecondary = Color(0xFF04231C),
    tertiary = Palette.Violet,
    background = Palette.Bg,
    onBackground = Palette.Text,
    surface = Palette.Surface,
    onSurface = Palette.Text,
    surfaceVariant = Palette.SurfaceHi,
    onSurfaceVariant = Palette.Muted,
    outline = Palette.Stroke,
    error = Palette.Err,
    onError = Color.White,
)

private val type = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
    ),
)

val PanelRadius = 22.dp

@Composable
fun HomescapesToolTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
