package com.wavedroid.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.wavedroid.app.domain.model.ThemeMode

private fun buildDarkScheme(amoled: Boolean) = darkColorScheme(
    primary = WavePrimaryDarkTheme,
    onPrimary = Color.White,
    primaryContainer = WavePrimaryContainerDark,
    onPrimaryContainer = WaveOnPrimaryContainerDark,
    secondary = WaveSecondaryDarkTheme,
    onSecondary = Color(0xFF2B000A),
    background = if (amoled) WaveAmoledBackground else WaveDarkBackground,
    onBackground = WaveDarkTextPrimary,
    surface = if (amoled) WaveAmoledBackground else WaveDarkSurface,
    onSurface = WaveDarkTextPrimary,
    surfaceVariant = if (amoled) Color(0xFF120B0D) else WaveDarkSurfaceElevated,
    onSurfaceVariant = WaveDarkTextSecondary,
    outline = WaveDarkDivider,
    error = WaveError,
    onError = Color.White
)

private fun buildLightScheme() = lightColorScheme(
    primary = WavePrimaryLightTheme,
    onPrimary = Color.White,
    primaryContainer = WavePrimaryContainerLight,
    onPrimaryContainer = WaveOnPrimaryContainerLight,
    secondary = WaveSecondaryLightTheme,
    onSecondary = Color.White,
    background = WaveLightBackground,
    onBackground = WaveLightTextPrimary,
    surface = WaveLightSurface,
    onSurface = WaveLightTextPrimary,
    surfaceVariant = WaveLightSurfaceElevated,
    onSurfaceVariant = WaveLightTextSecondary,
    outline = WaveLightDivider,
    error = WaveError,
    onError = Color.White
)

@Composable
fun WaveDroidTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    amoledDarkMode: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) {
            val dyn = dynamicDarkColorScheme(context)
            if (amoledDarkMode) {
                dyn.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceVariant = Color(0xFF110D0F)
                )
            } else {
                dyn
            }
        } else {
            dynamicLightColorScheme(context)
        }
    } else {
        if (isDark) buildDarkScheme(amoledDarkMode) else buildLightScheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
