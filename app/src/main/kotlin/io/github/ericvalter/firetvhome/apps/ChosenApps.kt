package io.github.ericvalter.firetvhome.apps

import android.content.Context
import androidx.core.content.edit

/** Guarda os apps escolhidos, na ordem em que aparecem. */
class ChosenApps(context: Context) {
    private val prefs = context.getSharedPreferences("apps_escolhidos", Context.MODE_PRIVATE)

    /** Nulo enquanto o usuário não mudou a escolha inicial. */
    fun load(): List<String>? = prefs.getString(KEY, null)?.split('\n')?.filter { it.isNotEmpty() }

    fun save(packages: List<String>) = prefs.edit { putString(KEY, packages.joinToString("\n")) }

    private companion object {
        const val KEY = "pacotes"
    }
}
