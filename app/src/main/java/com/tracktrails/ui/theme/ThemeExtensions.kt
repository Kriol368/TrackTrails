package com.tracktrails.ui.theme

import androidx.compose.ui.graphics.Brush

fun greenGradientBrush() = Brush.verticalGradient(
    colors = GreenGradient
)

fun lightGreenGradientBrush() = Brush.verticalGradient(
    colors = listOf(PrimaryGreenLight, PrimaryGreen)
)

fun androidx.compose.ui.graphics.Color.lighten(factor: Float = 0.1f): androidx.compose.ui.graphics.Color {
    return androidx.compose.ui.graphics.Color(
        red = (red * (1 - factor) + factor).coerceIn(0f, 1f),
        green = (green * (1 - factor) + factor).coerceIn(0f, 1f),
        blue = (blue * (1 - factor) + factor).coerceIn(0f, 1f),
        alpha = alpha
    )
}

fun androidx.compose.ui.graphics.Color.darken(factor: Float = 0.1f): androidx.compose.ui.graphics.Color {
    return androidx.compose.ui.graphics.Color(
        red = (red * (1 - factor)).coerceIn(0f, 1f),
        green = (green * (1 - factor)).coerceIn(0f, 1f),
        blue = (blue * (1 - factor)).coerceIn(0f, 1f),
        alpha = alpha
    )
}