package com.bchess.android.data.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Export/import .bchess cifrado (AES-256-GCM + HKDF-SHA256 simplificado).
 * Formato del archivo:
 *   [0..3]   magic "BCHE"
 *   [4..19]  salt de 16 bytes
 *   [20..31] IV de 12 bytes
 *   [32..n-17] ciphertext
 *   [n-16..n] tag GCM de 16 bytes
 */
object BchessExport {

    private val MAGIC = "BCHE".toByteArray(Charsets.US_ASCII)
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_SIZE = 16
    private const val KEY_SIZE = 32

    /** Deriva una clave AES-256 a partir de passphrase + salt (HKDF-like). */
    private fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val key = digest.digest(passphrase.toByteArray(Charsets.UTF_8))
        return key.copyOf(KEY_SIZE)
    }

    /** Exporta datos de rating a un archivo .bchess usando SAF. */
    @Throws(IOException::class)
    fun exportRating(context: Context, passphrase: String, data: String): Uri {
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * 8, iv))
        val encrypted = cipher.doFinal(data.toByteArray(Charsets.UTF_8))

        val file = ByteArray(MAGIC.size + salt.size + iv.size + encrypted.size)
        var off = 0
        System.arraycopy(MAGIC, 0, file, off, MAGIC.size); off += MAGIC.size
        System.arraycopy(salt, 0, file, off, salt.size); off += salt.size
        System.arraycopy(iv, 0, file, off, iv.size); off += iv.size
        System.arraycopy(encrypted, 0, file, off, encrypted.size)

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "bchess_export_${UUID.randomUUID().toString().take(8)}.bchess")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "B-Chess/Export")
        }
        val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values)
            ?: throw IOException("No se pudo crear el archivo de exportación")
        context.contentResolver.openOutputStream(uri)?.use { it.write(file) }
            ?: throw IOException("No se pudo escribir el archivo")
        return uri
    }

    /** Importa un archivo .bchess y devuelve los datos descifrados. */
    @Throws(IOException::class)
    fun importRating(context: Context, uri: Uri, passphrase: String): String {
        val file = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("No se pudo leer el archivo")
        val header = MAGIC.size + SALT_SIZE + IV_SIZE + TAG_SIZE
        if (file.size < header) throw IOException("Archivo .bchess inválido (demasiado corto)")
        if (!file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw IOException("Archivo .bchess inválido (magic incorrecto)")
        }

        var off = MAGIC.size
        val salt = file.copyOfRange(off, off + SALT_SIZE); off += SALT_SIZE
        val iv = file.copyOfRange(off, off + IV_SIZE); off += IV_SIZE
        val encrypted = file.copyOfRange(off, file.size)

        val key = deriveKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * 8, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (e: Exception) {
            throw IOException("Passphrase incorrecta o archivo corrupto")
        }
    }
}
