package io.github.ericvalter.firetvhome.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

const val PHOTO_MILLIS = 20_000L

/**
 * A foto da vez, em ordem sorteada. Só troca com a TV parada nesta tela: carregar
 * outra enquanto os apps deslizam faria a animação engasgar.
 */
@Composable
fun rememberSlideshow(library: PhotoLibrary, files: List<File>, resting: Boolean): State<Photo?> {
    val isResting by rememberUpdatedState(resting)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState<Photo?>(null, files) {
        if (files.isEmpty()) {
            value = null
            return@produceState
        }
        val order = files.shuffled()
        var position = 0
        suspend fun next(): Photo? {
            // No máximo uma volta, para pular arquivos estragados.
            repeat(order.size) {
                val file = order[position++ % order.size]
                withContext(Dispatchers.IO) { library.load(file) }?.let { return it }
            }
            return null
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (value == null) value = next()
            while (order.size > 1) {
                delay(PHOTO_MILLIS)
                if (isResting) next()?.let { value = it }
            }
        }
    }
}
