package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import io.github.ericvalter.firetvhome.apps.AppArt
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberArt(app: AppEntry?, apps: InstalledApps): State<AppArt?> =
    produceState(app?.let(apps::cachedArt), app) {
        value = app?.let { apps.cachedArt(it) ?: withContext(Dispatchers.IO) { apps.loadArt(it) } }
    }

/** Banner do app ou, para quem só tem ícone, o ícone sobre a cor dele. */
@Composable
fun AppArtwork(art: AppArt?, modifier: Modifier = Modifier) {
    Box(modifier.background(Color(0xFF232B33)), contentAlignment = Alignment.Center) {
        when {
            art == null -> Unit
            art.isBanner -> Image(art.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> {
                val accent = Color(art.accent)
                val shades = listOf(lerp(accent, Color.Black, 0.35f), lerp(accent, Color.Black, 0.75f))
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(shades)))
                Image(art.image, null, Modifier.fillMaxHeight(0.55f), contentScale = ContentScale.Fit)
            }
        }
    }
}
