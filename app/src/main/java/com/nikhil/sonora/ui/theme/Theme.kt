package com.nikhil.sonora.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Sonora's own colors: pure black, with a violet-to-pink glow as the accent.
private val Violet = Color(0xFFA78BFF)
private val Pink = Color(0xFFFF7AC3)

private val DarkColors = darkColorScheme(
    primary = Violet,
    onPrimary = Color(0xFF1A0A52),
    primaryContainer = Color(0xFF2E1F6B),
    onPrimaryContainer = Color(0xFFE3DBFF),
    secondary = Color(0xFF9FB0FF),
    onSecondary = Color(0xFF0E1A55),
    secondaryContainer = Color(0xFF232A57),
    onSecondaryContainer = Color(0xFFDDE2FF),
    tertiary = Pink,
    onTertiary = Color(0xFF45002A),
    tertiaryContainer = Color(0xFF5A1F45),
    onTertiaryContainer = Color(0xFFFFD8EC),
    background = Color.Black,
    onBackground = Color(0xFFECEAF4),
    surface = Color.Black,
    onSurface = Color(0xFFECEAF4),
    surfaceVariant = Color(0xFF23232C),
    onSurfaceVariant = Color(0xFFA9A7BA),
    outline = Color(0xFF5B5A6B),
    outlineVariant = Color(0xFF2B2A36),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0E),
    surfaceContainer = Color(0xFF121217),
    surfaceContainerHigh = Color(0xFF1A1A21),
    surfaceContainerHighest = Color(0xFF23232C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3FD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF1B0B5C),
    tertiary = Color(0xFFC21E7E),
    background = Color(0xFFFBF9FF),
    surface = Color(0xFFFBF9FF),
)

/** Dark themes are always pure black, so the screen can switch pixels off (OLED) and the glow stands out. */
private fun ColorScheme.asAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0E),
    surfaceContainer = Color(0xFF121217),
    surfaceContainerHigh = Color(0xFF1A1A21),
    surfaceContainerHighest = Color(0xFF23232C),
)

private val SonoraTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

private val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

/** The glowing violet-to-pink gradient used for the play button, titles and highlights. */
@Composable
fun accentBrush(): Brush = Brush.linearGradient(
    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
)

@Composable
fun SonoraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) {
                dynamicDarkColorScheme(context).asAmoled()
            } else {
                dynamicLightColorScheme(context)
            }
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content,
    )
}
