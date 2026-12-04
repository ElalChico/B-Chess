package com.bchess.android.ui.qr

/**
 * Formato versionado y compacto para el QR de emparejamiento B-Chess.
 * Idéntico parser en Android (Kotlin) y Desktop (JavaScript).
 *
 * Ejemplos:
 *   bchess://pair?v=1&t=bt&m=AABBCCDDEEFF&n=Jugador
 *   bchess://pair?v=1&t=lan&h=192.168.1.42&p=5891
 *   bchess://pair?t=p2p&c=-NxAbC123&s=A7K9M2
 *
 * Campos:
 *   v - Versión del payload (1)
 *   t - Transporte: bt, lan, p2p
 *   n - Nombre visible (opcional, máx. 32 chars)
 *   m - MAC de Bluetooth (12 hex, sin separadores)
 *   h / p - IP y puerto LAN
 *   c - Código completo de sala P2P (Firebase)
 *   s - Código corto (6 dígitos, solo muestra; opcional)
 *   k - Campo reservado para clave Ed25519 (fase posterior)
 */
data class QrPayload(
    val version: Int = 1,
    val transport: QrTransport = QrTransport.BT,
    val name: String = "",
    val macAddress: String = "",          // 12 hex chars sin separadores (BT)
    val ipAddress: String = "",           // IPv4 para LAN
    val port: Int = 5891,                 // Puerto LAN por defecto
    val codeComplete: String = "",        // Código completo P2P
    val codeShort: String = "",           // Código corto de 6 dígitos
    val keyFuture: String = ""            // Reserved for Ed25519 later
) {

    /** Parsear un URI `bchess://pair?q=...` o texto plano. */
    companion object {
        fun parse(text: String): QrPayload {
            // OJO: no se pasa todo a minúsculas. El código completo de la sala
            // P2P distingue mayúsculas y se rompería al entrar a la partida.
            val raw = text.trim()
            val q = raw.lowercase()

            // Intentar como URI
            if (q.startsWith("bchess://pair")) {
                return parseFromUri(raw)
            }

            // Texto plano: podría ser código corto (P2P) o MAC (BT)
            // Si tiene formato de código corto (6 alf num sin 0 O 1 I L)
            if (raw.length == 6 && raw.all { it.isLetterOrDigit() }) {
                // Código corto: interpretar como P2P por compatibilidad
                return QrPayload(
                    transport = QrTransport.P2P,
                    codeShort = raw.uppercase()
                )
            }

            // MAC de Bluetooth (12 hex)
            if (raw.length == 12 && raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                return QrPayload(
                    transport = QrTransport.BT,
                    macAddress = raw.uppercase()
                )
            }

            // Fallback: desconocido
            return QrPayload()
        }

        private fun parseFromUri(uri: String): QrPayload {
            // Extraer query params de bchess://pair?v=1&t=bt&...
            val payload = mutableMapOf<String, String>()

            // Quitar prefijo
            val qStart = uri.indexOf('?')
            if (qStart >= 0) {
                val query = uri.substring(qStart + 1)
                query.split('&').forEach { param ->
                    val eq = param.indexOf('=')
                    if (eq >= 0) {
                        val key = param.substring(0, eq).trim().toLowerCase()
                        val value = param.substring(eq + 1).trim()
                        payload[key] = value
                    }
                }
            }

            val version = payload["v"]?.toIntOrNull() ?: 1
            val transportName = payload["t"]?.lowercase() ?: "bt"
            val transport = when (transportName) {
                "bt" -> QrTransport.BT
                "lan" -> QrTransport.LAN
                "p2p" -> QrTransport.P2P
                else -> QrTransport.BT
            }
            val name = payload["n"]?.let { decode(it) } ?: ""
            val mac = payload["m"] ?: ""
            val ip = payload["h"] ?: ""
            val portStr = payload["p"] ?: "5891"
            val port = portStr.toIntOrNull() ?: 5891
            val codeComplete = payload["c"]?.let { decode(it) } ?: ""
            val codeShort = payload["s"]?.let { decode(it) } ?: ""
            val keyFuture = payload["k"] ?: ""

            // Validar y completar campos
            val finalMac = if (mac.isNotEmpty() && mac.length == 12) mac.uppercase() else ""
            val finalIp = if (ip.isNotEmpty()) ip else ""
            val finalCodeShort = if (codeShort.length == 6) codeShort.uppercase() else ""

            return QrPayload(
                version = version,
                transport = transport,
                name = name,
                macAddress = finalMac,
                ipAddress = finalIp,
                port = port,
                codeComplete = codeComplete,
                codeShort = finalCodeShort,
                keyFuture = keyFuture
            )
        }

        /** Decodifica los %XX de los valores del URI (el nombre puede llevar espacios). */
        private fun decode(value: String): String = QrCodec.decode(value)
    }
}

/**
 * Codificacion/decodificacion percent-encoded en Kotlin puro (sin Android).
 * Permite testear el formato del QR en la JVM y mantenerlo compatible con
 * el parser de B-Chess Desktop.
 */
object QrCodec {
    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    fun encode(value: String): String {
        val sb = StringBuilder()
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val ch = byte.toInt().toChar()
            if (ch in UNRESERVED) {
                sb.append(ch)
            } else {
                sb.append('%')
                sb.append("%02X".format(byte.toInt() and 0xFF))
            }
        }
        return sb.toString()
    }

    fun decode(value: String): String {
        if (!value.contains('%')) return value
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3)
                val b = hex.toIntOrNull(16)
                if (b != null) {
                    out.write(b)
                    i += 3
                    continue
                }
            }
            // Copiar el carácter completo (incluye emojis y acentos) en UTF-8.
            val codePoint = value.codePointAt(i)
            out.write(String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8))
            i += Character.charCount(codePoint)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

enum class QrTransport {
    BT, LAN, P2P
}

/**
 * Acción de emparejamiento que debe ejecutar la app al leer un QR.
 * Se calcula en una función pura para poder testearla sin Android.
 */
sealed interface QrPairingTarget {
    /** Conectar directamente a esta MAC de Bluetooth. */
    data class BtMac(val mac: String) : QrPairingTarget

    /** Buscar por nombre visible y conectar cuando aparezca. */
    data class BtName(val name: String) : QrPairingTarget

    /** Entrar a la sala P2P con este código completo. */
    data class P2P(val code: String) : QrPairingTarget

    /** Conectar por TCP a esta IP y puerto. */
    data class Lan(val ip: String, val port: Int) : QrPairingTarget

    /** El QR no contiene datos utilizables. */
    data object None : QrPairingTarget
}

/** Traduce el QR a la acción de conexión real (no solo rellenar un campo). */
fun QrPayload.pairingTarget(): QrPairingTarget = when (transport) {
    QrTransport.BT -> {
        val fakeMac = macAddress == "020000000000" || macAddress == "000000000000"
        when {
            macAddress.isNotEmpty() && !fakeMac -> QrPairingTarget.BtMac(macAddress)
            name.isNotBlank() -> QrPairingTarget.BtName(name)
            else -> QrPairingTarget.None
        }
    }
    QrTransport.LAN ->
        if (ipAddress.isNotBlank()) QrPairingTarget.Lan(ipAddress, port)
        else QrPairingTarget.None
    QrTransport.P2P -> {
        val code = codeComplete.ifBlank { codeShort }
        if (code.isNotBlank()) QrPairingTarget.P2P(code) else QrPairingTarget.None
    }
}
