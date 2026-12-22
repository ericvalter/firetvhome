package io.github.ericvalter.firetvhome.domain

import java.text.Collator

/** Um app que pode ser aberto. [forTv] indica que ele tem uma entrada própria para TV. */
data class AppEntry(
    val packageName: String,
    val activity: String,
    val label: String,
    val forTv: Boolean,
)

data class HomeContent(
    val favorites: List<AppEntry>,
    val others: List<AppEntry>,
)

object AppCatalog {
    /** Um cartão por app, preferindo a entrada de TV, em ordem alfabética. */
    fun arrange(entries: List<AppEntry>, favorites: Set<String>, ownPackage: String): HomeContent {
        val byLabel = Collator.getInstance().let { collator ->
            Comparator<AppEntry> { a, b -> collator.compare(a.label, b.label) }.thenBy { it.packageName }
        }
        val (favorite, other) = entries
            .filter { it.packageName != ownPackage }
            .sortedByDescending { it.forTv }
            .distinctBy { it.packageName }
            .sortedWith(byLabel)
            .partition { it.packageName in favorites }
        return HomeContent(favorite, other)
    }
}
