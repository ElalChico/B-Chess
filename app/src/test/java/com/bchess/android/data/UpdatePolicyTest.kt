package com.bchess.android.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de la política de actualización.
 *
 * Comprueban lo que garantiza que las actualizaciones lleguen a TODO el mundo
 * sin depender del límite de 60 peticiones/hora por IP de la API de GitHub:
 *  - el manifiesto (sin cuota) manda y se cachea,
 *  - la API de respaldo solo se llama de vez en cuando.
 */
class UpdatePolicyTest {

    private val now = 1_700_000_000_000L

    // ---------- Caché del manifiesto ----------

    @Test
    fun `manifiesto cacheado reciente se usa sin red`() {
        assertTrue(UpdatePolicy.useCachedManifest(now, now - 60_000L, "{}"))
    }

    @Test
    fun `manifiesto cacheado viejo no se usa`() {
        assertFalse(
            UpdatePolicy.useCachedManifest(
                now,
                now - UpdatePolicy.MANIFEST_TTL_MS - 1L,
                "{}"
            )
        )
    }

    @Test
    fun `manifiesto vacio no se usa aunque sea reciente`() {
        assertFalse(UpdatePolicy.useCachedManifest(now, now, ""))
    }

    // ---------- Respaldo a la API ----------

    @Test
    fun `la api se puede llamar si nunca se ha intentado`() {
        assertTrue(UpdatePolicy.canCallApiFallback(now, 0L))
    }

    @Test
    fun `la api no se puede llamar antes de 30 minutos`() {
        assertFalse(UpdatePolicy.canCallApiFallback(now, now - 10 * 60_000L))
    }

    @Test
    fun `la api se puede llamar pasados 30 minutos`() {
        assertTrue(
            UpdatePolicy.canCallApiFallback(
                now,
                now - UpdatePolicy.API_MIN_INTERVAL_MS - 1L
            )
        )
    }

    @Test
    fun `el respaldo de la api esta acotado a 2 peticiones por hora`() {
        // Con el intervalo de 30 min, en una hora caben como máximo 2 peticiones.
        val attempts = mutableListOf<Long>()
        var last = 0L
        // Simula 12 comprobaciones (una cada 5 min) durante 1 hora.
        for (i in 0..11) {
            val t = now - (11 - i) * 5 * 60_000L
            if (UpdatePolicy.canCallApiFallback(t, last)) {
                attempts.add(t)
                last = t
            }
        }
        assertTrue("No debe pasar de 2 peticiones por hora: ${attempts.size}", attempts.size <= 2)
    }
}
