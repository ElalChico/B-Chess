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
 *  - Descargar siempre el APK universal publicado en la release, que vale
 *    para cualquier dispositivo (no hay APKs separados por ABI).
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
}
