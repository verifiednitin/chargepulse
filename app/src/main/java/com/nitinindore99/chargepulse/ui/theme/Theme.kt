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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitinindore99.chargepulse.domain.AppThemeMode

@Immutable
data class InstrumentPalette(
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val paperGridMinor: Color,
    val gridLine: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val isDark: Boolean
)

/** Archival drafting paper & fountain-pen ink palette */
val LightInstrumentPalette = InstrumentPalette(
    background = Color(0xFFF7F3E8),      // Warm archival cotton drafting paper
    surface = Color(0xFFEFE9D8),         // Ruled ledger paper header
    surfaceSubtle = Color(0xFFE7DFCC),   // Inset graph sheet
    paperGridMinor = Color(0xFFE5DEC9),  // Fine graph-paper ruling
    gridLine = Color(0xFFB5AA92),        // Fountain-pen ruled border
    inkPrimary = Color(0xFF18202C),      // Deep blue-black fountain pen ink
    inkSecondary = Color(0xFF566070),    // Muted graphite / slate ink
    accent = Color(0xFFC84B14),          // Vermilion-copper drafting ink
    onAccent = Color(0xFFFFFBF2),
    danger = Color(0xFFA62117),          // Crimson red drafting ink
    isDark = false
)

/** Matte slate drafting board & copper ink palette for optional dark mode */
val DarkInstrumentPalette = InstrumentPalette(
    background = Color(0xFF121417),
    surface = Color(0xFF1A1D22),
    surfaceSubtle = Color(0xFF21252B),
    paperGridMinor = Color(0xFF1D2127),
    gridLine = Color(0xFF333942),
    inkPrimary = Color(0xFFF0ECE1),
    inkSecondary = Color(0xFF9BA3AE),
    accent = Color(0xFFE8713A),
    onAccent = Color(0xFF121417),
    danger = Color(0xFFEF5350),
    isDark = true
)

val LocalInstrumentPalette = staticCompositionLocalOf { LightInstrumentPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

object InstrumentTypography {
    val heroReadout = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 46.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    )

    val metricValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        fontFeatureSettings = "tnum"
    )

    val metricSubValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    )

    val labelCaps = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.9.sp
    )

    val bodyText = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
}

fun Modifier.draftingPaperGrid(lineColor: Color): Modifier = drawBehind {
    val stepPx = 20.dp.toPx()
    val strokePx = 0.6.dp.toPx()
    var x = stepPx
    while (x < size.width) {
        drawLine(
            color = lineColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = strokePx
        )
        x += stepPx
    }
    var y = stepPx
    while (y < size.height) {
        drawLine(
            color = lineColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokePx
        )
        y += stepPx
    }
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

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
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
