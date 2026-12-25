package io.github.ericvalter.firetvhome.domain

import java.text.Collator

/** Um app que pode ser aberto. [forTv] indica que ele tem uma entrada própria para TV. */
data class AppEntry(
    val packageName: String,
    val activity: String,
    val label: String,
    val forTv: Boolean,
)

object AppCatalog {
    /** O cartão que abre a área de jogos. Entra na fileira e na escolha como se fosse um app. */
    val GAMES = AppEntry(packageName = "jogos", activity = "", label = "Jogos", forTv = true)

    /** O app Xbox para Fire TV, que roda jogos pela nuvem. */
    const val XBOX = "gamepass.fire.tv"

    /** Uma entrada por app, preferindo a de TV, em ordem alfabética. */
    fun arrange(entries: List<AppEntry>, ownPackage: String): List<AppEntry> {
        val collator = Collator.getInstance()
        return entries
            .filter { it.packageName != ownPackage }
            .sortedByDescending { it.forTv }
            .distinctBy { it.packageName }
            .sortedWith(Comparator<AppEntry> { a, b -> collator.compare(a.label, b.label) }.thenBy { it.packageName })
    }
}
