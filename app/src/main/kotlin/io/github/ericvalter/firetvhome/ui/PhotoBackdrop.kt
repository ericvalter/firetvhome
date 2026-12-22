package io.github.ericvalter.firetvhome.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import io.github.ericvalter.firetvhome.photos.Photo

/** Corta mais embaixo que em cima, para preservar os rostos. */
private val faces = BiasAlignment(0f, -0.4f)

/** Nítida com a TV parada; desfocada e escura quando os apps estão por cima. */
@Composable
fun PhotoBackdrop(photo: Photo, resting: Boolean) {
    val covered by animateFloatAsState(if (resting) 0f else 1f, tween(700), label = "desfoque da foto")
    Crossfade(photo, animationSpec = tween(1_500), label = "troca de foto") { shown ->
        Box(Modifier.fillMaxSize().testTag("foto")) {
            if (!shown.fillsScreen) Blurred(shown, Modifier.drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = 0.35f)
            })
            Image(
                shown.sharp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = if (shown.fillsScreen) faces else BiasAlignment(0f, 0f),
                contentScale = if (shown.fillsScreen) ContentScale.Crop else ContentScale.Fit,
            )
            Blurred(shown, Modifier.graphicsLayer { alpha = covered })
        }
    }
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Color.Black, alpha = 0.4f * covered)
            // Base escura para o relógio e o nome do app.
            drawRect(
                Brush.verticalGradient(
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.7f),
                ),
            )
        },
    )
}

@Composable
private fun Blurred(photo: Photo, modifier: Modifier) = Image(
    photo.blurred,
    contentDescription = null,
    modifier = modifier.fillMaxSize(),
    alignment = faces,
    contentScale = ContentScale.Crop,
)
