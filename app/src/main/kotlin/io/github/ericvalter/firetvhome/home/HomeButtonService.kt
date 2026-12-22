package io.github.ericvalter.firetvhome.home

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import io.github.ericvalter.firetvhome.MainActivity
import io.github.ericvalter.firetvhome.domain.HomeRedirect

/**
 * Parte frágil do projeto: depende do comportamento da tela inicial da Amazon.
 * Fica isolada aqui, e o launcher funciona como app comum sem ela.
 */
class HomeButtonService : AccessibilityService() {
    private lateinit var cover: HomeCover
    private var requestedAt = 0L

    /** O sistema conecta o serviço ao ligar a TV, então é aqui que o launcher inicia sozinho. */
    public override fun onServiceConnected() {
        cover = HomeCover(this)
        connected = this
        // O sistema também reconecta o serviço se fechar o app por falta de memória.
        // Aí o usuário pode estar vendo um filme, e nada deve abrir por cima.
        val justBooted = SystemClock.elapsedRealtime() < BOOT_MILLIS
        if (launcherInFront) return
        if (justBooted) openLauncher(resting = true) else if (justUpdated()) openLauncher()
    }

    /**
     * Atualizar fecha o app e deixa a tela da Amazon na frente. Apertar Home ali não
     * gera aviso nenhum, porque ela já está aberta, e o launcher pareceria quebrado.
     */
    private fun justUpdated(): Boolean {
        val age = System.currentTimeMillis() - packageManager.getPackageInfo(packageName, 0).lastUpdateTime
        return age in 0..UPDATE_MILLIS
    }

    override fun onDestroy() {
        if (connected === this) {
            cover.hide()
            connected = null
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val className = event.className?.toString()
        Log.i(TAG, "Janela da Amazon: $className")
        val now = SystemClock.elapsedRealtime()
        if (HomeRedirect.shouldRedirect(event.packageName?.toString(), className, now, pausedUntil)) openLauncher()
    }

    override fun onInterrupt() = Unit

    private fun openLauncher(resting: Boolean = false) {
        requestedAt = SystemClock.elapsedRealtime()
        cover.show()
        val withoutAnimation = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_RESTING, resting)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            withoutAnimation,
        )
    }

    private fun onLauncherShown() {
        cover.hide()
        if (requestedAt > 0) Log.i(TAG, "Launcher visível em ${SystemClock.elapsedRealtime() - requestedAt} ms")
        requestedAt = 0
    }

    companion object {
        private const val TAG = "HomeButtonService"
        private const val BOOT_MILLIS = 3 * 60_000L
        private const val UPDATE_MILLIS = 2 * 60_000L

        // O serviço e a tela rodam no mesmo processo.
        @Volatile
        private var pausedUntil = 0L

        // Ambos usados só na thread principal.
        private var connected: HomeButtonService? = null
        private var launcherInFront = false

        /** A tela do launcher avisa quando passa a ser vista e quando sai da frente. */
        fun launcherFocusChanged(inFront: Boolean) {
            launcherInFront = inFront
            if (inFront) connected?.onLauncherShown()
        }

        /** Deixa a tela da Amazon abrir uma vez, a pedido do usuário. */
        fun pause() {
            pausedUntil = SystemClock.elapsedRealtime() + HomeRedirect.PAUSE_MILLIS
        }
    }
}
