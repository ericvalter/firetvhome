package io.github.ericvalter.firetvhome.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.apps.AppArt
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppEntry
import io.github.ericvalter.firetvhome.domain.HomeContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

private const val COLUMNS = 5

@Composable
fun HomeScreen(
    content: HomeContent,
    apps: InstalledApps,
    onOpen: (AppEntry) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val firstCard = remember { FocusRequester() }
    val hasApps = content.favorites.isNotEmpty() || content.others.isNotEmpty()
    LaunchedEffect(hasApps) { if (hasApps) firstCard.requestFocus() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize(),
        // Margem para TVs que cortam as bordas da imagem.
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "topo", span = { GridItemSpan(maxLineSpan) }) { TopBar(onOpenSettings) }
        section("Favoritos", content.favorites, firstCard, apps, onOpen, onToggleFavorite)
        section(
            title = "Apps",
            entries = content.others,
            firstCard = firstCard.takeIf { content.favorites.isEmpty() },
            apps = apps,
            onOpen = onOpen,
            onToggleFavorite = onToggleFavorite,
        )
        item(key = "dica", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "Segure OK em um app para incluir ou tirar dos favoritos.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun LazyGridScope.section(
    title: String,
    entries: List<AppEntry>,
    firstCard: FocusRequester?,
    apps: InstalledApps,
    onOpen: (AppEntry) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
) {
    if (entries.isEmpty()) return
    item(key = "titulo-$title", span = { GridItemSpan(maxLineSpan) }) {
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
    itemsIndexed(entries, key = { _, app -> app.packageName }) { index, app ->
        AppCard(
            app = app,
            apps = apps,
            modifier = if (index == 0 && firstCard != null) Modifier.focusRequester(firstCard) else Modifier,
            onClick = { onOpen(app) },
            onLongClick = { onToggleFavorite(app) },
        )
    }
}

@Composable
private fun TopBar(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val time by produceState(DateFormat.getTimeFormat(context).format(Date())) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = DateFormat.getTimeFormat(context).format(Date())
        }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time, style = MaterialTheme.typography.displaySmall)
        Button(onClick = onOpenSettings) { Text("Ajustes") }
    }
}

@Composable
private fun AppCard(
    app: AppEntry,
    apps: InstalledApps,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val art by produceState<AppArt?>(apps.cachedArt(app), app) {
        if (value == null) value = withContext(Dispatchers.IO) { apps.loadArt(app) }
    }
    Card(onClick = onClick, onLongClick = onLongClick, modifier = modifier.aspectRatio(16f / 9f)) {
        Box(Modifier.fillMaxSize()) {
            art?.let {
                Image(
                    bitmap = it.image,
                    contentDescription = null,
                    contentScale = if (it.isBanner) ContentScale.Crop else ContentScale.Fit,
                    modifier = if (it.isBanner) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.align(Alignment.Center).padding(bottom = 20.dp).size(48.dp)
                    },
                )
            }
            Text(
                app.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color(0xB3000000))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
