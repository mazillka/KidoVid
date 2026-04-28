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
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager


private val DarkColorScheme = darkColorScheme(
    primary = KidsBlue,
    secondary = KidsPurple,
    tertiary = KidsGreen,
    background = KidsBackground,
    surface = DarkCardBackground,
    onBackground = Color.White,
    onSurface = Color.White,
    onPrimary = Color.Black
)

private val OledColorScheme = darkColorScheme(
    primary = KidsBlue,
    secondary = KidsPurple,
    tertiary = KidsGreen,
    background = OledBackground,
    surface = OledSurface,
    onBackground = Color.White,
    onSurface = Color.White,
    onPrimary = Color.Black
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    secondary = LightSecondary,
    tertiary = KidsYellow,
    background = LightBackground,
    surface = LightSurface,
    onBackground = Color.Black,
    onSurface = Color.Black,
    onPrimary = Color.White
)

private val ColorfulColorScheme = lightColorScheme(
    primary = ColorfulPrimary,
    secondary = ColorfulSecondary,
    tertiary = KidsGreen,
    background = ColorfulBackground,
    surface = ColorfulSurface,
    onBackground = Color.Black,
    onSurface = Color.Black,
    onPrimary = Color.White
)

@Composable
fun KidsFriendlyVideoPlayerTheme(
    themeMode: SettingsManager.ThemeMode = SettingsManager.ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        SettingsManager.ThemeMode.LIGHT -> LightColorScheme
        SettingsManager.ThemeMode.OLED -> OledColorScheme
        SettingsManager.ThemeMode.COLOR -> ColorfulColorScheme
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
                themeMode == SettingsManager.ThemeMode.LIGHT || themeMode == SettingsManager.ThemeMode.COLOR
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
