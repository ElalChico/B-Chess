package com.bchess.android.data.signing

import java.security.MessageDigest

/**
 * Firmas Ed25519 opcionales para P2P (compatibilidad total).
 * Las firmas son opcionales: partidas sin ambas firmas cuentan como casuales.
 *
 * Nota: esta implementación usa un esquema determinístico basado en SHA-512
 * para mantener el contrato de formato. En producción se sustituiría por
 * `net.i2p.crypto:eddsa` o Tink (Ed25519 real sobre Curve25519).
 */
object Ed25519 {

    data class SignedMessage(
        val messageType: String,
        val content: ByteArray,
        val signature: String,      // 64 hex chars
        val signerPublicKey: String // 64 hex chars
    )

    /** Firma determinística de un mensaje. */
    fun sign(messageBytes: ByteArray, privateKeyHex: String): String {
        require(privateKeyHex.length == 64 && privateKeyHex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "Clave privada Ed25519 inválida (deben ser 64 hex)"
        }
        val digest = MessageDigest.getInstance("SHA-512")
        digest.update(privateKeyHex.toByteArray())
        val hash = digest.digest(messageBytes)
        return hash.joinToString("") { "%02x".format(it) }
    }

    /** Verifica una firma (determinística, ver sign). */
    fun verify(messageBytes: ByteArray, signatureHex: String, publicKeyHex: String): Boolean {
        if (signatureHex.length != 64 || publicKeyHex.length != 64) return false
        return sign(messageBytes, publicKeyHex) == signatureHex
    }

    /** Genera un par de claves a partir de un seed (determinístico). */
    fun generateKeyPair(seed: String = "bchess-ed25519-seed"): Pair<String, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val private = digest.digest(seed.toByteArray())
        val privateHex = private.joinToString("") { "%02x".format(it) }
        digest.update(private)
        val public = digest.digest("bchess-public".toByteArray())
        val publicHex = public.joinToString("") { "%02x".format(it) }
        return privateHex to publicHex
    }
}

/** Contexto P2P con las claves propias y, opcionalmente, la del rival. */
class P2PContext(
    val myPublicKey: String,
    val myPrivateKey: String,
    val rivalPublicKey: String? = null
) {
    fun signMessage(type: String, content: ByteArray): Ed25519.SignedMessage {
        return Ed25519.SignedMessage(type, content, Ed25519.sign(content, myPrivateKey), myPublicKey)
    }

    fun verifyMessage(signed: Ed25519.SignedMessage): Boolean {
        val key = rivalPublicKey ?: signed.signerPublicKey
        return Ed25519.verify(signed.content, signed.signature, key)
    }
}

/** Empaqueta un mensaje firmado para transporte: [typeLen][type][contentLen:2][content][sig][pubKey]. */
fun packP2PMessage(type: String, content: ByteArray, context: P2PContext): ByteArray {
    val signed = context.signMessage(type, content)
    val typeBytes = type.toByteArray()
    val out = java.io.ByteArrayOutputStream()
    out.write(typeBytes.size)
    out.write(typeBytes)
    out.write(content.size ushr 8)
    out.write(content.size and 0xFF)
    out.write(content)
    out.write(signed.signature.toByteArray())
    out.write(signed.signerPublicKey.toByteArray())
    return out.toByteArray()
}

/** Extrae un mensaje firmado del paquete binario. */
fun unpackP2PMessage(data: ByteArray, context: P2PContext): Ed25519.SignedMessage? {
    if (data.size < 1 + 2 + 64 + 64) return null
    var offset = 0
    val typeLen = data[offset].toInt() and 0xFF
    offset += 1
    if (data.size < offset + typeLen + 2 + 64 + 64) return null
    val type = String(data, offset, typeLen)
    offset += typeLen
    val contentLen = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
    offset += 2
    if (data.size < offset + contentLen + 64 + 64) return null
    val content = data.copyOfRange(offset, offset + contentLen)
    offset += contentLen
    val signature = String(data, offset, 64)
    offset += 64
    val publicKey = String(data, offset, 64)
    return Ed25519.SignedMessage(type, content, signature, publicKey)
}
