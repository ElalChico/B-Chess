package com.bchess.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/**
 * Interfaz expect para almacenamiento persistente multiplataforma.
 * Android usa SharedPreferences + Room, Web usa localStorage + IndexedDB.
 */
expect class PlatformStorage(private val scope: String) {

    fun <T> get(key: String, defaultValue: T, json: Json = Json): T
    fun <T> put(key: String, value: T, json: Json = Json)
    fun remove(key: String)
    fun clear()
    fun keys(): Set<String>
    fun observeString(key: String): StateFlow<String?>
    fun observeBoolean(key: String): StateFlow<Boolean>
    fun observeInt(key: String): StateFlow<Int>
    fun observeLong(key: String): StateFlow<Long>
}

/**
 * Fábrica para crear instancias de almacenamiento.
 */
expect object PlatformStorageFactory {
    fun create(scope: String): PlatformStorage
}

/**
 * Interfaz expect para el motor de ajedrez local.
 * Android usa LocalChessEngine (minimax puro Kotlin), Web usa Stockfish WASM.
 */
expect class LocalEngine {
    suspend fun bestMove(fen: String, strengthPercent: Int): String
    suspend fun bestMoveFromMoves(moves: List<String>, strengthPercent: Int): String
    fun isReady(): Boolean
    fun stop()
}

/**
 * Interfaz expect para red P2P (WebRTC).
 */
expect interface P2PNetwork {
    val state: StateFlow<P2PState>
    val incomingOffer: StateFlow<String?>
    val connected: StateFlow<Boolean>
    val error: StateFlow<String?>
    val remoteName: StateFlow<String?>
    suspend fun createOffer(): String
    suspend fun setRemoteOffer(offer: String)
    suspend fun setRemoteAnswer(answer: String)
    suspend fun addIceCandidate(candidate: String)
    suspend fun sendMove(move: String)
    suspend fun sendMessage(type: String, payload: String)
    suspend fun disconnect()
    suspend fun startHost(signaling: Signaling)
    suspend fun join(signaling: Signaling, code: String)
}

expect sealed class P2PState {
    data class Connected(val remoteName: String) : P2PState()
    object Disconnected : P2PState()
    data class Connecting(val stage: String) : P2PState()
    data class Error(val message: String) : P2PState()
}

expect interface Signaling {
    suspend fun sendSignal(type: String, payload: String)
    suspend fun waitForSignal(): String
}

/**
 * Interfaz expect para cámara (QR).
 */
expect interface CameraManager {
    suspend fun startScanner(onQrCode: (String) -> Unit): Boolean
    fun stopScanner()
    val isScanning: StateFlow<Boolean>
}

/**
 * Interfaz expect para sonido.
 */
expect interface SoundPlayer {
    suspend fun play(soundType: SoundType)
    fun setEnabled(enabled: Boolean)
    fun setVolume(volume: Int) // 0-100
    fun release()
}

expect enum class SoundType {
    MOVE, CAPTURE, CHECK, CHECKMATE, DRAW, VICTORY, DEFEAT, LOW_TIME, PREMOVE, ERROR, NOTIFICATION
}

/**
 * Interfaz expect para UUID/crypto.
 */
expect object PlatformCrypto {
    fun randomUUID(): String
    fun generateSecureRandom(bytes: Int): ByteArray
}

/**
 * Interfaz expect para reloj del sistema.
 */
expect object PlatformClock {
    fun currentTimeMillis(): Long
    fun nanoTime(): Long
}

/**
 * Interfaz expect para ciclo de vida de la app.
 */
expect interface AppLifecycle {
    val isActive: StateFlow<Boolean>
    fun onPause()
    fun onResume()
    fun onDestroy()
}

/**
 * Configuración de la app (expect para que cada plataforma la lea de su fuente).
 */
expect object AppConfig {
    val versionName: String
    val versionCode: Int
    val isDebug: Boolean
    val firebaseDatabaseUrl: String?
    val signalingServerUrl: String
}