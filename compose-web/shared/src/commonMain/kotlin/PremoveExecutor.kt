package com.bchess.shared.core

/**
 * Política de la cola de premoves.
 *
 * Un premove es una jugada que se encola mientras el rival piensa (o en modo
 * premove) y se ejecuta en cuanto vuelve a tocarnos. La cola se descarta
 * entera cuando deja de ser válida:
 *  - si la pieza ya no está en su casilla,
 *  - si el primer movimiento ya no es legal (la posición cambió, p. ej.
 *    no resuelve un jaque).
 *
 * NOTA: estar en jaque NO cancela la cola por sí solo. Un premove que captura
 * al atacante o bloquea el jaque ES legal y debe ejecutarse; solo el que no
 * resuelve el jaque resulta ilegal y se descarta (Invalid).
 */
object PremoveExecutor {

    /** Resultado de intentar ejecutar el primer premove de la cola. */
    sealed class Outcome {
        /** No había nada que ejecutar (cola vacía o no es nuestro turno). */
        object Noop : Outcome()

        /** El primer premove ya no es válido: la cola entera se descarta. */
        object Invalid : Outcome()

        /** El motor rechazó el movimiento (no debería ocurrir). */
        object Rejected : Outcome()

        /** El premove se aplicó correctamente. */
        data class Executed(
            val move: Move,
            /** Notación algebraica calculada ANTES de aplicar la jugada. */
            val san: String,
            val remaining: List<Pair<Int, Int>>
        ) : Outcome()
    }

    /**
     * Intenta ejecutar el primer premove de [queue] para [playerColor].
     *
     * IMPORTANTE: si el premove se ejecuta, el motor queda modificado (la
     * jugada se aplica). El llamante debe añadir la jugada al historial.
     */
    fun execute(
        engine: ChessEngine,
        queue: List<Pair<Int, Int>>,
        playerColor: Color
    ): Outcome {
        if (queue.isEmpty()) return Outcome.Noop
        if (engine.sideToMove() != playerColor) return Outcome.Noop

        // Sin caso especial para "estar en jaque": la legalidad la decide
        // legalMovesFor (exige que el rey propio no quede en jaque tras la
        // jugada). Un premove que captura al atacante o bloquea el jaque
        // ES legal y se ejecuta; el que no resuelve el jaque resulta
        // inválido (Outcome.Invalid) y se descarta.
        val (from, to) = queue.first()
        val piece = engine.pieceAt(from) ?: return Outcome.Invalid
        if (piece.color != playerColor) return Outcome.Invalid

        // legalMovesFor: valida contra la posición actual (el premove se
        // comprueba en el momento de ejecutarse, no al encolarlo).
        val legal = engine.legalMovesFor(playerColor, from)
        val move = legal.firstOrNull {
            it.from == from && it.to == to && (it.promotion == null || it.promotion == PieceType.QUEEN)
        } ?: legal.firstOrNull { it.from == from && it.to == to }
            ?: return Outcome.Invalid

        // El SAN se calcula ANTES de aplicar la jugada (después la casilla de
        // origen ya está vacía y la notación se perdería).
        val san = try { engine.toSAN(move) } catch (_: Exception) { "" }
        if (!engine.doMove(move)) return Outcome.Rejected
        return Outcome.Executed(move, san, queue.drop(1))
    }
}

