package io.github.ericvalter.firetvhome.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.domain.Game
import io.github.ericvalter.firetvhome.domain.GameSystem
import io.github.ericvalter.firetvhome.domain.SystemCatalog
import io.github.ericvalter.firetvhome.photos.Photo

private fun gameCount(count: Int) = if (count == 1) "1 jogo" else "$count jogos"

/** Os consoles que têm jogos, no mesmo carrossel da tela inicial. */
@Composable
fun GamesScreen(
    games: Map<GameSystem, List<Game>>,
    selected: GameSystem?,
    photo: Photo?,
    storageAllowed: Boolean,
    retroArchInstalled: Boolean,
    onAllowStorage: () -> Unit,
    onSelect: (GameSystem) -> Unit,
    onOpen: (GameSystem) -> Unit,
) {
    val systems = games.keys.toList()
    val current = selected?.takeIf { it in games } ?: systems.firstOrNull()
    val accent by animateColorAsState(Color(current?.color ?: 0xFF17324D.toInt()), tween(600), label = "cor do console")

    if (photo != null) PhotoBackdrop(photo, resting = false)
    Box(Modifier.fillMaxSize().glow({ accent }, overPhoto = photo != null)) {
        Text(
            "Jogos",
            Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
            style = MaterialTheme.typography.displaySmall,
        )
        if (current == null) {
            NoGames(storageAllowed, retroArchInstalled, onAllowStorage, Modifier.align(Alignment.Center))
        } else {
            key(systems) {
                Carousel(
                    systems,
                    current,
                    label = { it.name },
                    onSelect = onSelect,
                    onOpen = onOpen,
                    modifier = Modifier.align(Alignment.Center),
                ) { system, modifier -> SystemArtwork(system, modifier) }
            }
            CarouselTitle(current.name, Modifier.align(Alignment.Center))
            Text(
                if (retroArchInstalled) gameCount(games.getValue(current).size) else "Falta instalar o RetroArch na TV",
                Modifier.align(Alignment.Center).offset(y = 200.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleLarge.copy(shadow = textShadow),
            )
        }
    }
}

private fun shades(system: GameSystem) = Brush.linearGradient(
    listOf(Color(system.color), lerp(Color(system.color), Color.Black, 0.6f)),
)

@Composable
private fun SystemArtwork(system: GameSystem, modifier: Modifier) =
    Box(modifier.background(shades(system)), contentAlignment = Alignment.Center) {
        Text(
            system.shortName,
            // Dentro de um Card, a cor padrão do texto é outra.
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 54.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                shadow = textShadow,
            ),
        )
    }

@Composable
private fun NoGames(
    storageAllowed: Boolean,
    retroArchInstalled: Boolean,
    onAllowStorage: () -> Unit,
    modifier: Modifier,
) {
    val allow = remember { FocusRequester() }
    LaunchedEffect(storageAllowed) { if (!storageAllowed) allow.requestFocus() }
    Column(
        modifier.widthIn(max = 640.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Nenhum jogo encontrado", style = MaterialTheme.typography.headlineSmall)
        val folders = SystemCatalog.systems.joinToString(", ") { it.folders.first() }
        Text(
            when {
                !storageAllowed -> "O app precisa de permissão para ler os jogos guardados na TV."
                else -> "Coloque os jogos na pasta ROMs da TV ou de um pendrive, com uma pasta por console: $folders."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!storageAllowed) Button(onAllowStorage, Modifier.focusRequester(allow)) { Text("Permitir acesso") }
        if (!retroArchInstalled) {
            Text("Também falta instalar o RetroArch na TV.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun GameListScreen(system: GameSystem, games: List<Game>, photo: Photo?, onOpen: (Game) -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (games.isNotEmpty()) first.requestFocus() }
    val shape = RoundedCornerShape(12.dp)

    if (photo != null) PhotoBackdrop(photo, resting = false)
    Column(Modifier.fillMaxSize().glow({ Color(system.color) }, overPhoto = photo != null)) {
        Text(
            system.name,
            Modifier.padding(start = 48.dp, top = 27.dp),
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            gameCount(games.size),
            Modifier.padding(start = 48.dp, top = 2.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            // A folga dá espaço para o cartão com foco crescer.
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexed(games, key = { _, game -> game.path }) { index, game ->
                Card(
                    onClick = { onOpen(game) },
                    shape = CardDefaults.shape(shape),
                    scale = CardDefaults.scale(focusedScale = 1.06f),
                    border = CardDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape = shape),
                    ),
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(96.dp).background(shades(system)).padding(14.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Text(
                            game.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge.copy(shadow = textShadow),
                        )
                    }
                }
            }
        }
    }
}
