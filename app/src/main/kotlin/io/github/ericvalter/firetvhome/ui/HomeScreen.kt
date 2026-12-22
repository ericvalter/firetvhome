package io.github.ericvalter.firetvhome.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.R
import io.github.ericvalter.firetvhome.apps.InstalledApps
import io.github.ericvalter.firetvhome.domain.AppEntry
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.abs

private val CARD_WIDTH = 288.dp
private val CARD_HEIGHT = 162.dp
private val CARD_SPACING = 46.dp
private val CARD_SHAPE = RoundedCornerShape(14.dp)
private const val CENTER_SCALE = 1.3f
private const val SIDE_SCALE = 0.86f

/** Com menos apps que isso, repetir a fileira mostraria o mesmo app duas vezes na tela. */
private const val MIN_TO_LOOP = 5
private const val LOOPS = 1_000

/** O carrossel rola sozinho até o centro; a rolagem automática do foco atrapalharia. */
@OptIn(ExperimentalFoundationApi::class)
private val noAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

@Composable
fun HomeScreen(
    entries: List<AppEntry>,
    selected: String?,
    apps: InstalledApps,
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

    Box(
        Modifier.fillMaxSize().drawBehind {
            val light = Brush.radialGradient(
                0f to lerp(accent, Color.Black, 0.25f).copy(alpha = 0.75f),
                0.5f to lerp(accent, Color.Black, 0.45f).copy(alpha = 0.35f),
                1f to Color.Transparent,
                center = Offset(size.width / 2, size.height * 0.5f),
                radius = size.width * 0.55f,
            )
            drawRect(light)
        },
    ) {
        TopBar(onOpenSettings, Modifier.align(Alignment.TopCenter))
        if (current == null) {
            EmptyHome(Modifier.align(Alignment.Center))
        } else {
            key(entries) {
                Carousel(entries, current, apps, onSelect, onOpen, Modifier.align(Alignment.Center))
            }
            Crossfade(
                targetState = current.label,
                animationSpec = tween(250),
                modifier = Modifier.align(Alignment.Center).offset(y = 160.dp),
                label = "nome do app",
            ) {
                // A folga evita cortar a sombra durante a transição.
                Text(it, Modifier.padding(16.dp), style = appNameStyle())
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Carousel(
    entries: List<AppEntry>,
    current: AppEntry,
    apps: InstalledApps,
    onSelect: (AppEntry) -> Unit,
    onOpen: (AppEntry) -> Unit,
    modifier: Modifier,
) {
    // A fileira dá a volta: antes do primeiro app vem o último.
    val loops = if (entries.size >= MIN_TO_LOOP) LOOPS else 1
    var position by remember { mutableIntStateOf(entries.size * (loops / 2) + entries.indexOf(current)) }
    val currentCard = remember { FocusRequester() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = position)
    LaunchedEffect(Unit) { currentCard.requestFocus() }
    // Com a margem lateral, o início da área visível é o centro da tela.
    LaunchedEffect(position) { list.animateScrollToItem(position) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Espaço para o primeiro e o último também chegarem ao centro.
        val side = (maxWidth - CARD_WIDTH) / 2
        CompositionLocalProvider(LocalBringIntoViewSpec provides noAutoScroll) {
            LazyRow(
                state = list,
                // Ao descer de Ajustes, volta para o app que estava no centro.
                modifier = Modifier.focusRestorer(currentCard),
                contentPadding = PaddingValues(horizontal = side, vertical = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
            ) {
                items(entries.size * loops) { index ->
                    val app = entries[index % entries.size]
                    val isCurrent = index == position
                    AppCard(
                        app = app,
                        apps = apps,
                        distance = { list.distanceFromCenter(index) },
                        onClick = { onOpen(app) },
                        modifier = Modifier
                            .zIndex(if (isCurrent) 1f else 0f)
                            .then(if (isCurrent) Modifier.focusRequester(currentCard) else Modifier)
                            .focusProperties {
                                // Nas pontas, o foco não escapa de lado para o botão Ajustes.
                                if (index == 0) left = FocusRequester.Cancel
                                if (index == entries.size * loops - 1) right = FocusRequester.Cancel
                            }
                            .onFocusChanged {
                                if (it.isFocused) {
                                    position = index
                                    onSelect(app)
                                }
                            },
                    )
                }
            }
        }
    }
}

/** Letra grande e com sombra, legível do sofá sobre qualquer cor de fundo. */
@Composable
private fun appNameStyle() = MaterialTheme.typography.displaySmall.copy(
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.5.sp,
    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 4f), blurRadius = 16f),
)

/** 0 no centro, 1 a partir de um cartão de distância. */
private fun LazyListState.distanceFromCenter(index: Int): Float {
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return 1f
    val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val step = item.size + layoutInfo.mainAxisItemSpacing
    return (abs(item.offset + item.size / 2f - center) / step).coerceIn(0f, 1f)
}

@Composable
private fun AppCard(
    app: AppEntry,
    apps: InstalledApps,
    distance: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val art by rememberArt(app, apps)
    val focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape = CARD_SHAPE)
    Card(
        onClick = onClick,
        shape = CardDefaults.shape(CARD_SHAPE),
        scale = CardDefaults.scale(focusedScale = 1f),
        border = CardDefaults.border(focusedBorder = focusedBorder),
        modifier = modifier
            .size(CARD_WIDTH, CARD_HEIGHT)
            .graphicsLayer {
                val scale = lerp(CENTER_SCALE, SIDE_SCALE, distance())
                scaleX = scale
                scaleY = scale
                shape = CARD_SHAPE
                shadowElevation = lerp(36.dp.toPx(), 8.dp.toPx(), distance())
                ambientShadowColor = Color.Black
                spotShadowColor = Color.Black
            }
            .semantics { contentDescription = app.label },
    ) {
        AppArtwork(
            art,
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = 0.55f * distance())
            },
        )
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
    val context = LocalContext.current
    fun now() = System.currentTimeMillis().let {
        DateFormat.getTimeFormat(context).format(Date(it)) to DateUtils.formatDateTime(
            context,
            it,
            DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR,
        )
    }
    val clock by produceState(now()) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = now()
        }
    }
    Row(
        // Margem para TVs que cortam as bordas da imagem.
        modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(clock.first, style = MaterialTheme.typography.headlineLarge)
            Text(clock.second, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.settings), contentDescription = "Ajustes")
        }
    }
}
