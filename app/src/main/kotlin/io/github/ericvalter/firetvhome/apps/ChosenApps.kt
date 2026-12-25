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
        // Cartões criados depois da escolha entram uma vez no fim da fila. Tirá-los vale para sempre.
        val added = newCards.filterNot { (key, _) -> prefs.getBoolean(key, false) }.values
        return (saved + added).distinct()
    }

    fun save(packages: List<String>) = prefs.edit {
        putString(KEY, packages.joinToString("\n"))
        newCards.keys.forEach { putBoolean(it, true) }
    }

    private companion object {
        const val KEY = "pacotes"

        val newCards = mapOf(
            "conhece_jogos" to AppCatalog.GAMES.packageName,
            "conhece_xbox" to AppCatalog.XBOX,
        )
    }
}
