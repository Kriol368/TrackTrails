package com.tracktrails.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat

val TrackTrailsGreen = Color(0xFF4CAF50)
val DarkGreen = Color(0xFF388E3C)
val LightGreen = Color(0xFF81C784)
val SurfaceGreen = Color(0xFFF1F8E9)
val DarkSurfaceGreen = Color(0xFF1B5E20)

private val LightColorScheme = lightColorScheme(
    primary = TrackTrailsGreen,
    onPrimary = Color.White,
    primaryContainer = LightGreen,
    onPrimaryContainer = DarkGreen,
    secondary = Color(0xFF2196F3), // Azul como color secundario
    secondaryContainer = Color(0xFFBBDEFB),
    onSecondaryContainer = Color(0xFF0D47A1),
    tertiary = Color(0xFF9C27B0), // Púrpura como color terciario
    background = SurfaceGreen,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF5F5F5),
    onSurfaceVariant = Color(0xFF616161),
    error = Color(0xFFD32F2F),
    errorContainer = Color(0xFFFFCDD2),
    onErrorContainer = Color(0xFFB71C1C),
    outline = Color(0xFFBDBDBD)
)

private val DarkColorScheme = darkColorScheme(
    primary = LightGreen,
    onPrimary = Color.Black,
    primaryContainer = DarkSurfaceGreen,
    onPrimaryContainer = LightGreen,
    secondary = Color(0xFF64B5F6),
    secondaryContainer = Color(0xFF0D47A1),
    onSecondaryContainer = Color(0xFFBBDEFB),
    tertiary = Color(0xFFCE93D8),
    background = Color(0xFF121212),
    onBackground = Color.White,
    surface = Color(0xFF1E1E1E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2D2D2D),
    onSurfaceVariant = Color(0xFFCCCCCC),
    error = Color(0xFFCF6679),
    errorContainer = Color(0xFFB00020),
    onErrorContainer = Color(0xFFFFCDD2),
    outline = Color(0xFF444444)
)

// Para fuentes, usaré las predeterminadas pero con pesos modificados
val Typography = androidx.compose.material3.Typography(
    displayLarge = androidx.compose.material3.Typography().displayLarge.copy(fontWeight = FontWeight.Bold),
    displayMedium = androidx.compose.material3.Typography().displayMedium.copy(fontWeight = FontWeight.Bold),
    displaySmall = androidx.compose.material3.Typography().displaySmall.copy(fontWeight = FontWeight.Bold),

    headlineLarge = androidx.compose.material3.Typography().headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = androidx.compose.material3.Typography().headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = androidx.compose.material3.Typography().headlineSmall.copy(fontWeight = FontWeight.SemiBold),

    titleLarge = androidx.compose.material3.Typography().titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = androidx.compose.material3.Typography().titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = androidx.compose.material3.Typography().titleSmall.copy(fontWeight = FontWeight.Medium),

    bodyLarge = androidx.compose.material3.Typography().bodyLarge.copy(fontWeight = FontWeight.Normal),
    bodyMedium = androidx.compose.material3.Typography().bodyMedium.copy(fontWeight = FontWeight.Normal),
    bodySmall = androidx.compose.material3.Typography().bodySmall.copy(fontWeight = FontWeight.Normal),

    labelLarge = androidx.compose.material3.Typography().labelLarge.copy(fontWeight = FontWeight.Medium),
    labelMedium = androidx.compose.material3.Typography().labelMedium.copy(fontWeight = FontWeight.Medium),
    labelSmall = androidx.compose.material3.Typography().labelSmall.copy(fontWeight = FontWeight.Medium)
)

@Composable
fun TrackTrailsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}