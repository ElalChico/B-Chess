/*
 * B-Chess · © S4møth
 * Construcción de endpoints para el relay de transmisión.
 *
 * El relay comparte una convención estable entre Android, web y escritorio:
 *
 *   /broadcast/{streamId}?role=broadcaster|spectator&token=...
 */
package com.bchess.android.network

import com.bchess.core.broadcast.BroadcastRole
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object BroadcastRelayEndpoint {

    private val streamIdRegex = Regex("^[A-Za-z0-9_-]{1,64}$")

    /**
     * Normaliza `ws://` y `wss://` a los esquemas HTTP equivalentes que
     * utiliza OkHttp internamente para el handshake WebSocket.
     */
    fun parseHttpUrl(rawUrl: String): HttpUrl? {
        val raw = rawUrl.trim()
        val normalized = when {
            raw.startsWith("ws://", ignoreCase = true) -> "http://" + raw.substring(5)
            raw.startsWith("wss://", ignoreCase = true) -> "https://" + raw.substring(6)
            else -> raw
        }
        return normalized.toHttpUrlOrNull()
    }

    /**
     * Crea la URL completa de un stream.
     *
     * @return URL HTTPS/HTTP lista para el handshake, o null si los datos no
     *   son válidos.
     */
    fun create(
        baseUrl: String,
        streamId: String,
        role: BroadcastRole,
        token: String? = null
    ): String? {
        val cleanStreamId = streamId.trim()
        if (!streamIdRegex.matches(cleanStreamId)) return null
        val base = parseHttpUrl(baseUrl) ?: return null

        val builder = base.newBuilder()
        val segments = base.pathSegments.filter { it.isNotBlank() }
        if (segments.lastOrNull() != "broadcast") {
            builder.addPathSegment("broadcast")
        }
        builder.addPathSegment(cleanStreamId)
        builder.addQueryParameter("role", role.name.lowercase())
        if (!token.isNullOrBlank()) {
            builder.addQueryParameter("token", token.trim())
        }
        return builder.build().toString()
    }

    /** Cabeceras de autenticación para relays que no leen el token de la URL. */
    fun authHeaders(token: String?): Map<String, String> {
        val clean = token?.trim().orEmpty()
        return if (clean.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $clean")
    }
}
