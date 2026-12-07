/*
 * B-Chess · © S4møth
 * Transporte WebSocket del sistema de transmisión/espectador.
 *
 * El canal es independiente del transporte de la partida (Bluetooth, WebRTC
 * o TCP). Un fallo aquí solo afecta a la transmisión: nunca interrumpe la
 * partida en curso.
 */
package com.bchess.android.network

import com.bchess.core.broadcast.BroadcastTransport
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Adaptador WebSocket de una línea JSON por mensaje.
 *
 * La conexión se realiza fuera del camino crítico de la partida. Los callbacks
 * pueden llegar en un hilo de OkHttp, por lo que el `GameViewModel` los
 * devuelve a su scope antes de tocar el estado de UI.
 */
class BroadcastWebSocketTransport(
    private val url: String,
    private val headers: Map<String, String> = emptyMap()
) : BroadcastTransport {

    interface Listener {
        fun onOpen()
        fun onLine(line: String)
        fun onClosed(reason: String)
        fun onError(message: String)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var open = false

    @Volatile
    private var closedExplicitly = false

    override val isOpen: Boolean
        get() = open && socket != null

    /**
     * Abre el canal. La operación es asíncrona; [Listener.onOpen] confirma que
     * ya se puede enviar el primer mensaje.
     */
    fun connect(listener: Listener) {
        val parsed = BroadcastRelayEndpoint.parseHttpUrl(url)
        if (parsed == null) {
            listener.onError("URL de transmisión no válida")
            return
        }
        if (socket != null) {
            listener.onError("El canal de transmisión ya está iniciado")
            return
        }

        closedExplicitly = false
        val requestBuilder = Request.Builder().url(parsed)
        headers.forEach { (name, value) ->
            if (name.isNotBlank() && value.isNotBlank()) {
                requestBuilder.header(name, value)
            }
        }

        socket = client.newWebSocket(
            requestBuilder.build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    open = true
                    listener.onOpen()
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val line = text.trim()
                    if (line.isNotEmpty()) listener.onLine(line)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    open = false
                    if (socket === webSocket) socket = null
                    if (!closedExplicitly) {
                        listener.onClosed(reason.ifBlank { "Canal de transmisión cerrado" })
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    open = false
                    if (socket === webSocket) socket = null
                    if (!closedExplicitly) {
                        listener.onError(t.message ?: "Error de conexión del canal de transmisión")
                    }
                }
            }
        )
    }

    override fun send(line: String): Boolean {
        val current = socket ?: return false
        if (!open) return false
        return try {
            current.send(line)
        } catch (_: Exception) {
            false
        }
    }

    override fun close() {
        closedExplicitly = true
        open = false
        val current = socket
        socket = null
        try {
            current?.close(1000, "Cierre local")
        } catch (_: Exception) {}
        try {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        } catch (_: Exception) {}
    }
}
