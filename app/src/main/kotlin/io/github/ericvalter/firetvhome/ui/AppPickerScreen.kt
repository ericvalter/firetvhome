package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppEntry

@Composable
fun AppPickerScreen(
    entries: List<AppEntry>,
    chosen: Set<String>,
    apps: InstalledApps,
    onToggle: (AppEntry) -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (entries.isNotEmpty()) first.requestFocus() }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
        Text("Escolher aplicativos", Modifier.padding(top = 27.dp), style = MaterialTheme.typography.displaySmall)
        Text(
            "Aperte OK para mostrar ou esconder. Um app incluído entra no fim da fila.",
            Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(vertical = 20.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(entries, key = { _, app -> app.packageName }) { index, app ->
                val art by rememberArt(app, apps)
                ListItem(
                    selected = false,
                    onClick = { onToggle(app) },
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    leadingContent = {
                        AppArtwork(art, Modifier.size(80.dp, 45.dp).clip(RoundedCornerShape(6.dp)))
                    },
                    headlineContent = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { Switch(checked = app.packageName in chosen, onCheckedChange = null) },
                )
            }
        }
    }
}
