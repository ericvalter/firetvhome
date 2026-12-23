package io.github.ericvalter.firetvhome.ui

import android.graphics.Bitmap
import android.graphics.Color.BLACK
import android.graphics.Color.WHITE
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** QR code que abre o controle do limite no celular. [url] nulo é TV sem rede ou com a porta ocupada. */
@Composable
fun PhonePage(url: String?, onDone: () -> Unit, onTurnOff: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }

    Row(
        Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (url != null) {
            Image(
                remember(url) { qrCode(url).asImageBitmap() },
                contentDescription = "Código para o celular",
                modifier = Modifier.size(300.dp).clip(RoundedCornerShape(16.dp)),
                filterQuality = FilterQuality.None,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Controlar pelo celular", style = MaterialTheme.typography.displaySmall)
            Text(
                if (url == null) {
                    "Não foi possível abrir o controle. Veja se a TV está conectada ao Wi-Fi de casa e abra esta tela de novo."
                } else {
                    "1. Conecte o celular ao mesmo Wi-Fi da TV.\n" +
                        "2. Aponte a câmera para o código e abra a página.\n" +
                        "3. Digite a senha do limite de tempo.\n" +
                        "4. No menu do navegador, escolha Adicionar à tela inicial."
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "Desligar desconecta todos os celulares e troca o código.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(onClick = onDone, modifier = Modifier.focusRequester(first)) { Text("Pronto") }
                Button(onClick = onTurnOff) { Text("Desligar o controle pelo celular") }
            }
        }
    }
}

/** Um ponto por módulo; a tela amplia sem borrar. */
private fun qrCode(text: String): Bitmap {
    val code = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    val pixels = IntArray(code.width * code.height) { if (code[it % code.width, it / code.width]) BLACK else WHITE }
    return Bitmap.createBitmap(pixels, code.width, code.height, Bitmap.Config.ARGB_8888)
}
