package io.github.ericvalter.firetvhome.domain

import java.text.Normalizer

/** Quais apps aparecem na tela inicial e em que ordem. */
object AppSelection {
    private class Preset(val packages: Set<String>, val names: Set<String>)

    /**
     * Escolha inicial. O pacote varia por região e versão, então o nome exato
     * também serve; exato para "YouTube" não trazer "YouTube Kids".
     */
    private val presets = listOf(
        Preset(setOf("com.netflix.ninja"), setOf("netflix")),
        Preset(setOf("com.amazon.firebat", "com.amazon.avod"), setOf("prime video", "amazon prime video")),
        Preset(setOf("com.disney.disneyplus"), setOf("disney+", "disney plus")),
        Preset(setOf("com.spotify.tv.android"), setOf("spotify", "spotify music")),
        Preset(setOf("com.amazon.firetv.youtube"), setOf("youtube")),
        Preset(setOf("com.hbo.hbonow", "com.wbd.stream"), setOf("hbo max", "max")),
        Preset(setOf("com.apple.atve.amazon.appletv"), setOf("apple tv", "apple tv+")),
        Preset(setOf(AppCatalog.XBOX), setOf("xbox")),
        Preset(setOf(AppCatalog.GAMES.packageName), emptySet()),
    )

    /** [saved] é nulo enquanto o usuário não mudou nada. */
    fun packages(installed: List<AppEntry>, saved: List<String>?): List<String> =
        saved ?: presets.mapNotNull { preset ->
            installed.firstOrNull { it.packageName in preset.packages }
                ?: installed.firstOrNull { normalize(it.label) in preset.names }
        }.map { it.packageName }.distinct()

    /** Ignora apps desinstalados, sem esquecer que foram escolhidos. */
    fun visible(installed: List<AppEntry>, saved: List<String>?): List<AppEntry> {
        val byPackage = installed.associateBy { it.packageName }
        return packages(installed, saved).mapNotNull(byPackage::get)
    }

    /** Tira o app ou o inclui no fim da fila. */
    fun toggle(installed: List<AppEntry>, saved: List<String>?, packageName: String): List<String> {
        val current = packages(installed, saved)
        return if (packageName in current) current - packageName else current + packageName
    }

    private fun normalize(label: String): String =
        Normalizer.normalize(label, Normalizer.Form.NFKC).lowercase().trim().replace(Regex("\\s+"), " ")
}
