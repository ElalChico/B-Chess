package com.bchess.android.data

import android.util.Log
import com.bchess.android.core.BoardSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manager híbrido: prioriza Stockfish API (nube) y hace fallback automático al motor local.
 *
 * Expone la misma interfaz que [LocalChessEngine] para que [PracticeScreen] no cambie.
 * - Si [prefs.engineType] == CLOUD: intenta CloudStockfishEngine; si falla (timeout, red, error),
 *   cae a LocalChessEngine transparente.
 * - Si [prefs.engineType] == LOCAL: usa solo LocalChessEngine.
 *
 * El estado de instalación combina ambos: READY si al menos uno está listo.
 */
class HybridEngineManager(
    private val prefs: AppPreferences,
    private val context: android.content.Context
) : ChessEngineManager {

    private val localEngine = LocalChessEngine.getInstance(context)
    private val cloudEngine = CloudStockfishEngine()
    private val _installState = MutableStateFlow<EngineInstallState>(EngineInstallState.Idle)

    override val installState: StateFlow<EngineInstallState> = _installState

    private val scopeJob = Job()
    private val scope = CoroutineScope(Dispatchers.Main + scopeJob)

    init {
        // Combina estados: READY si cualquiera está listo
        scope.launch {
            combine(localEngine.installState, cloudEngine.installState) { local, cloud ->
                when {
                    local == EngineInstallState.Ready || cloud == EngineInstallState.Ready -> EngineInstallState.Ready
                    local is EngineInstallState.Error -> local
                    cloud is EngineInstallState.Error -> cloud
                    else -> EngineInstallState.Idle
                }
            }.collect { _installState.value = it }
        }
    }

    /** True si al menos uno de los dos motores está disponible. */
    override fun isInstalled(): Boolean = localEngine.isInstalled() || cloudEngine.isInstalled()

    /** Detiene ambos motores (no-op en local, por si cloud tiene conexiones abiertas). */
    override fun stop() {
        localEngine.stop()
        cloudEngine.stop()
        scopeJob.cancel()
    }

    /**
     * Pide la mejor jugada: intenta Cloud primero (si está seleccionado), si falla cae a Local.
     * Si el usuario eligió LOCAL, va directo a Local.
     */
    override suspend fun bestMoveFromSnapshot(
        state: BoardSnapshot,
        strengthPercent: Int,
        speed: String
    ): String = withContext(Dispatchers.Default) {
        val engineType = prefs.engineType

        if (engineType == AppPreferences.EngineType.CLOUD) {
            // Intento Cloud con timeout controlado
            val cloudMove = try {
                kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    cloudEngine.bestMoveFromSnapshot(state, strengthPercent, speed)
                }
            } catch (_: Exception) {
                null
            }

            if (cloudMove != null && cloudMove.isNotBlank()) {
                return@withContext cloudMove
            }
            // Fallback silencioso a Local
            Log.d("HybridEngine", "Cloud falló/timeout → fallback a Local")
        }

        // Local (siempre disponible, sin binarios)
        return@withContext localEngine.bestMoveFromSnapshot(state, strengthPercent, speed)
    }

    /** Variante por historial de movimientos (para compatibilidad). */
    override suspend fun bestMove(moves: List<String>, strengthPercent: Int, speed: String): String {
        val engineType = prefs.engineType
        if (engineType == AppPreferences.EngineType.CLOUD) {
            val cloudMove = try {
                kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    cloudEngine.bestMove(moves, strengthPercent, speed)
                }
            } catch (_: Exception) { null }
            if (cloudMove != null && cloudMove.isNotBlank()) return cloudMove
            Log.d("HybridEngine", "Cloud falló/timeout → fallback a Local")
        }
        return localEngine.bestMove(moves, strengthPercent, speed)
    }

    companion object {
        private const val TAG = "HybridEngine"
        private fun Log.d(tag: String, msg: String) = android.util.Log.d(tag, msg)
    }
}