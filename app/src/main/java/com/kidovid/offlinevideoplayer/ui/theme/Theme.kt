package com.kidovid.offlinevideoplayer.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = KidsBlue,
    onPrimary = Color.Black,
    primaryContainer = KidsBlue.copy(alpha = 0.2f),
    onPrimaryContainer = KidsBlue,
    secondary = KidsPurple,
    onSecondary = Color.White,
    secondaryContainer = KidsPurple.copy(alpha = 0.2f),
    onSecondaryContainer = KidsPurple,
    tertiary = KidsGreen,
    background = DarkBackground,
    onBackground = Color.White,
    surface = DarkSurface,
    onSurface = Color.White,
    surfaceVariant = DarkCard,
    onSurfaceVariant = Color.White.copy(alpha = 0.7f),
    outline = Color.White.copy(alpha = 0.12f)
)

private val OledColorScheme = darkColorScheme(
    primary = KidsBlue,
    onPrimary = Color.Black,
    primaryContainer = KidsBlue.copy(alpha = 0.2f),
    onPrimaryContainer = KidsBlue,
    secondary = KidsPurple,
    onSecondary = Color.White,
    secondaryContainer = KidsPurple.copy(alpha = 0.2f),
    onSecondaryContainer = KidsPurple,
    tertiary = KidsGreen,
    background = OledBackground,
    onBackground = Color.White,
    surface = OledSurface,
    onSurface = Color.White,
    surfaceVariant = OledCard,
    onSurfaceVariant = Color.White.copy(alpha = 0.7f),
    outline = Color.White.copy(alpha = 0.12f)
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimary.copy(alpha = 0.1f),
    onPrimaryContainer = LightPrimary,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondary.copy(alpha = 0.1f),
    onSecondaryContainer = LightSecondary,
    tertiary = KidsYellow,
    background = LightBackground,
    onBackground = Color.Black,
    surface = LightSurface,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF1F3F4),
    onSurfaceVariant = Color.Black.copy(alpha = 0.6f),
    outline = Color.Black.copy(alpha = 0.12f)
)

private val ColorfulColorScheme = lightColorScheme(
    primary = ColorfulPrimary,
    onPrimary = Color.White,
    primaryContainer = ColorfulPrimary.copy(alpha = 0.15f),
    onPrimaryContainer = ColorfulPrimary,
    secondary = ColorfulSecondary,
    onSecondary = Color.White,
    secondaryContainer = ColorfulSecondary.copy(alpha = 0.15f),
    onSecondaryContainer = ColorfulSecondary,
    tertiary = KidsGreen,
    background = ColorfulBackground,
    onBackground = Color.Black,
    surface = ColorfulSurface,
    onSurface = Color.Black,
    surfaceVariant = ColorfulCard,
    onSurfaceVariant = Color.Black.copy(alpha = 0.6f),
    outline = Color.Black.copy(alpha = 0.12f)
)

@Composable
fun KidsFriendlyVideoPlayerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.OLED -> OledColorScheme
        ThemeMode.COLOR -> ColorfulColorScheme
        else -> DarkColorScheme
    }
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            insetsController.isAppearanceLightStatusBars =
                themeMode == ThemeMode.LIGHT || themeMode == ThemeMode.COLOR
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
