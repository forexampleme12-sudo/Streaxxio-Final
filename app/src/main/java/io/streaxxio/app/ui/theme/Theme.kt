package io.streaxxio.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode { System, Light, Dark }

data class GlassTokens(
    val tint: Color,
    val stroke: Color,
    val blurRadius: Float,
    val highText: Color,
    val midText: Color,
    val isDark: Boolean
)

val LocalGlass = staticCompositionLocalOf {
    GlassTokens(GlassTintDark, GlassStrokeDark, 28f, TextHighDark, TextMidDark, true)
}

private val DarkScheme = darkColorScheme(
    primary = AccentViolet, onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2140), onPrimaryContainer = AccentGlow,
    secondary = AccentGlow, onSecondary = DarkVoid,
    background = DarkVoid, onBackground = TextHighDark,
    surface = DarkBase, onSurface = TextHighDark,
    surfaceVariant = DarkRaised, onSurfaceVariant = TextMidDark,
    outline = Color(0xFF3A3648)
)

private val LightScheme = lightColorScheme(
    primary = AccentInk, onPrimary = Color.White,
    primaryContainer = Color(0xFFE7DDFF), onPrimaryContainer = Color(0xFF2B1266),
    secondary = AccentInk, onSecondary = Color.White,
    background = LightMilk, onBackground = TextHighLight,
    surface = LightBase, onSurface = TextHighLight,
    surfaceVariant = LightRaised, onSurfaceVariant = TextMidLight,
    outline = Color(0xFFC9C3DA)
)

@Composable
fun StreaxxioTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }
    val tokens = if (dark) {
        GlassTokens(GlassTintDark, GlassStrokeDark, 28f, TextHighDark, TextMidDark, true)
    } else {
        GlassTokens(GlassTintLight, GlassStrokeLight, 18f, TextHighLight, TextMidLight, false)
    }

    CompositionLocalProvider(LocalGlass provides tokens) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = StreaxxioType,
            content = content
        )
    }
}
