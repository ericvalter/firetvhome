package io.github.ericvalter.firetvhome.apps

import android.content.Context
import androidx.core.content.edit

class Favorites(context: Context) {
    private val prefs = context.getSharedPreferences("favoritos", Context.MODE_PRIVATE)

    fun all(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().toSet()

    fun toggle(packageName: String) {
        val current = all()
        prefs.edit { putStringSet(KEY, if (packageName in current) current - packageName else current + packageName) }
    }

    private companion object {
        const val KEY = "pacotes"
    }
}
