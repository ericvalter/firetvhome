package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.ericvalter.firetvhome.domain.Pin

/** Teclado de senha para o controle remoto. [onComplete] devolve o erro a mostrar, ou nulo se aceitou. */
@Composable
fun PinPad(title: String, onComplete: (String) -> String?, onBack: () -> Unit) {
    val center = remember { FocusRequester() }
    LaunchedEffect(title) { center.requestFocus() }
    var typed by remember(title) { mutableStateOf("") }
    var error by remember(title) { mutableStateOf<String?>(null) }

    fun type(digit: String) {
        error = null
        typed += digit
        if (typed.length == Pin.LENGTH) {
            error = onComplete(typed)
            typed = ""
        }
    }

    Column(
        Modifier.fillMaxSize().padding(27.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(Pin.LENGTH) { index ->
                val color = MaterialTheme.colorScheme.primary
                val dot = Modifier.size(18.dp).border(2.dp, color, CircleShape)
                Box(if (index < typed.length) dot.background(color, CircleShape) else dot)
            }
        }
        // O espaço fica reservado para o teclado não pular.
        Text(error ?: " ", color = MaterialTheme.colorScheme.primary)
        listOf("123", "456", "789").forEach { digits ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                digits.forEach { digit ->
                    PadKey("$digit", if (digit == '5') Modifier.focusRequester(center) else Modifier) { type("$digit") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PadKey("Voltar", onClick = onBack)
            PadKey("0") { type("0") }
            PadKey("Apagar") { typed = typed.dropLast(1) }
        }
    }
}

@Composable
private fun PadKey(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.width(112.dp)) {
        Text(text, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1)
    }
}
