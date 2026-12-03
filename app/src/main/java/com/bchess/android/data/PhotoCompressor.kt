package com.bchess.android.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Compresión de fotos de perfil.
 *
 * Las fotos se guardan en base64 dentro del historial de partidas (JSON) y en
 * las copias de seguridad. Sin comprimir, cada partida guardaba ~56 KB de
 * base64 por foto (la foto del perfil completa), y el historial se inflaba
 * hasta varios MB.
 *
 * Aquí se generan dos versiones:
 *  - [compressProfile]: la que se guarda en las preferencias (384 px, máx 42 KB).
 *  - [compressForHistory]: la versión ligera que se guarda en cada partida
 *    (160 px, máx 14 KB). Con 200 partidas x 2 fotos el historial se queda
 *    por debajo de ~6 MB en vez de ~22 MB.
 */
object PhotoCompressor {

    /** Lado máximo (px) de la foto que se guarda en el historial. */
    const val HISTORY_MAX_DIM = 160

    /** Tamaño máximo (bytes base64) de la foto que se guarda en el historial. */
    const val HISTORY_MAX_BASE64 = 14_000

    /** Lado máximo (px) de la foto de perfil. */
    const val PROFILE_MAX_DIM = 384

    /** Tamaño máximo (bytes base64) de la foto de perfil. */
    const val PROFILE_MAX_BASE64 = 42_000

    /**
     * Comprime [base64] ( JPEG/PNG en base64, con o sin prefijo data:) a un
     * JPEG de [maxDim] px de lado y como máximo [maxBytes] de base64.
     * Devuelve null si la entrada no es válida.
     */
    fun compress(
        base64: String?,
        maxDim: Int = HISTORY_MAX_DIM,
        maxBytes: Int = HISTORY_MAX_BASE64
    ): String? {
        if (base64.isNullOrBlank()) return null
        val raw = base64.substringAfter("base64,", base64).trim()
        if (raw.isEmpty()) return null
        val bytes = try {
            Base64.decode(raw, Base64.DEFAULT)
        } catch (_: Exception) {
            return null
        }
        if (bytes.isEmpty()) return null
        var bitmap: Bitmap? = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
        if (bitmap == null) return null

        // Escala manteniendo la proporción.
        val side = minOf(bitmap.width, bitmap.height)
        if (side > maxDim) {
            val factor = maxDim.toFloat() / side.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * factor).toInt().coerceAtLeast(1),
                (bitmap.height * factor).toInt().coerceAtLeast(1),
                true
            )
            if (scaled != bitmap) bitmap.recycle()
            bitmap = scaled
        }

        // Baja la calidad hasta que quepa en el presupuesto.
        for (quality in listOf(82, 70, 58, 48, 38)) {
            val out = ByteArrayOutputStream()
            val ok = try {
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            } catch (_: Exception) {
                false
            }
            if (ok && out.size() * 4 / 3 <= maxBytes) {
                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                bitmap.recycle()
                return encoded
            }
        }
        // Último recurso: aún más pequeño.
        val tiny = Bitmap.createScaledBitmap(bitmap, 96, 96, true)
        val out = ByteArrayOutputStream()
        val ok = try {
            tiny.compress(Bitmap.CompressFormat.JPEG, 40, out)
        } catch (_: Exception) {
            false
        }
        bitmap.recycle()
        if (tiny != bitmap) tiny.recycle()
        if (!ok) return null
        val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return if (encoded.length <= maxBytes) encoded else null
    }
}
