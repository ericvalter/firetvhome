package io.github.ericvalter.firetvhome.domain

import java.io.InputStream

/** O mínimo de HTTP para a página do celular. Pedido grande demais ou malformado vira nulo. */
class HttpRequest(val method: String, val path: String, private val headers: Map<String, String>, val body: String) {
    fun header(name: String): String? = headers[name.lowercase()]

    companion object {
        private const val MAX_LINE = 4_096
        private const val MAX_HEADERS = 64
        private const val MAX_BODY = 8_192

        fun read(input: InputStream): HttpRequest? {
            val first = line(input)?.split(' ') ?: return null
            if (first.size != 3 || !first[2].startsWith("HTTP/1.")) return null
            val headers = HashMap<String, String>()
            while (true) {
                val text = line(input) ?: return null
                if (text.isEmpty()) break
                if (headers.size >= MAX_HEADERS) return null
                headers[text.substringBefore(':').trim().lowercase()] = text.substringAfter(':', "").trim()
            }
            val length = headers["content-length"]?.let { it.toIntOrNull() ?: return null } ?: 0
            if (length !in 0..MAX_BODY) return null
            val body = ByteArray(length)
            var filled = 0
            while (filled < length) {
                val count = input.read(body, filled, length - filled)
                if (count < 0) return null
                filled += count
            }
            return HttpRequest(first[0], first[1].substringBefore('?'), headers, body.decodeToString())
        }

        private fun line(input: InputStream): String? {
            val text = StringBuilder()
            while (text.length < MAX_LINE) {
                when (val byte = input.read()) {
                    -1 -> return null
                    '\n'.code -> return text.removeSuffix("\r").toString()
                    else -> text.append(byte.toChar())
                }
            }
            return null
        }
    }
}
