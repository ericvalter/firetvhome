package io.github.ericvalter.firetvhome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

@Composable
fun SettingsScreen(
    version: String,
    packageName: String,
    homeAllowed: Boolean,
    homeOn: Boolean,
    onPickApps: () -> Unit,
    onToggleHome: () -> Unit,
    onOpenFireTvSettings: () -> Unit,
    onOpenAmazonHome: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }

    Column(
        Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.displaySmall)
        Button(onClick = onPickApps, modifier = Modifier.focusRequester(first)) { Text("Escolher aplicativos") }
        Button(onClick = onOpenFireTvSettings) { Text("Configurações do Fire TV") }
        Button(onClick = onOpenAmazonHome) { Text("Abrir a tela da Amazon") }

        Text("Botão Home", style = MaterialTheme.typography.titleLarge)
        if (homeAllowed) {
            Button(onClick = onToggleHome) {
                Text(if (homeOn) "Não usar o botão Home" else "Usar o botão Home")
            }
            Text(
                if (homeOn) {
                    "O botão Home e a TV ao ligar abrem esta tela."
                } else {
                    "O botão Home abre a tela da Amazon."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Falta uma permissão, dada uma única vez pelo computador:\n" +
                    "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text("Versão $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
