package com.bchess.android.core

/**
 * Política de la cola de premoves.
 *
 * Un premove es una jugada que se encola mientras el rival piensa (o en modo
 * premove) y se ejecuta en cuanto vuelve a tocarnos. La cola se descarta
 * entera cuando deja de ser válida:
 *  - si nos dejan en jaque (ningún premove encolado es legal),
 *  - si la pieza ya no está en su casilla,
 *  - si el primer movimiento ya no es legal (la posición cambió).
 *
 * Antes solo se quitaba el primer movimiento de la cola y el resto quedaba
 * colgado sin poder ejecutarse nunca.
 */
object PremoveExecutor {

    /** Resultado de intentar ejecutar el primer premove de la cola. */
    sealed class Outcome {
        /** No había nada que ejecutar (cola vacía o no es nuestro turno). */
        object Noop : Outcome()

        /** Estábamos en jaque: la cola entera se descarta. */
        object InCheck : Outcome()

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

        // En jaque solo son legales las jugadas que resuelven el jaque, así que
        // los premoves encolados son inválidos: se descartan todos.
        if (engine.isInCheck(playerColor)) return Outcome.InCheck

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
