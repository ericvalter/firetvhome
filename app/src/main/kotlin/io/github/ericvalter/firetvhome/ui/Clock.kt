package io.github.ericvalter.firetvhome.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import java.util.Date

/** Sombra que mantém o texto legível sobre fotos e cores claras. */
val textShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 4f), blurRadius = 16f)

@Composable
fun Clock(large: Boolean, modifier: Modifier = Modifier) {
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
    val type = MaterialTheme.typography
    // O pequeno fica sobre a foto já escurecida e dispensa a sombra.
    val shadow = textShadow.takeIf { large }
    val time: TextStyle = if (large) type.displayLarge.copy(fontSize = 76.sp, lineHeight = 80.sp) else type.headlineLarge
    val date: TextStyle = if (large) type.headlineSmall else type.bodyLarge
    Column(modifier) {
        Text(clock.first, overflow = TextOverflow.Visible, style = time.copy(shadow = shadow))
        Text(
            clock.second,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            overflow = TextOverflow.Visible,
            style = date.copy(shadow = shadow),
        )
    }
}
