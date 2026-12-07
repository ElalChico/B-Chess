package com.bchess.core.broadcast

/**
 * Transporte del canal de transmisión.
 *
 * Es una abstracción mínima y sin dependencias de plataforma: la implementa
 * el DataChannel de WebRTC en Android y en la web, el socket TCP en LAN, el
 * WebSocket de los relays y el canal Bluetooth.
 *
 * IMPORTANTE: el transporte de transmisión es SIEMPRE distinto del
 * transporte de la partida en curso. Una partida jugándose por Bluetooth
 * puede transmitir por WebRTC (o al revés) sin interferir.
 */
interface BroadcastTransport {

    /** ¿Está el canal abierto? */
    val isOpen: Boolean

    /**
     * Envía una línea JSON. Devuelve false si el envío falló (el canal está
     * caído o la cola está llena): la partida en curso NO se interrumpe.
     */
    fun send(line: String): Boolean

    /** Cierra el canal de transmisión (no afecta a la partida). */
    fun close()
}

/**
 * Recepción de líneas del canal de transmisión.
 *
 * Las implementaciones llaman a [onLine] con cada línea recibida; el
 * [BroadcastManager] se encarga de parsear y repartir.
 */
fun interface BroadcastReceiver {
    fun onLine(line: String)
}
