package com.bchess.android.ui.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests del formato de emparejamiento por QR (BT / LAN / P2P).
 * El formato debe ser compatible con el parser de B-Chess Desktop.
 */
class QrPayloadTest {

    @Test
    fun `parsea QR de P2P y conserva las mayusculas del codigo`() {
        val code = "-NxAbC123"
        val payload = QrPayload.parse("bchess://pair?v=1&t=p2p&c=$code&s=NXABC1")

        assertEquals(QrTransport.P2P, payload.transport)
        // El codigo de sala distingue mayusculas: no debe pasar a minusculas.
        assertEquals(code, payload.codeComplete)
        assertEquals("NXABC1", payload.codeShort)
    }

    @Test
    fun `parsea QR de Bluetooth con MAC en mayusculas`() {
        val payload = QrPayload.parse("bchess://pair?v=1&t=bt&m=AABBCCDDEEFF&n=Jugador%20Uno")

        assertEquals(QrTransport.BT, payload.transport)
        assertEquals("AABBCCDDEEFF", payload.macAddress)
        assertEquals("Jugador Uno", payload.name)
    }

    @Test
    fun `parsea QR de red local con IP y puerto`() {
        val payload = QrPayload.parse("bchess://pair?v=1&t=lan&h=192.168.1.42&p=5891")

        assertEquals(QrTransport.LAN, payload.transport)
        assertEquals("192.168.1.42", payload.ipAddress)
        assertEquals(5891, payload.port)
    }

    @Test
    fun `el QR de Bluetooth sin MAC conserva el nombre del anfitrion`() {
        // Android no deja leer la MAC propia: el QR solo lleva el nombre y el
        // invitado busca por ese nombre para conectarse automaticamente.
        val original = QrPayload(transport = QrTransport.BT, name = "Yuri · Ñandú")
        val parsed = QrPayload.parse(QrCode.payloadToText(original))

        assertEquals(QrTransport.BT, parsed.transport)
        assertEquals("", parsed.macAddress)
        assertEquals(original.name, parsed.name)
    }

    @Test
    fun `parsea texto plano con MAC`() {
        val payload = QrPayload.parse("aabbccddeeff")

        assertEquals(QrTransport.BT, payload.transport)
        assertEquals("AABBCCDDEEFF", payload.macAddress)
    }

    @Test
    fun `parsea texto plano con codigo corto como P2P`() {
        val payload = QrPayload.parse("abc123")

        assertEquals(QrTransport.P2P, payload.transport)
        assertEquals("ABC123", payload.codeShort)
    }

    @Test
    fun `el texto generado y el parser van de la mano`() {
        val original = QrPayload(
            transport = QrTransport.P2P,
            codeComplete = "-NxAbC123",
            codeShort = "NXABC1"
        )
        val text = QrCode.payloadToText(original)
        val parsed = QrPayload.parse(text)

        assertEquals(original.transport, parsed.transport)
        assertEquals(original.codeComplete, parsed.codeComplete)
        assertEquals(original.codeShort, parsed.codeShort)
    }

    @Test
    fun `el QR de red local sobrevive al viaje de ida y vuelta`() {
        val original = QrPayload(
            transport = QrTransport.LAN,
            ipAddress = "10.0.0.7",
            port = 5892
        )
        val parsed = QrPayload.parse(QrCode.payloadToText(original))

        assertEquals(original.transport, parsed.transport)
        assertEquals(original.ipAddress, parsed.ipAddress)
        assertEquals(original.port, parsed.port)
    }

    @Test
    fun `un nombre con acentos sin codificar no se corrompe`() {
        // Algunos generadores meten el texto UTF-8 directo en el URI.
        val payload = QrPayload.parse("bchess://pair?v=1&t=bt&n=Ñandú")

        assertEquals("Ñandú", payload.name)
    }

    @Test
    fun `el QR de P2P se traduce en entrar a la sala`() {
        val target = QrPayload.parse("bchess://pair?v=1&t=p2p&c=-NxAbC123&s=NXABC1")
            .pairingTarget()

        assertEquals(QrPairingTarget.P2P("-NxAbC123"), target)
    }

    @Test
    fun `el QR de red local se traduce en conectar por TCP`() {
        val target = QrPayload.parse("bchess://pair?v=1&t=lan&h=192.168.1.42&p=5891")
            .pairingTarget()

        assertEquals(QrPairingTarget.Lan("192.168.1.42", 5891), target)
    }

    @Test
    fun `el QR de Bluetooth con nombre se traduce en buscar por nombre`() {
        val target = QrPayload.parse("bchess://pair?v=1&t=bt&n=Yuri")
            .pairingTarget()

        assertEquals(QrPairingTarget.BtName("Yuri"), target)
    }

    @Test
    fun `el QR de Bluetooth con MAC real se traduce en conexion directa`() {
        val target = QrPayload.parse("bchess://pair?v=1&t=bt&m=AABBCCDDEEFF&n=Yuri")
            .pairingTarget()

        assertEquals(QrPairingTarget.BtMac("AABBCCDDEEFF"), target)
    }

    @Test
    fun `la MAC falsa de Android no se usa para conectar`() {
        // Android 6+ devuelve 02:00:00:00:00:00 al leer la MAC propia.
        val target = QrPayload.parse("bchess://pair?v=1&t=bt&m=020000000000&n=Yuri")
            .pairingTarget()

        assertEquals(QrPairingTarget.BtName("Yuri"), target)
    }

    @Test
    fun `un texto desconocido no rompe el parser`() {
        val payload = QrPayload.parse("esto no es un qr valido")

        assertTrue(payload.name.isEmpty())
        assertTrue(payload.codeComplete.isEmpty())
        assertTrue(payload.macAddress.isEmpty())
    }
}
