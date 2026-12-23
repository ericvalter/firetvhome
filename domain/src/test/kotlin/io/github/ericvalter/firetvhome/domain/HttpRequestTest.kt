package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HttpRequestTest {
    private fun read(text: String) = HttpRequest.read(text.byteInputStream())

    @Test
    fun `le o caminho, os cabecalhos e o corpo`() {
        val request = read("POST /abc/dar?x=1 HTTP/1.1\r\nHost: tv\r\nX-Sessao:  s1 \r\nContent-Length: 4\r\n\r\ndozeSOBRA")!!
        assertEquals("POST", request.method)
        assertEquals("/abc/dar", request.path)
        assertEquals("s1", request.header("x-sessao"))
        assertEquals("doze", request.body)
        assertNull(request.header("outro"))
    }

    @Test
    fun `recusa pedido malformado, cortado ou grande demais`() {
        assertNull(read(""))
        assertNull(read("GET /\r\n\r\n"))
        assertNull(read("GET / HTTP/1.1\r\nHost: tv"))
        assertNull(read("POST / HTTP/1.1\r\nContent-Length: 10\r\n\r\ncurto"))
        assertNull(read("POST / HTTP/1.1\r\nContent-Length: 999999\r\n\r\n"))
        assertNull(read("POST / HTTP/1.1\r\nContent-Length: -1\r\n\r\n"))
        assertNull(read("GET /" + "a".repeat(9_000) + " HTTP/1.1\r\n\r\n"))
    }
}
