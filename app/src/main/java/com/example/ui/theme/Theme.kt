package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

private val DarkColorScheme = darkColorScheme(
    primary = CyberCyanPrimary,
    onPrimary = CyberOnCyan,
    primaryContainer = Color(0xFF004D5A),
    onPrimaryContainer = CyberCyanLight,
    secondary = CyberBlueSecondary,
    onSecondary = CyberBlueOnSecondary,
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = CyberEmeraldTertiary,
    onTertiary = CyberEmeraldOnTertiary,
    background = CyberBackgroundDark,
    onBackground = Color(0xFFE2E8F0),
    surface = CyberSurfaceDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = CyberSurfaceVariantDark,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = CyberCardBorderDark,
    outlineVariant = Color(0xFF1E293B),
    error = CyberRedError,
    onError = Color(0xFF4C0519)
)

private val LightColorScheme = lightColorScheme(
    primary = TechPrimaryLight,
    onPrimary = TechOnPrimaryLight,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0369A1),
    secondary = TechSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBAE6FD),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = TechTertiaryLight,
    onTertiary = Color.White,
    background = CyberBackgroundLight,
    onBackground = TechTextPrimaryLight,
    surface = CyberSurfaceLight,
    onSurface = TechTextPrimaryLight,
    surfaceVariant = CyberSurfaceVariantLight,
    onSurfaceVariant = TechTextSecondaryLight,
    outline = CyberCardBorderLight,
    outlineVariant = Color(0xFFCBD5E1),
    error = CyberRedError,
    onError = Color.White
)

@Composable
fun PDFROXTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
