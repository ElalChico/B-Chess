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
    fun `un texto desconocido no rompe el parser`() {
        val payload = QrPayload.parse("esto no es un qr valido")

        assertTrue(payload.name.isEmpty())
        assertTrue(payload.codeComplete.isEmpty())
        assertTrue(payload.macAddress.isEmpty())
    }
}
