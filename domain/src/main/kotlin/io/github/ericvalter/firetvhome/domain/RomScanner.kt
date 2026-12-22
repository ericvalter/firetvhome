package io.github.ericvalter.firetvhome.domain

import java.io.File

/**
 * Procura jogos em `<raiz>/<pasta do console>/`. A pasta define o console,
 * porque extensões como .zip servem para vários.
 */
class RomScanner(private val systems: List<GameSystem>) {
    /** Só devolve consoles que têm jogos. Pastas ausentes ou ilegíveis são ignoradas. */
    fun scan(roots: List<File>): Map<GameSystem, List<Game>> {
        val folders = roots.flatMap { it.listFiles().orEmpty().toList() }.filter { it.isDirectory }
        return systems.associateWith { system ->
            folders.filter { simplify(it.name) in system.folders }
                .flatMap { gamesIn(it, system) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        }.filterValues { it.isNotEmpty() }
    }

    /** Aceita subpastas, comuns em jogos de PS1 com vários arquivos. */
    private fun gamesIn(folder: File, system: GameSystem): List<Game> {
        val files = folder.walkTopDown().maxDepth(3)
            // O "._nome" é um arquivo auxiliar que o macOS deixa em pendrives.
            .filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in system.extensions }
            .toList()
        val discs = files.filter { it.extension.equals("m3u", ignoreCase = true) }.flatMap(::discsOf).toSet()
        return files.filter { it !in discs }.map { Game(GameTitle.of(it.nameWithoutExtension), it.path, system) }
    }

    /** O .m3u reúne os discos de um jogo; eles não aparecem de novo separados. */
    private fun discsOf(playlist: File): List<File> =
        playlist.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { playlist.resolveSibling(it) }

    private fun simplify(name: String) = name.lowercase().filter(Char::isLetterOrDigit)
}
