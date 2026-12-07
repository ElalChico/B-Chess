package com.bchess.shared.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesKey
import androidx.datastore.preferences.rx.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.bchess.shared.RatingEngine
import com.bchess.shared.StatsCalculator
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.sharingStarted
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/**
 * Implementación Android de PlatformStorage usando SharedPreferences (síncrono)
 * y DataStore (asíncrono/observable).
 */
actual class PlatformStorage(private val scope: String) {

    private val prefs: SharedPreferences
    private val gson = Gson()

    init {
        val ctx = PlatformAndroidContext.context
            ?: throw IllegalStateException("PlatformAndroidContext.context not initialized")
        prefs = ctx.getSharedPreferences("bchess_$scope", Context.MODE_PRIVATE)
    }

    actual fun <T> get(key: String, defaultValue: T, json: Json = Json): T {
        val str = prefs.getString(key, null)
        return if (str != null) {
            try {
                json.decodeFromString(defaultValue.getClass().kotlin, str)
            } catch (_: Exception) {
                defaultValue
            }
        } else defaultValue
    }

    actual fun <T> put(key: String, value: T, json: Json = Json) {
        val str = json.encodeToString(value)
        prefs.edit().putString(key, str).apply()
    }

    actual fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    actual fun clear() {
        prefs.edit().clear().apply()
    }

    actual fun keys(): Set<String> = prefs.all.keys

    actual fun observeString(key: String): StateFlow<String?> {
        val flow = MutableStateFlow(prefs.getString(key, null))
        // SharedPreferences no es observable nativamente; usar DataStore para eso
        return flow
    }

    actual fun observeBoolean(key: String): StateFlow<Boolean> {
        return MutableStateFlow(prefs.getBoolean(key, false))
    }

    actual fun observeInt(key: String): StateFlow<Int> {
        return MutableStateFlow(prefs.getInt(key, 0))
    }

    actual fun observeLong(key: String): StateFlow<Long> {
        return MutableStateFlow(prefs.getLong(key, 0L))
    }
}

actual object PlatformStorageFactory {
    actual fun create(scope: String): PlatformStorage = PlatformStorage(scope)
}

/**
 * Contexto estático para acceder a la Application desde commonMain.
 */
object PlatformAndroidContext {
    @Suppress("UNUSED_PARAMETER")
    var context: Context? = null
        private set

    fun init(ctx: Context) {
        context = ctx.applicationContext
    }
}

/**
 * Motor local Android - usa el LocalChessEngine existente (minimax puro Kotlin).
 * Para Web se usará Stockfish WASM.
 */
actual class LocalEngine {

    private val engine = com.bchess.android.data.LocalChessEngine()

    actual suspend fun bestMove(fen: String, strengthPercent: Int): String {
        return withContext(Dispatchers.Default) {
            engine.bestMoveFromFen(fen, strengthPercent)
        }
    }

    actual suspend fun bestMoveFromMoves(moves: List<String>, strengthPercent: Int): String {
        return withContext(Dispatchers.Default) {
            engine.bestMove(moves, strengthPercent)
        }
    }

    actual fun isReady(): Boolean = engine.isInstalled()

    actual fun stop() {
        engine.stop()
    }
}

/**
 * Implementación Android de P2P usando Bluetooth + WebRTC + Firebase.
 * Nota: Esta es una versión simplificada; la implementación completa está en el app module.
 */
actual interface P2PNetwork {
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

actual sealed class P2PState {
    actual data class Connected(val remoteName: String) : P2PState()
    actual object Disconnected : P2PState()
    actual data class Connecting(val stage: String) : P2PState()
    actual data class Error(val message: String) : P2PState()
}

actual interface Signaling {
    actual suspend fun sendSignal(type: String, payload: String)
    actual suspend fun waitForSignal(): String
}

/**
 * Cámara Android usando CameraX + ZXing.
 */
actual interface CameraManager {
    actual suspend fun startScanner(onQrCode: (String) -> Unit): Boolean
    actual fun stopScanner()
    actual val isScanning: StateFlow<Boolean>
}

/**
 * Sonido Android usando SoundPool / MediaPlayer.
 */
actual interface SoundPlayer {
    actual suspend fun play(soundType: SoundType)
    actual fun setEnabled(enabled: Boolean)
    actual fun setVolume(volume: Int)
    actual fun release()
}

actual enum class SoundType {
    actual MOVE, CAPTURE, CHECK, CHECKMATE, DRAW, VICTORY, DEFEAT, LOW_TIME, PREMOVE, ERROR, NOTIFICATION
}

/**
 * Crypto Android usando SecureRandom + UUID.
 */
actual object PlatformCrypto {
    actual fun randomUUID(): String = java.util.UUID.randomUUID().toString()

    actual fun generateSecureRandom(bytes: Int): ByteArray {
        val array = ByteArray(bytes)
        java.security.SecureRandom().nextBytes(array)
        return array
    }
}

/**
 * Reloj del sistema Android.
 */
actual object PlatformClock {
    actual fun currentTimeMillis(): Long = System.currentTimeMillis()
    actual fun nanoTime(): Long = System.nanoTime()
}

/**
 * Ciclo de vida Android usando ProcessLifecycleOwner.
 */
actual interface AppLifecycle {
    actual val isActive: StateFlow<Boolean>
    actual fun onPause()
    actual fun onResume()
    actual fun onDestroy()
}

actual object AppConfig {
    actual val versionName: String
        get() = PlatformAndroidContext.context?.packageManager?.getPackageInfo(
            PlatformAndroidContext.context!!.packageName, 0
        )?.versionName ?: "1.0.0"

    actual val versionCode: Int
        get() = PlatformAndroidContext.context?.packageManager?.getPackageInfo(
            PlatformAndroidContext.context!!.packageName, 0
        )?.versionCode ?: 1

    actual val isDebug: Boolean
        get() = PlatformAndroidContext.context?.applicationInfo?.flags?.let {
            (it and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } ?: false

    actual val firebaseDatabaseUrl: String?
        get() = "https://bchess-default-rtdb.firebaseio.com"

    actual val signalingServerUrl: String
        get() = "wss://bchess-signaling.fly.dev"
}