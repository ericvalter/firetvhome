package io.github.ericvalter.firetvhome.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> Carousel(
    entries: List<T>,
    current: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onOpen: (T) -> Unit,
    modifier: Modifier = Modifier,
    artwork: @Composable (T, Modifier) -> Unit,
) {
    // A fileira dá a volta: antes do primeiro cartão vem o último.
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
                // Ao descer de Ajustes, volta para o cartão que estava no centro.
                modifier = Modifier.focusRestorer(currentCard),
                contentPadding = PaddingValues(horizontal = side, vertical = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
            ) {
                items(entries.size * loops) { index ->
                    val entry = entries[index % entries.size]
                    val isCurrent = index == position
                    CarouselCard(
                        label = label(entry),
                        distance = { list.distanceFromCenter(index) },
                        onClick = { onOpen(entry) },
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
                                    onSelect(entry)
                                }
                            },
                    ) { artwork(entry, it) }
                }
            }
        }
    }
}

/** Nome do cartão do centro, grande e com sombra: legível do sofá sobre qualquer fundo. */
@Composable
fun CarouselTitle(title: String, modifier: Modifier = Modifier) = Crossfade(
    targetState = title,
    animationSpec = tween(250),
    modifier = modifier.offset(y = 160.dp),
    label = "nome do cartão",
) {
    // A folga evita cortar a sombra durante a transição.
    Text(
        it,
        Modifier.padding(16.dp),
        overflow = TextOverflow.Visible,
        style = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            shadow = textShadow,
        ),
    )
}

/** Brilho da cor do cartão atrás dele. Com foto, fica mais leve. */
fun Modifier.glow(color: () -> Color, overPhoto: Boolean) = drawBehind {
    val strength = if (overPhoto) 0.35f else 1f
    val light = Brush.radialGradient(
        0f to lerp(color(), Color.Black, 0.25f).copy(alpha = 0.75f * strength),
        0.5f to lerp(color(), Color.Black, 0.45f).copy(alpha = 0.35f * strength),
        1f to Color.Transparent,
        center = Offset(size.width / 2, size.height * 0.5f),
        radius = size.width * 0.55f,
    )
    drawRect(light)
}

/** 0 no centro, 1 a partir de um cartão de distância. */
private fun LazyListState.distanceFromCenter(index: Int): Float {
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return 1f
    val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val step = item.size + layoutInfo.mainAxisItemSpacing
    return (abs(item.offset + item.size / 2f - center) / step).coerceIn(0f, 1f)
}

@Composable
private fun CarouselCard(
    label: String,
    distance: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier,
    artwork: @Composable (Modifier) -> Unit,
) {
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
            .semantics { contentDescription = label },
    ) {
        artwork(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = 0.55f * distance())
            },
        )
    }
}
