package io.github.ericvalter.firetvhome.home

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import io.github.ericvalter.firetvhome.R
import io.github.ericvalter.firetvhome.limit.TimeLimitService

/** Cobre a tela da Amazon com o nosso fundo, ou uma imagem, enquanto o launcher não aparece. */
class HomeCover(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val hideLater = Runnable { hide() }
    private var view: View? = null

    /** Se já houver cobertura, ela continua a mesma e só ganha mais tempo. */
    fun show(image: Bitmap? = null, limitMillis: Long = LIMIT_MILLIS) {
        // O bloqueio do limite de tempo já cobre a tela da Amazon e precisa continuar visível.
        if (TimeLimitService.isLocking) return
        handler.removeCallbacks(hideLater)
        // Nunca deixa a TV coberta se o launcher não abrir.
        handler.postDelayed(hideLater, limitMillis)
        if (view != null) return

        val cover = View(service).apply {
            if (image == null) setBackgroundResource(R.drawable.background) else background = BitmapDrawable(resources, image)
        }
        val params = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.MATCH_PARENT,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        windows.addView(cover, params)
        view = cover
    }

    fun hide() {
        handler.removeCallbacks(hideLater)
        view?.let(windows::removeViewImmediate)
        view = null
    }

    private companion object {
        // Depois de um jogo pesado, o Android pode ter fechado o launcher, e ele abre do zero.
        const val LIMIT_MILLIS = 5_000L
    }
}
