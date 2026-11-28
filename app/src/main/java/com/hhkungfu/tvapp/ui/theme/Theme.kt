package com.hhkungfu.tvapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val Accent = Color(0xFFE50914)
val Background = Color(0xFF0E0E10)
val SurfaceColor = Color(0xFF1C1C20)
val TextDim = Color(0xFFB3B3B3)

@Composable
fun HhkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            background = Background,
            surface = SurfaceColor,
            onSurface = Color.White,
            onBackground = Color.White,
            surfaceVariant = SurfaceColor,
            onSurfaceVariant = TextDim,
            border = Accent,
        ),
        content = content,
    )
}
