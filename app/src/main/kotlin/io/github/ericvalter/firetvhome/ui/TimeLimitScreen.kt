package io.github.ericvalter.firetvhome.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.domain.DAY_MINUTES
import io.github.ericvalter.firetvhome.domain.DayRule
import io.github.ericvalter.firetvhome.domain.LimitRules
import io.github.ericvalter.firetvhome.domain.Remaining
import io.github.ericvalter.firetvhome.domain.Usage
import io.github.ericvalter.firetvhome.limit.LimitStore
import io.github.ericvalter.firetvhome.remote.RemoteControl
import kotlinx.coroutines.delay

private enum class Page { ASK_PIN, NEW_PIN, REPEAT_PIN, RULES, ALLOW, PHONE }

private const val STEP_MINUTES = 15
private const val HOUR_STEP_MINUTES = 30

/** Nulo, sem limite, fica depois do maior tempo. */
private val limits: List<Int?> = (STEP_MINUTES..12 * 60 step STEP_MINUTES).toList() + null

/** Só abre com a senha. Sem senha ainda, começa criando uma. */
@Composable
fun TimeLimitScreen(
    store: LimitStore,
    remote: RemoteControl,
    onSwitch: (Boolean) -> Unit,
    onRemote: (Boolean) -> Unit,
    onEditing: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    var page by remember { mutableStateOf(if (store.hasPin) Page.ASK_PIN else Page.NEW_PIN) }
    var firstPin by remember { mutableStateOf("") }
    // Trocar a senha volta às regras; antes de entrar, Voltar sai.
    var entered by remember { mutableStateOf(false) }
    fun back() = if (entered && page != Page.RULES) page = Page.RULES else onExit()
    BackHandler(onBack = ::back)
    if (entered) {
        DisposableEffect(Unit) {
            onEditing(true)
            onDispose { onEditing(false) }
        }
    }

    when (page) {
        Page.ASK_PIN -> PinPad(
            "Senha do limite de tempo",
            onComplete = { pin ->
                store.checkPin(pin).also {
                    if (it == null) {
                        entered = true
                        page = Page.RULES
                    }
                }
            },
            onBack = ::back,
        )
        Page.NEW_PIN -> PinPad(
            "Crie uma senha de 4 números",
            onComplete = {
                firstPin = it
                page = Page.REPEAT_PIN
                null
            },
            onBack = ::back,
        )
        Page.REPEAT_PIN -> PinPad(
            "Repita a senha",
            onComplete = {
                if (it == firstPin) {
                    store.setPin(it)
                    entered = true
                    page = Page.RULES
                    null
                } else {
                    "As senhas não são iguais. Tente de novo ou volte."
                }
            },
            onBack = { page = Page.NEW_PIN },
        )
        Page.ALLOW -> AllowTime("Dar quanto tempo a mais hoje?") {
            store.allow(it)
            page = Page.RULES
        }
        Page.PHONE -> PhonePage(
            url = remember { remote.url },
            onDone = ::back,
            onTurnOff = {
                onRemote(false)
                page = Page.RULES
            },
        )
        Page.RULES -> Rules(
            store,
            onSwitch,
            onAllow = { page = Page.ALLOW },
            onNewPin = { page = Page.NEW_PIN },
            onPhone = {
                onRemote(true)
                page = Page.PHONE
            },
        )
    }
}

