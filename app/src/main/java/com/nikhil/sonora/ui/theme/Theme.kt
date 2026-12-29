package com.nikhil.sonora.ui.theme

import com.nikhil.sonora.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.graphics.SolidColor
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

// Graphite like hi-fi equipment, with one amber dial lamp. Surfaces stay neutral so cover art carries the color.
private fun scheme(dark: Boolean): ColorScheme {
    fun c(d: Long, l: Long) = Color(if (dark) d else l)
    val bg = c(0xFF000000, 0xFFFAFAF9)
    val text = c(0xFFEDEDEB, 0xFF1A1A19)
    val muted = c(0xFFA1A19D, 0xFF5E5E5A)
    val raised = c(0xFF202022, 0xFFE8E8E5)
    val amber = c(0xFFF2AD42, 0xFF8A5200)
    val onAmber = c(0xFF211400, 0xFFFFFFFF)
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = amber, onPrimary = onAmber, primaryContainer = raised, onPrimaryContainer = text,
        secondary = muted, onSecondary = bg, secondaryContainer = raised, onSecondaryContainer = text,
        tertiary = amber, onTertiary = onAmber, tertiaryContainer = raised, onTertiaryContainer = text,
        background = bg, onBackground = text, surface = bg, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = muted, surfaceTint = muted,
        outline = c(0xFF4A4A4C, 0xFFB5B5B1), outlineVariant = c(0xFF242426, 0xFFE2E2DF),
        surfaceContainerLowest = bg,
        surfaceContainerLow = c(0xFF0C0C0D, 0xFFF4F4F2),
        surfaceContainer = c(0xFF131314, 0xFFF0F0EE),
        surfaceContainerHigh = c(0xFF1A1A1C, 0xFFEBEBE8),
        surfaceContainerHighest = raised,
    )
}

private val DarkColors = scheme(dark = true)
private val LightColors = scheme(dark = false)

/** Dynamic dark themes stay pure black, so OLED pixels switch off during long offline listening. */
private fun ColorScheme.asAmoled(): ColorScheme = copy(background = Color.Black, surface = Color.Black)

// Bundled with the app, so it needs no network.
private val Barlow = FontFamily(
    Font(R.font.barlow_regular),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

private val SonoraTypography = Typography().run {
    fun TextStyle.own(weight: FontWeight = FontWeight.Normal) =
        copy(fontFamily = Barlow, fontWeight = weight, letterSpacing = 0.sp, fontFeatureSettings = "tnum")
    val medium = FontWeight.Medium
    val strong = FontWeight.SemiBold
    copy(
        displayLarge = displayLarge.own(), displayMedium = displayMedium.own(), displaySmall = displaySmall.own(),
        headlineLarge = headlineLarge.own(strong), headlineMedium = headlineMedium.own(strong),
        headlineSmall = headlineSmall.own(strong),
        titleLarge = titleLarge.own(strong), titleMedium = titleMedium.own(medium), titleSmall = titleSmall.own(medium),
        bodyLarge = bodyLarge.own(), bodyMedium = bodyMedium.own(), bodySmall = bodySmall.own().copy(fontSize = 13.sp),
        labelLarge = labelLarge.own(medium), labelMedium = labelMedium.own(medium), labelSmall = labelSmall.own(medium),
    )
}

private val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/** A single flat accent color. */
@Composable
fun accentBrush(): Brush = SolidColor(MaterialTheme.colorScheme.primary)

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
