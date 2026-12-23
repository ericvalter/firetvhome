package io.github.ericvalter.firetvhome.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.domain.BlockReason
import io.github.ericvalter.firetvhome.limit.Lock

private val mediaKeys = setOf(
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    KeyEvent.KEYCODE_MEDIA_PLAY,
    KeyEvent.KEYCODE_MEDIA_PAUSE,
    KeyEvent.KEYCODE_MEDIA_STOP,
    KeyEvent.KEYCODE_MEDIA_NEXT,
    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
    KeyEvent.KEYCODE_MEDIA_REWIND,
    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
    KeyEvent.KEYCODE_HEADSETHOOK,
)

private enum class Step { MESSAGE, PIN, TIME }

@Composable
fun LockScreen(lock: Lock, checkPin: (String) -> String?, onAllow: (Int?) -> Unit, onCancel: (() -> Unit)?) {
    var step by remember { mutableStateOf(if (lock == Lock.Settings) Step.PIN else Step.MESSAGE) }
    fun back() = if (onCancel != null) onCancel() else step = Step.MESSAGE

    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            val key = it.nativeKeyEvent
            when {
                key.keyCode == KeyEvent.KEYCODE_BACK -> {
                    if (key.action == KeyEvent.ACTION_UP) back()
                    true
                }
                // Play e pausa voltariam a tocar o que ficou por baixo.
                else -> key.keyCode in mediaKeys
            }
        },
    ) {
        when (step) {
            Step.MESSAGE -> Message(lock) { step = Step.PIN }
            Step.PIN -> PinPad(
                title = if (lock == Lock.Settings) "Senha para abrir as configurações" else "Senha para liberar a TV",
                onComplete = { pin ->
                    checkPin(pin).also { error ->
                        if (error == null) if (lock is Lock.Time) step = Step.TIME else onAllow(null)
                    }
                },
                onBack = ::back,
            )
            Step.TIME -> AllowTime("Liberar por quanto tempo?", onAllow)
        }
    }
}

@Composable
private fun Message(lock: Lock, onUnlock: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Clock(large = false, modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp))
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val (title, detail) = when {
            lock == Lock.Now -> "Pausa na TV" to "A TV foi bloqueada pelo celular."
            (lock as? Lock.Time)?.reason == BlockReason.OUT_OF_HOURS -> "Agora não é hora de TV" to "A TV volta no horário combinado."
            else -> "O tempo de TV de hoje acabou" to "Amanhã tem mais."
        }
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            detail,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onUnlock, modifier = Modifier.padding(top = 20.dp).focusRequester(first)) {
            Text("Liberar com senha")
        }
    }
}

/** Nulo libera até o fim do dia. */
@Composable
fun AllowTime(title: String, onAllow: (Int?) -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(15 to "15 minutos", 30 to "30 minutos", 60 to "1 hora", null to "O resto do dia").forEach { (minutes, label) ->
                Button(
                    onClick = { onAllow(minutes) },
                    modifier = if (minutes == 15) Modifier.focusRequester(first) else Modifier,
                ) { Text(label) }
            }
        }
    }
}

@Composable
fun TimeWarning(minutes: Int) {
    Text(
        if (minutes == 1) "Falta 1 minuto de TV" else "Faltam $minutes minutos de TV",
        Modifier
            .padding(top = 27.dp)
            .background(Color(0xE6101418), RoundedCornerShape(50))
            .padding(horizontal = 28.dp, vertical = 14.dp),
        color = Color(0xFFF2F4F6),
        fontSize = 22.sp,
    )
}
