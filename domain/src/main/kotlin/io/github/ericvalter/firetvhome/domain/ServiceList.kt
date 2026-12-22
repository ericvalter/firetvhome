package io.github.ericvalter.firetvhome.domain

/**
 * Lista de serviços de acessibilidade que o Android guarda separada por ":".
 * Ligar ou desligar o nosso nunca mexe nos outros.
 */
object ServiceList {
    fun contains(raw: String?, service: String): Boolean = service in parse(raw)

    fun with(raw: String?, service: String): String = (parse(raw) + service).distinct().joinToString(":")

    fun without(raw: String?, service: String): String = (parse(raw) - service).joinToString(":")

    private fun parse(raw: String?): List<String> = raw.orEmpty().split(':').filter { it.isNotBlank() }
}
