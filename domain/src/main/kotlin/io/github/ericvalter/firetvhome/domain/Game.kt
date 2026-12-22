package io.github.ericvalter.firetvhome.domain

data class Game(val title: String, val path: String, val system: GameSystem)

object GameTitle {
    private val tags = Regex("""\s*[(\[](?!(?:Disc|Disk|Disco|CD)\s*\d)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)

    /** "Jogo (USA) [!]" vira "Jogo", mas o número do disco continua. */
    fun of(fileName: String): String = fileName.replace(tags, "").trim().ifEmpty { fileName }
}
