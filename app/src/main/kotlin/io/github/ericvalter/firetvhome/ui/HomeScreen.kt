package io.github.ericvalter.firetvhome.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.R
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppEntry
import io.github.ericvalter.firetvhome.photos.Photo

@Composable
fun HomeScreen(
    entries: List<AppEntry>,
    selected: String?,
    apps: InstalledApps,
    photo: Photo?,
    resting: Boolean,
    onSelect: (AppEntry) -> Unit,
    onOpen: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val current = entries.find { it.packageName == selected } ?: entries.firstOrNull()
    val art by rememberArt(current, apps)
    val accent by animateColorAsState(
        targetValue = art?.let { Color(it.accent) } ?: Color(0xFF17324D),
        animationSpec = tween(600),
        label = "cor do fundo",
    )
    val controls by animateFloatAsState(if (resting) 0f else 1f, tween(500), label = "apps sobre a foto")

    if (photo != null) PhotoBackdrop(photo, resting)
    if (controls < 1f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - controls }.padding(horizontal = 48.dp, vertical = 36.dp)) {
            Clock(large = true, Modifier.align(Alignment.BottomStart).testTag("relogio-grande"))
        }
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = controls }.glow({ accent }, overPhoto = photo != null),
    ) {
        TopBar(onOpenSettings, Modifier.align(Alignment.TopCenter))
        if (current == null) {
            EmptyHome(Modifier.align(Alignment.Center))
        } else {
            key(entries) {
                Carousel(
                    entries,
                    current,
                    label = { it.label },
                    onSelect = onSelect,
                    onOpen = onOpen,
                    modifier = Modifier.align(Alignment.Center),
                ) { app, modifier ->
                    val art by rememberArt(app, apps)
                    AppArtwork(art, modifier)
                }
            }
            CarouselTitle(current.label, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun EmptyHome(modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Nenhum aplicativo escolhido", style = MaterialTheme.typography.headlineSmall)
    Text(
        "Abra a engrenagem e entre em Escolher aplicativos.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun TopBar(onOpenSettings: () -> Unit, modifier: Modifier) {
    Row(
        // Margem para TVs que cortam as bordas da imagem.
        modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Clock(large = false)
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.settings), contentDescription = "Ajustes")
        }
    }
}
