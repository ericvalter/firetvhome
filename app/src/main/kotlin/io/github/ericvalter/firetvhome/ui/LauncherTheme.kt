package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val colors = darkColorScheme(
    primary = Color(0xFFFFB454),
    onPrimary = Color(0xFF2B1A00),
    surface = Color(0xFF101418),
    surfaceVariant = Color(0xFF232B33),
    onSurface = Color(0xFFF2F4F6),
    onSurfaceVariant = Color(0xFFC5CCD3),
    border = Color(0xFFFFB454),
)

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF17324D), colors.surface))),
            ) { content() }
        }
    }
}
