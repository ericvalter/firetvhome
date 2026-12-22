package io.github.ericvalter.firetvhome.games

import android.content.Context
import androidx.core.content.edit

/** Guarda se o PlayStation usa a imagem melhorada. */
class PictureChoice(context: Context) {
    private val prefs = context.getSharedPreferences("jogos", Context.MODE_PRIVATE)

    var enhanced: Boolean
        get() = prefs.getBoolean(KEY, true)
        set(value) = prefs.edit { putBoolean(KEY, value) }

    private companion object {
        const val KEY = "imagem_melhorada"
    }
}