@Composable
private fun Rules(
    store: LimitStore,
    onSwitch: (Boolean) -> Unit,
    onAllow: () -> Unit,
    onNewPin: () -> Unit,
    onPhone: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    var enabled by remember { mutableStateOf(store.enabled) }
    var protect by remember { mutableStateOf(store.protectSettings) }
    var rules by remember { mutableStateOf(store.rules) }
    var changes by remember { mutableIntStateOf(0) }
    fun save(updated: LimitRules) {
        rules = updated
        store.rules = updated
    }
    val today by produceState(store.usage to store.remaining, rules, changes) {
        while (true) {
            value = store.usage to store.remaining
            // O celular pode ter mudado as regras com esta tela aberta.
            rules = store.rules
            enabled = store.enabled
            delay(5_000)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 48.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Limite de tempo", style = MaterialTheme.typography.displaySmall)
        Text(todayText(today.first, today.second), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Toggle("Limitar o tempo de TV", "Vale para todos os aplicativos e jogos.", enabled, Modifier.focusRequester(first)) {
            enabled = !enabled
            onSwitch(enabled)
        }
        DayRules("Segunda a sexta", rules.weekdays) { save(rules.copy(weekdays = it(rules.weekdays))) }
        DayRules("Sábado e domingo", rules.weekend) { save(rules.copy(weekend = it(rules.weekend))) }
        Text("Celular", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)
        ListItem(
            selected = false,
            onClick = onPhone,
            headlineContent = { Text("Controlar pelo celular") },
            supportingContent = { Text("Mostra um código para abrir o controle no Wi-Fi de casa.") },
            trailingContent = { Text(if (store.remoteOn) "Ligado" else "Desligado") },
        )
        Text("Segurança", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)
        Toggle(
            "Pedir senha nas configurações do Fire TV",
            "Evita que desinstalem ou parem o limite por lá.",
            protect,
        ) {
            protect = !protect
            store.protectSettings = protect
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = onAllow) { Text("Dar mais tempo hoje") }
            Button(
                onClick = {
                    store.resetToday()
                    changes++
                },
            ) { Text("Zerar o uso de hoje") }
            Button(onClick = onNewPin) { Text("Trocar a senha") }
        }
    }
}

/** [change] recebe a mudança, e não o resultado: segurar o botão manda várias antes de a tela se redesenhar. */
@Composable
private fun DayRules(title: String, rule: DayRule, change: ((DayRule) -> DayRule) -> Unit) {
    Text(title, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)
    Choice("Tempo por dia", rule.limitMinutes?.let(::duration) ?: "Sem limite") { step ->
        change { it.copy(limitMinutes = limits[(limits.indexOf(it.limitMinutes).coerceAtLeast(0) + step).mod(limits.size)]) }
    }
    Choice("Pode ligar a partir de", hour(rule.fromMinute)) { step ->
        change { it.copy(fromMinute = (it.fromMinute + step * HOUR_STEP_MINUTES).mod(it.untilMinute)) }
    }
    Choice("Até", if (rule.untilMinute == DAY_MINUTES) "Meia-noite" else hour(rule.untilMinute)) { step ->
        change {
            val offset = it.untilMinute - it.fromMinute + (step - 1) * HOUR_STEP_MINUTES
            it.copy(untilMinute = it.fromMinute + HOUR_STEP_MINUTES + offset.mod(DAY_MINUTES - it.fromMinute))
        }
    }
}

/** Muda com esquerda e direita; OK também avança. */
@Composable
private fun Choice(label: String, value: String, onStep: (Int) -> Unit) {
    ListItem(
        selected = false,
        onClick = { onStep(1) },
        modifier = Modifier.onPreviewKeyEvent {
            val step = when (it.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onStep(step)
            true
        },
        headlineContent = { Text(label) },
        trailingContent = { Text("‹  $value  ›", style = MaterialTheme.typography.titleMedium) },
    )
}

@Composable
private fun Toggle(label: String, detail: String, checked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    ListItem(
        selected = false,
        onClick = onClick,
        modifier = modifier,
        headlineContent = { Text(label) },
        supportingContent = { Text(detail) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    )
}

private fun todayText(usage: Usage, remaining: Remaining): String {
    val used = "Hoje: ${duration((usage.usedSeconds / 60).toInt())} de uso"
    val left = remaining.seconds ?: return "$used, sem limite."
    return "$used, ${duration(((left + 59) / 60).toInt())} até bloquear."
}

internal fun duration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

private fun hour(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
