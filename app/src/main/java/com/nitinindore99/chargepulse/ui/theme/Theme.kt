package com.nitinindore99.chargepulse.ui.theme

import android.app.Activity
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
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
    val accentSoft: Color,
    val onAccent: Color,
    val danger: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassRim: Color,
    val isDark: Boolean
)

/** Warm minimal soft cream & single emerald green accent */
val LightInstrumentPalette = InstrumentPalette(
    background = Color(0xFFFAF6EE),       // Soft warm cream
    surface = Color(0xFFFFFFFF),          // Clean crisp card surface
    surfaceSubtle = Color(0xFFF3EDE0),    // Soft cream inset tint
    paperGridMinor = Color(0xFFECE4D2),   // Subtle chart ruling
    gridLine = Color(0xFFE0D7C5),         // Soft warm card border
    inkPrimary = Color(0xFF141816),       // High-contrast deep charcoal ink
    inkSecondary = Color(0xFF47514B),     // High-contrast warm slate
    accent = Color(0xFF15803D),           // Single emerald green accent
    accentSoft = Color(0xFFE6F4EB),       // Soft green pill tint
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFB91C1C),
    glassFillTop = Color(0xE6FFFFFF),
    glassFillBottom = Color(0xCCFAF6EE),
    glassRim = Color(0xBFFFFFFF),
    isDark = false
)

/** Charcoal dark mode & single bright green accent */
val DarkInstrumentPalette = InstrumentPalette(
    background = Color(0xFF141615),       // Warm matte charcoal
    surface = Color(0xFF1D211F),          // Clean dark card surface
    surfaceSubtle = Color(0xFF252A27),    // Dark inset surface
    paperGridMinor = Color(0xFF282E2B),
    gridLine = Color(0xFF323935),
    inkPrimary = Color(0xFFF5F3ED),       // High-contrast off-white
    inkSecondary = Color(0xFFB3BCB6),     // High-contrast muted grey
    accent = Color(0xFF22C55E),           // Single green accent
    accentSoft = Color(0xFF163322),
    onAccent = Color(0xFF071A0E),
    danger = Color(0xFFF87171),
    glassFillTop = Color(0xE0252B28),
    glassFillBottom = Color(0xCC161A18),
    glassRim = Color(0x47FFFFFF),
    isDark = true
)

val LocalInstrumentPalette = staticCompositionLocalOf { LightInstrumentPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

object AppShapes {
    val card = RoundedCornerShape(20.dp)
    val tile = RoundedCornerShape(14.dp)
    val pill = RoundedCornerShape(999.dp)
    val input = RoundedCornerShape(16.dp)
}

object InstrumentTypography {
    val heroReadout = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    )

    val metricValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 27.sp,
        fontFeatureSettings = "tnum"
    )

    val metricSubValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    )

    val labelCaps = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp
    )

    val bodyText = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    )
}

/**
 * Liquid glass surface used strictly for the floating navigation bar and floating buttons.
 */
fun Modifier.liquidGlass(
    palette: InstrumentPalette,
    shape: Shape = AppShapes.pill
): Modifier = this
    .shadow(elevation = 12.dp, shape = shape, clip = false)
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = listOf(palette.glassFillTop, palette.glassFillBottom)
        ),
        shape = shape
    )
    .border(width = 1.dp, color = palette.glassRim, shape = shape)
    .border(width = 0.5.dp, color = palette.gridLine.copy(alpha = 0.6f), shape = shape)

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

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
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
