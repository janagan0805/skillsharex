package com.example.skillsharex.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class ThemeController(
    val isDark: Boolean = false,
    val onToggleDark: (Boolean) -> Unit = {}
)

val LocalThemeController = staticCompositionLocalOf { ThemeController() }

private val LightColors = lightColorScheme(
    primary = Color(0xFF544DCA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E7FF),
    onPrimaryContainer = Color(0xFF1F1B52),
    secondary = Color(0xFF6E5FE0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0EEFF),
    onSecondaryContainer = Color(0xFF2B236E),
    tertiary = Color(0xFF2563EB),
    onTertiary = Color.White,
    background = Color(0xFFF6F5FC),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFECEEF5),
    onSurfaceVariant = Color(0xFF525B6C),
    outline = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFFE2E5EC),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9D96FF),
    onPrimary = Color(0xFF16133B),
    primaryContainer = Color(0xFF2D2A6E),
    onPrimaryContainer = Color(0xFFECEBFF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF11142B),
    secondaryContainer = Color(0xFF25284A),
    onSecondaryContainer = Color(0xFFE0E2FF),
    tertiary = Color(0xFF60A5FA),
    onTertiary = Color(0xFF0F172A),
    background = Color(0xFF0F1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1A1D33),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF242842),
    onSurfaceVariant = Color(0xFFB7C0D1),
    outline = Color(0xFF474E73),
    outlineVariant = Color(0xFF323759),
    error = Color(0xFFF87171),
    onError = Color(0xFF2A0A0A),
    errorContainer = Color(0xFF4C1D24),
    onErrorContainer = Color(0xFFFECACA)
)

val DarkCard = Color(0xFF1A1D33)

@Composable
fun SkillShareXTheme(
    darkTheme: Boolean = false,
    onToggleDark: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalThemeController provides ThemeController(
            isDark = darkTheme,
            onToggleDark = onToggleDark
        )
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = SkillShareTypography,
            content = content
        )
    }
}
