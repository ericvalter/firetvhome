package io.github.ericvalter.firetvhome.home

import android.accessibilityservice.AccessibilityService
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
    /** O sistema conecta o serviço ao ligar a TV, então é aqui que o launcher inicia sozinho. */
    override fun onServiceConnected() = openLauncher()

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val className = event.className?.toString()
        Log.i(TAG, "Janela da Amazon: $className")
        val now = SystemClock.elapsedRealtime()
        if (HomeRedirect.shouldRedirect(event.packageName?.toString(), className, now, pausedUntil)) openLauncher()
    }

    override fun onInterrupt() = Unit

    private fun openLauncher() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    companion object {
        private const val TAG = "HomeButtonService"

        // O serviço e a tela rodam no mesmo processo.
        @Volatile
        private var pausedUntil = 0L

        /** Deixa a tela da Amazon abrir uma vez, a pedido do usuário. */
        fun pause() {
            pausedUntil = SystemClock.elapsedRealtime() + HomeRedirect.PAUSE_MILLIS
        }
    }
}
