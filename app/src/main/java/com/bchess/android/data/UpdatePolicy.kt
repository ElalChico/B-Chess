package com.bchess.android.data

/**
 * Política de actualización de la app (lógica pura, sin dependencias de Android).
 *
 * Objetivos:
 *  - Que las actualizaciones lleguen SIEMPRE, incluso con muchas personas
 *    conectadas a la misma IP (empresas, WiFi público, NAT de operador).
 *  - No depender de la API de GitHub (60 peticiones/hora por IP sin token):
 *    la fuente principal es el manifiesto estático de GitHub Pages (CDN, sin
 *    cuota). La API es solo el respaldo y con un intervalo mínimo.
 *  - Minimizar el tráfico: el manifiesto se cachea y se revalida con ETag
 *    (respuestas 304 sin cuerpo).
 *  - Descargar el APK más pequeño posible para el dispositivo: se publica un
 *    APK por ABI y la app elige el suyo; si no hay, usa el universal.
 */
object UpdatePolicy {

    /** Caché local del manifiesto: 15 minutos (no hace falta revalidar antes). */
    const val MANIFEST_TTL_MS = 15L * 60L * 1000L

    /**
     * Intervalo mínimo entre llamadas a la API de GitHub (respaldo).
     * 30 minutos = como máximo 2 peticiones/hora/dispositivo, muy por debajo
     * del límite de 60/hora por IP que comparten todos los usuarios de una
     * misma red.
     */
    const val API_MIN_INTERVAL_MS = 30L * 60L * 1000L

    /** Cada cuánto se permite una comprobación automática (1 hora). */
    const val AUTO_CHECK_INTERVAL_MS = 60L * 60L * 1000L

    /**
     * ¿Sirve la copia local del manifiesto sin tocar la red?
     */
    fun useCachedManifest(nowMs: Long, lastCheckedMs: Long, cachedJson: String): Boolean =
        cachedJson.isNotBlank() && nowMs - lastCheckedMs < MANIFEST_TTL_MS

    /**
     * ¿Se puede llamar ya a la API de GitHub como respaldo?
     * Si aún no se ha intentado nunca (lastApiAttemptMs = 0) → true.
     */
    fun canCallApiFallback(nowMs: Long, lastApiAttemptMs: Long): Boolean =
        lastApiAttemptMs <= 0L || nowMs - lastApiAttemptMs >= API_MIN_INTERVAL_MS

    /**
     * ¿Toca hacer una comprobación automática?
     */
    fun shouldAutoCheck(nowMs: Long, lastAutoCheckMs: Long): Boolean =
        nowMs - lastAutoCheckMs >= AUTO_CHECK_INTERVAL_MS

    /**
     * Elige el APK que debe descargar el dispositivo.
     *
     * @param supportedAbis ABIs del dispositivo, ordenadas por preferencia
     *        (la primera es la preferida). Típicamente: arm64-v8a, armeabi-v7a...
     * @param abiApks APKs publicados por ABI (clave = ABI, p. ej. "arm64-v8a").
     * @param universal APK universal (respaldo siempre disponible).
     *
     * Devuelve null solo si no hay ningún APK utilizable.
     */
    fun selectApk(
        supportedAbis: List<String>,
        abiApks: Map<String, ApkAsset>,
        universal: ApkAsset?
    ): ApkAsset? {
        for (abi in supportedAbis) {
            val asset = abiApks[abi]
            if (asset != null && asset.url.isNotBlank()) return asset
        }
        return universal?.takeIf { it.url.isNotBlank() }
    }
}

/**
 * Asset descargable de una release (un APK concreto con su tamaño y su hash).
 */
data class ApkAsset(
    val url: String,
    val size: Long = 0L,
    val sha256: String? = null
)
