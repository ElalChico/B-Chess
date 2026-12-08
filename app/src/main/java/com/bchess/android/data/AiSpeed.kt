package com.bchess.android.data

/**
 * Velocidad de respuesta del motor (cuánto tiempo "piensa" antes de mover).
 *
 * Reutiliza la preferencia heredada `ai_speed` (valores antiguos: "fast",
 * migrados a "normal" en v3). Ahora los valores válidos son
 * INSTANT / FAST / NORMAL / SLOW.
 */
object AiSpeed {
    const val INSTANT = "instant"
    const val FAST = "fast"
    const val NORMAL = "normal"
    const val SLOW = "slow"

    /** Orden de la IU: de menos a más tiempo de cálculo. */
    val ALL = listOf(INSTANT, FAST, NORMAL, SLOW)

    fun isValid(value: String?): Boolean = value != null && value in ALL

    /** Etiqueta corta en español. */
    fun labelEs(id: String): String = when (id) {
        INSTANT -> "Instantáneo"
        FAST -> "Rápido"
        SLOW -> "Lento"
        else -> "Normal"
    }

    /** Etiqueta corta en inglés. */
    fun labelEn(id: String): String = when (id) {
        INSTANT -> "Instant"
        FAST -> "Fast"
        SLOW -> "Slow"
        else -> "Normal"
    }

    /** Descripción breve (ES) de lo que hace cada velocidad. */
    fun descriptionEs(id: String): String = when (id) {
        INSTANT -> "Responde sin pensar (~0,2 s)"
        FAST -> "Menos tiempo de cálculo"
        NORMAL -> "Equilibrado (recomendado)"
        SLOW -> "Más tiempo para pensar, juega mejor"
        else -> "Equilibrado (recomendado)"
    }

    /** Descripción breve (EN). */
    fun descriptionEn(id: String): String = when (id) {
        INSTANT -> "Replies instantly (~0.2 s)"
        FAST -> "Less thinking time"
        NORMAL -> "Balanced (recommended)"
        SLOW -> "More thinking time, plays stronger"
        else -> "Balanced (recommended)"
    }
}
