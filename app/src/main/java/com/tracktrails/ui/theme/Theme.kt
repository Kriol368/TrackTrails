package com.tracktrails.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TrackTrailsLightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = PrimaryGreenLight,
    onPrimaryContainer = PrimaryGreenDark,

    secondary = AccentBlue,
    onSecondary = Color.White,
    secondaryContainer = AccentBlue.copy(alpha = 0.1f),
    onSecondaryContainer = AccentBlue,

    tertiary = AccentAmber,
    onTertiary = Color.Black,
    tertiaryContainer = AccentAmber.copy(alpha = 0.1f),
    onTertiaryContainer = AccentAmber,

    background = BackgroundWhite,
    onBackground = OnSurfaceDark,

    surface = SurfaceWhite,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceGray,
    onSurfaceVariant = OnSurfaceMedium,

    error = ErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorRedDark,

    outline = Color(0xFFE0E0E0),
    outlineVariant = Color(0xFFEEEEEE),

    scrim = Color.Black.copy(alpha = 0.5f)
)

@Composable
fun TrackTrailsTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
        }
    }

    MaterialTheme(
        colorScheme = TrackTrailsLightColorScheme,
        typography = Typography,
        content = content
    )
}