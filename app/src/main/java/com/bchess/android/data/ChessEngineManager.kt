package com.bchess.android.data

import com.bchess.android.core.BoardSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Interfaz común para gestores de motor de ajedrez (local, cloud, híbrido).
 * Permite que [PracticeScreen] acepte cualquier implementación.
 */
interface ChessEngineManager {
    /** Estado de instalación/disponibilidad del motor. */
    val installState: StateFlow<EngineInstallState>

    /** True si el motor está listo para usar. */
    fun isInstalled(): Boolean

    /** Detiene el motor (libera recursos, cancela peticiones). */
    fun stop()

    /**
     * Obtiene la mejor jugada para una lista de movimientos UCI (historial).
     * @param moves Historial de jugadas en formato UCI.
     * @param strengthPercent Nivel de fuerza 0-100.
     * @param speed Velocidad: "instant" | "fast" | "normal" | "slow".
     * @return Mejor jugada en UCI, o "" si falla.
     */
    suspend fun bestMove(moves: List<String>, strengthPercent: Int, speed: String = AiSpeed.NORMAL): String

    /**
     * Obtiene la mejor jugada para una posición concreta (snapshot).
     * Vía preferida: evita reconstruir la posición desde el historial.
     * @param state Posición actual del tablero.
     * @param strengthPercent Nivel de fuerza 0-100.
     * @param speed Velocidad: "instant" | "fast" | "normal" | "slow".
     * @return Mejor jugada en UCI, o "" si falla.
     */
    suspend fun bestMoveFromSnapshot(state: BoardSnapshot, strengthPercent: Int, speed: String = AiSpeed.NORMAL): String
}