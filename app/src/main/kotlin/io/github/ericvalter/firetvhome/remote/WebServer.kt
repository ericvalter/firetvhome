package io.github.ericvalter.firetvhome.remote

import android.util.Log
import io.github.ericvalter.firetvhome.domain.HttpRequest
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class WebResponse(val status: Int, val type: String, val body: ByteArray)

/** Servidor pequeno, só para a rede de casa. [answer] roda fora da thread principal. */
class WebServer(port: Int, private val answer: (HttpRequest) -> WebResponse) {
    private val server = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(port))
    }

    // Fila curta: quem insistir demais é recusado, sem ocupar a TV.
    private val workers = ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS, LinkedBlockingQueue(16), ThreadPoolExecutor.DiscardPolicy())

    val port: Int get() = server.localPort

    init {
        thread(name = "controle-pelo-celular", isDaemon = true) {
            while (!server.isClosed) {
                try {
                    val socket = server.accept()
                    workers.execute { serve(socket) }
                } catch (error: IOException) {
                    if (!server.isClosed) Log.w(TAG, "Conexão recusada", error)
                }
            }
        }
    }

    fun close() {
        server.close()
        workers.shutdown()
    }

    private fun serve(socket: Socket) = try {
        socket.use {
            if (!isLocal(it.inetAddress)) return@use
            it.soTimeout = TIMEOUT_MILLIS
            val request = HttpRequest.read(it.getInputStream().buffered())
            val response = if (request == null) WebResponse(400, "text/plain", ByteArray(0)) else answer(request)
            val head = "HTTP/1.1 ${response.status} -\r\n" +
                "Content-Type: ${response.type}\r\n" +
                "Content-Length: ${response.body.size}\r\n" +
                "Cache-Control: no-store\r\n" +
                "Referrer-Policy: no-referrer\r\n" +
                "X-Content-Type-Options: nosniff\r\n" +
                "Content-Security-Policy: default-src 'self' 'unsafe-inline'; frame-ancestors 'none'\r\n" +
                "Connection: close\r\n\r\n"
            it.getOutputStream().run {
                write(head.toByteArray() + response.body)
                flush()
            }
        }
    } catch (error: IOException) {
        Log.i(TAG, "Conexão encerrada: ${error.message}")
    }

    private fun isLocal(address: InetAddress) =
        address.isSiteLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress

    private companion object {
        const val TAG = "ControlePeloCelular"
        const val TIMEOUT_MILLIS = 5_000
    }
}
