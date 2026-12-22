package io.github.ericvalter.firetvhome.home

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import io.github.ericvalter.firetvhome.R

/** Cobre a tela da Amazon com o nosso fundo enquanto o launcher não aparece. */
class HomeCover(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val hideLater = Runnable { hide() }
    private var view: View? = null

    fun show() {
        handler.removeCallbacks(hideLater)
        // Nunca deixa a TV coberta se o launcher não abrir.
        handler.postDelayed(hideLater, LIMIT_MILLIS)
        if (view != null) return

        val cover = View(service).apply { setBackgroundResource(R.drawable.background) }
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
        const val LIMIT_MILLIS = 1_500L
    }
}
