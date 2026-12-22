package io.github.ericvalter.firetvhome.apps

import android.content.Context
import androidx.core.content.edit
import io.github.ericvalter.firetvhome.domain.AppCatalog

/** Guarda os apps escolhidos, na ordem em que aparecem. */
class ChosenApps(context: Context) {
    private val prefs = context.getSharedPreferences("apps_escolhidos", Context.MODE_PRIVATE)

    /** Nulo enquanto o usuário não mudou a escolha inicial. */
    fun load(): List<String>? {
        val saved = prefs.getString(KEY, null)?.split('\n')?.filter { it.isNotEmpty() } ?: return null
        // Escolha feita antes de existir a área de jogos: ela entra no fim da fila.
        return if (prefs.getBoolean(KNOWS_GAMES, false)) saved else saved + AppCatalog.GAMES.packageName
    }

    fun save(packages: List<String>) = prefs.edit {
        putString(KEY, packages.joinToString("\n"))
        putBoolean(KNOWS_GAMES, true)
    }

    private companion object {
        const val KEY = "pacotes"
        const val KNOWS_GAMES = "conhece_jogos"
    }
}
