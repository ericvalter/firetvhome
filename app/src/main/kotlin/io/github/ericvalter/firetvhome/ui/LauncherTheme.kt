package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import io.github.ericvalter.firetvhome.R

private val colors = darkColorScheme(
    primary = Color(0xFFFFB454),
    onPrimary = Color(0xFF2B1A00),
    surface = Color(0xFF101418),
    surfaceVariant = Color(0xFF232B33),
    onSurface = Color(0xFFF2F4F6),
    onSurfaceVariant = Color(0xFFC5CCD3),
    border = Color(0xFFFFB454),
)

private val outfit = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
)

private val typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = outfit),
        displaySmall = displaySmall.copy(fontFamily = outfit),
        headlineLarge = headlineLarge.copy(fontFamily = outfit),
        headlineSmall = headlineSmall.copy(fontFamily = outfit),
        titleLarge = titleLarge.copy(fontFamily = outfit),
        titleMedium = titleMedium.copy(fontFamily = outfit),
        bodyLarge = bodyLarge.copy(fontFamily = outfit),
        labelLarge = labelLarge.copy(fontFamily = outfit),
    )
}

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF17324D), colors.surface))),
            ) { content() }
        }
    }
}
