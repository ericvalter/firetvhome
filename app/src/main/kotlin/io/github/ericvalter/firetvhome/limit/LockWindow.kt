package io.github.ericvalter.firetvhome.limit

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.ericvalter.firetvhome.domain.BlockReason
import io.github.ericvalter.firetvhome.domain.LimitRules
import io.github.ericvalter.firetvhome.ui.LauncherTheme
import io.github.ericvalter.firetvhome.ui.LockScreen
import io.github.ericvalter.firetvhome.ui.TimeWarning

sealed interface Lock {
    data class Time(val reason: BlockReason?, val rules: LimitRules) : Lock
    data object Settings : Lock

    /** Pedido pelo celular. A senha tira o bloqueio e as regras do dia continuam. */
    data object Now : Lock
}

/** Tela inteira por cima de qualquer app. Recebe o controle, então nada embaixo é acionado. */
class LockWindow(private val service: AccessibilityService) {
    private var window: OverlayWindow? = null

    var shown by mutableStateOf<Lock?>(null)
        private set
    val isShown: Boolean get() = window != null

    fun show(lock: Lock, store: LimitStore, onAllow: (Int?) -> Unit, onCancel: (() -> Unit)? = null) {
        // Um motivo novo troca a tela; o mesmo não pode apagar a senha pela metade.
        if (shown == lock) return
        hide()
        shown = lock
        val params = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.MATCH_PARENT,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        window = OverlayWindow(service, params) {
            LauncherTheme { LockScreen(lock, store::checkPin, onAllow, onCancel) }
        }
    }

    fun hide() {
        window?.close()
        window = null
        shown = null
    }
}

/** Faixa pequena, que não recebe o controle nem interrompe o vídeo. */
class WarningWindow(private val service: AccessibilityService) {
    private val handler = Handler(Looper.getMainLooper())
    private val hideLater = Runnable { hide() }
    private var window: OverlayWindow? = null

    fun show(minutes: Int) {
        hide()
        val params = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL }
        window = OverlayWindow(service, params) { TimeWarning(minutes) }
        handler.postDelayed(hideLater, SHOW_MILLIS)
    }

    fun hide() {
        handler.removeCallbacks(hideLater)
        window?.close()
        window = null
    }

    private companion object {
        const val SHOW_MILLIS = 12_000L
    }
}

/** O Compose espera uma Activity; fora dela, esta classe faz o papel de dona do ciclo de vida. */
private class OverlayWindow(
    service: AccessibilityService,
    params: LayoutParams,
    content: @Composable () -> Unit,
) : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val windows = service.getSystemService(WindowManager::class.java)
    private val view: View

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        view = ComposeView(service).apply {
            setViewTreeLifecycleOwner(this@OverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindow)
            setContent(content)
        }
        windows.addView(view, params)
    }

    fun close() {
        registry.currentState = Lifecycle.State.DESTROYED
        windows.removeViewImmediate(view)
    }
}
