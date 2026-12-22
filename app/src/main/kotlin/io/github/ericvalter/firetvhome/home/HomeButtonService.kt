package io.github.ericvalter.firetvhome.home

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.ViewConfiguration
import android.view.Window
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.edit
import io.github.ericvalter.firetvhome.MainActivity
import io.github.ericvalter.firetvhome.domain.HomeRedirect

/**
 * Parte frágil do projeto: depende do comportamento da tela inicial da Amazon.
 * Fica isolada aqui, e o launcher funciona como app comum sem ela.
 */
class HomeButtonService : AccessibilityService() {
    private lateinit var cover: HomeCover
    private var requestedAt = 0L
    private var holdingHome = false
    private var leaving = false
    private val handler = Handler(Looper.getMainLooper())
    private val openIfNeeded = Runnable { if (!launcherVisible) openLauncher() }
    private val prefs by lazy { getSharedPreferences("botao_home", MODE_PRIVATE) }

    /** Descoberto na prática, na primeira vez que o Home é apertado com o launcher na frente. */
    private var receivesHome: Boolean
        get() = prefs.getBoolean("recebe_home", false)
        set(value) = prefs.edit { putBoolean("recebe_home", value) }

    /** O sistema conecta o serviço ao ligar a TV, então é aqui que o launcher inicia sozinho. */
    public override fun onServiceConnected() {
        cover = HomeCover(this)
        connected = this
        updateKeyFilter()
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
            handler.removeCallbacks(openIfNeeded)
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

    /**
     * Fora do launcher, só vale a pena se a TV entregar a tecla Home. Sem isso, as teclas
     * dos outros apps e dos jogos passariam por aqui à toa.
     */
    private fun updateKeyFilter() {
        val on = launcherInFront || receivesHome
        val info = serviceInfo ?: return
        val flags = if (on) info.flags or FLAG_REQUEST_FILTER_KEY_EVENTS else info.flags and FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
        if (flags == info.flags) return
        info.flags = flags
        serviceInfo = info
    }

    /**
     * Com o launcher na frente, segura a tecla Home antes que a tela da Amazon abra.
     * Nos outros apps só observa, para que segurar Home continue abrindo o painel rápido.
     * Nem todo Fire OS entrega esta tecla; sem ela, valem as outras coberturas.
     */
    public override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_UP) {
            if (!holdingHome) onHomeInOtherApp(event)
            return holdingHome.also { holdingHome = false }
        }
        if (event.repeatCount > 0) return holdingHome
        holdingHome = launcherInFront
        Log.i(TAG, "Tecla Home recebida, launcher na frente: $launcherInFront")
        if (!receivesHome) receivesHome = true
        // Volta dos ajustes ou dos jogos para a tela inicial, sem sair do launcher.
        if (holdingHome) startLauncher()
        return holdingHome
    }

    /** Cobre antes de a tela da Amazon abrir, em vez de esperar o aviso de que ela abriu. */
    private fun onHomeInOtherApp(event: KeyEvent) {
        val held = event.eventTime - event.downTime
        if (launcherInFront || held >= ViewConfiguration.getLongPressTimeout()) return
        if (SystemClock.elapsedRealtime() < pausedUntil) return
        cover.show(limitMillis = LEFT_MILLIS)
        // O aviso não vem se a tela da Amazon já era a da frente.
        handler.postDelayed(openIfNeeded, OPEN_MILLIS)
    }

    private fun openLauncher(resting: Boolean = false) {
        handler.removeCallbacks(openIfNeeded)
        requestedAt = SystemClock.elapsedRealtime()
        cover.show()
        startLauncher(resting)
    }

    private fun startLauncher(resting: Boolean = false) {
        val withoutAnimation = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_RESTING, resting)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            withoutAnimation,
        )
    }

    private fun onLauncherDrawn() {
        cover.hide()
        if (requestedAt > 0) Log.i(TAG, "Launcher visível em ${SystemClock.elapsedRealtime() - requestedAt} ms")
        requestedAt = 0
    }

    /** Congela a imagem do launcher por cima de tudo até ele voltar. */
    private fun coverWith(window: Window) {
        leaving = true
        val view = window.decorView
        if (view.width == 0 || view.height == 0) return cover.show(limitMillis = LEFT_MILLIS)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(window, image, { result ->
                // O launcher pode já ter voltado. O foco não serve de teste: ele some depois da cópia.
                if (connected === this && leaving) {
                    cover.show(image.takeIf { result == PixelCopy.SUCCESS }, LEFT_MILLIS)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: IllegalArgumentException) {
            // A janela já não tem imagem para copiar.
            cover.show(limitMillis = LEFT_MILLIS)
        }
    }

    companion object {
        private const val TAG = "HomeButtonService"
        private const val BOOT_MILLIS = 3 * 60_000L
        private const val UPDATE_MILLIS = 2 * 60_000L

        // Outro app também pode ter aberto, por um botão do controle: não o esconde por muito tempo.
        private const val LEFT_MILLIS = 1_500L
        private const val OPEN_MILLIS = 700L

        /** Entre a tela ficar pronta e o sistema mostrá-la passam alguns quadros. */
        private const val SETTLE_MILLIS = 100L
        private const val DRAW_LIMIT_MILLIS = 1_000L

        // O serviço e a tela rodam no mesmo processo.
        @Volatile
        private var pausedUntil = 0L

        // Ambos usados só na thread principal.
        private var connected: HomeButtonService? = null
        private var launcherInFront = false
        private var launcherVisible = false
        private var appearances = 0

        /** A tela do launcher avisa quando passa a receber o controle e quando deixa de receber. */
        fun launcherFocusChanged(inFront: Boolean) {
            launcherInFront = inFront
            connected?.updateKeyFilter()
        }

        /**
         * O launcher voltou, mas ainda não foi desenhado: tirar a cobertura agora mostraria
         * a tela da Amazon por alguns quadros. Espera o primeiro desenho.
         */
        fun launcherResumed(window: Window) {
            launcherVisible = true
            connected?.leaving = false
            val view = window.decorView
            val appearance = ++appearances
            // Um aviso atrasado não pode tirar a cobertura de uma saída mais nova.
            val drawn = Runnable { if (launcherVisible && appearance == appearances) connected?.onLauncherDrawn() }
            view.post {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    view.viewTreeObserver.registerFrameCommitCallback { view.postDelayed(drawn, SETTLE_MILLIS) }
                    view.invalidate()
                }
                // O Android 9 não avisa, e o aviso pode falhar.
                view.postDelayed(drawn, DRAW_LIMIT_MILLIS)
            }
        }

        fun launcherPaused() {
            launcherVisible = false
            appearances++
        }

        /**
         * O launcher saiu da frente sem ter aberto nada: quase sempre foi o botão Home.
         * A tela da Amazon só avisa depois de aparecer, então a cobertura vem antes dela.
         */
        fun launcherLeft(window: Window) {
            connected?.coverWith(window)
        }

        /** Deixa a tela da Amazon abrir uma vez, a pedido do usuário. */
        fun pause() {
            pausedUntil = SystemClock.elapsedRealtime() + HomeRedirect.PAUSE_MILLIS
        }
    }
}
