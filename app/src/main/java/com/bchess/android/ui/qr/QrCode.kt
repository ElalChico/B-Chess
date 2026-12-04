package com.bchess.android.ui.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Generador de bitmap QR a partir de un QrPayload (ZXing, offline). */
object QrCode {

    private const val DEFAULT_SIZE = 200

    /** Convierte el payload a la cadena de texto que codifica el QR. */
    fun payloadToText(p: QrPayload): String = when (p.transport) {
        QrTransport.BT -> {
            val base = "bchess://pair?v=1&t=bt"
            val mac = if (p.macAddress.isNotEmpty()) "&m=${QrCodec.encode(p.macAddress)}" else ""
            val name = if (p.name.isNotEmpty()) "&n=${QrCodec.encode(p.name)}" else ""
            base + mac + name
        }
        QrTransport.LAN ->
            "bchess://pair?v=1&t=lan&h=${p.ipAddress}&p=${p.port}"
        QrTransport.P2P -> {
            val base = "bchess://pair?v=1&t=p2p&c=${QrCodec.encode(p.codeComplete)}"
            val short = if (p.codeShort.isNotEmpty()) "&s=${QrCodec.encode(p.codeShort)}" else ""
            base + short
        }
    }

    /** Genera un bitmap QR del tamaño indicado. */
    fun toBitmap(payload: QrPayload, size: Int = DEFAULT_SIZE): Bitmap {
        val text = payloadToText(payload)
        return encode(text, size)
    }

    /** Genera un bitmap QR desde texto arbitrario. */
    fun fromText(text: String, size: Int = DEFAULT_SIZE): Bitmap = encode(text, size)

    private fun encode(text: String, size: Int): Bitmap {
        return try {
            val hints = HashMap<EncodeHintType, Any>()
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
            hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
            hints[EncodeHintType.MARGIN] = 1

            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (e: WriterException) {
            // Fallback: bitmap blanco del tamaño pedido
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }
    }
}
