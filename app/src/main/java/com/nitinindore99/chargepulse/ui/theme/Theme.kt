package com.nitinindore99.chargepulse.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nitinindore99.chargepulse.domain.AppThemeMode

@Immutable
data class InstrumentPalette(
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val gridLine: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val isDark: Boolean
)

val LightInstrumentPalette = InstrumentPalette(
    background = Color(0xFFF4F4F0),
    surface = Color(0xFFEAEAE4),
    surfaceSubtle = Color(0xFFE2E2DC),
    gridLine = Color(0xFFC4C4BC),
    inkPrimary = Color(0xFF141619),
    inkSecondary = Color(0xFF525760),
    accent = Color(0xFFD97706),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFB91C1C),
    isDark = false
)

val DarkInstrumentPalette = InstrumentPalette(
    background = Color(0xFF111214),
    surface = Color(0xFF181A1E),
    surfaceSubtle = Color(0xFF1F2227),
    gridLine = Color(0xFF2D3138),
    inkPrimary = Color(0xFFF2F3EE),
    inkSecondary = Color(0xFF9AA0A8),
    accent = Color(0xFFF59E0B),
    onAccent = Color(0xFF111214),
    danger = Color(0xFFEF4444),
    isDark = true
)

val LocalInstrumentPalette = staticCompositionLocalOf { LightInstrumentPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

object InstrumentTypography {
    val heroReadout = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum"
    )

    val metricValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum"
    )

    val metricSubValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    )

    val labelCaps = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp
    )

    val bodyText = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
}

fun isReducedMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    } catch (_: Exception) {
        false
    }
}

@Composable
fun ChargePulseTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val palette = if (useDark) DarkInstrumentPalette else LightInstrumentPalette
    val context = LocalContext.current
    val reducedMotion = isReducedMotionEnabled(context)

    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            outline = palette.gridLine,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            outline = palette.gridLine,
            error = palette.danger
        )
    }

    CompositionLocalProvider(
        LocalInstrumentPalette provides palette,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}
