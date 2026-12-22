package io.github.ericvalter.firetvhome.domain

/** O arquivo de configuração do RetroArch: uma linha `chave = "valor"` por ajuste. */
object RetroArchConfig {
    fun with(config: String, settings: Map<String, String>): String =
        settings.entries.fold(config) { updated, (key, value) -> with(updated, key, value) }

    /** Troca só o ajuste pedido e devolve o resto como estava. */
    fun with(config: String, key: String, value: String): String {
        val line = "$key = \"$value\""
        val others = config.lines().filter { it.isNotBlank() }
        val isKey = { it: String -> it.substringBefore('=').trim() == key }
        val updated = if (others.any(isKey)) others.map { if (isKey(it)) line else it } else others + line
        return updated.distinct().joinToString("\n", postfix = "\n")
    }
}
