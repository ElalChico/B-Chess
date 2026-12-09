package com.bchess.android.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Caché local de la foto de perfil del desarrollador (GitHub).
 *
 * Reglas de refresco:
 * - Solo al abrir la app (nunca en background).
 * - Si no hay caché.
 * - Si cambió el versionCode de la APK (nueva versión).
 * - Si pasaron REFRESH_DAYS días desde la última descarga.
 * - Sin token en el APK: descarga directa del .png público.
 */
object DeveloperAvatarCache {

    private const val PREFS_NAME = "bchess_dev_avatar_prefs"
    private const val KEY_FETCHED_AT = "fetched_at_ms"
    private const val KEY_VERSION_CODE = "fetched_version_code"
    private const val KEY_FILE_EXISTS = "file_exists"
    private const val REFRESH_DAYS = 7L
    private const val AVATAR_URL = "https://github.com/ElalChico.png?size=460"
    private const val MAX_DIMENSION = 256

    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Estado observable para Compose. Carga en IO para no bloquear el primer frame. */
    @Composable
    fun rememberAvatar(context: Context): androidx.compose.runtime.State<Bitmap?> {
        val bitmap = remember { mutableStateOf<Bitmap?>(null) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            if (bitmap.value == null) {
                bitmap.value = withContext(Dispatchers.IO) { loadFromDisk(context) }
            }
        }
        return bitmap
    }

    /** Descarga y cachea si toca; actualiza el estado mutable pasado. */
    suspend fun getOrRefresh(context: Context, state: androidx.compose.runtime.MutableState<Bitmap?>? = null): Bitmap? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val versionCode = getCurrentVersionCode(context)
        val cachedVersionCode = prefs.getLong(KEY_VERSION_CODE, -1L)
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT, 0L)
        val fileExists = prefs.getBoolean(KEY_FILE_EXISTS, false)
        val cacheFile = getCacheFile(context)

        val shouldRefresh = !fileExists
            || cachedVersionCode != versionCode
            || (System.currentTimeMillis() - fetchedAt) > TimeUnit.DAYS.toMillis(REFRESH_DAYS)

        if (!shouldRefresh && cacheFile.exists()) {
            val bmp = loadBitmap(cacheFile)
            state?.value = bmp
            return@withContext bmp
        }

        // Intentar descargar
        try {
            val request = Request.Builder()
                .url(AVATAR_URL)
                .header("User-Agent", "B-Chess-Android")
                .build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w("DevAvatar", "HTTP ${response.code} — usando cache si existe")
                response.close()
                val bmp = if (cacheFile.exists()) loadBitmap(cacheFile) else null
                state?.value = bmp
                return@withContext bmp
            }
            val bytes = response.body?.bytes()
            response.close()
            if (bytes == null || bytes.isEmpty()) {
                val bmp = if (cacheFile.exists()) loadBitmap(cacheFile) else null
                state?.value = bmp
                return@withContext bmp
            }
            val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val scaled = downscaleIfNeeded(full)
            if (scaled != null) {
                saveBitmap(context, scaled, versionCode)
                state?.value = scaled
                return@withContext scaled
            }
        } catch (e: Exception) {
            Log.w("DevAvatar", "Fallo descarga avatar, usando cache", e)
        }
        // Fallback a lo que haya en disco
        val bmp = if (cacheFile.exists()) loadBitmap(cacheFile) else null
        state?.value = bmp
        return@withContext bmp
    }

    /** Fuerza refresco (p.ej., desde Ajustes → "Actualizar foto desarrollador"). */
    suspend fun forceRefresh(context: Context, state: androidx.compose.runtime.MutableState<Bitmap?>? = null): Bitmap? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_FETCHED_AT, 0).apply() // invalida tiempo
        return@withContext getOrRefresh(context, state)
    }

    private fun getCurrentVersionCode(context: Context): Long {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        } catch (_: Exception) {
            0L
        }
    }

    private fun getCacheFile(context: Context): File =
        File(context.filesDir, "developer-avatar.jpg")

    private fun downscaleIfNeeded(bmp: Bitmap?): Bitmap? {
        if (bmp == null) return null
        val longest = maxOf(bmp.width, bmp.height)
        if (longest <= MAX_DIMENSION) return bmp
        val ratio = MAX_DIMENSION.toFloat() / longest
        val out = Bitmap.createScaledBitmap(
            bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true
        )
        if (out !== bmp) bmp.recycle()
        return out
    }

    private fun saveBitmap(context: Context, bmp: Bitmap, versionCode: Long) {
        val file = getCacheFile(context)
        try {
            FileOutputStream(file).use { stream ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putLong(KEY_FETCHED_AT, System.currentTimeMillis())
                .putLong(KEY_VERSION_CODE, versionCode)
                .putBoolean(KEY_FILE_EXISTS, true)
                .apply()
        } catch (e: Exception) {
            Log.e("DevAvatar", "Error guardando avatar", e)
        }
    }

    private fun loadBitmap(file: File): Bitmap? {
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadFromDisk(context: Context): Bitmap? {
        val file = getCacheFile(context)
        return if (file.exists()) loadBitmap(file) else null
    }
}