package com.bchess.shared.platform

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.w3c.dom.Storage
import kotlin.browser.window
import kotlin.js.unsafeCast
import kotlin.uuid.Uuid

/**
 * Implementación Web de PlatformStorage usando localStorage (síncrono)
 * e IndexedDB (asíncrono, para grandes volúmenes).
 */
actual class PlatformStorage(private val scope: String) {

    private val storage: Storage = window.localStorage
    private val prefix = "bchess_$scope_"
    private val observers = mutableMapOf<String, MutableStateFlow<Any?>>()

    private fun fullKey(key: String) = "$prefix$key"

    actual fun <T> get(key: String, defaultValue: T, json: Json = Json): T {
        val str = storage.getItem(fullKey(key))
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
        storage.setItem(fullKey(key), str)
        // Notificar observadores
        observers[fullKey(key)]?.value = str
    }

    actual fun remove(key: String) {
        storage.removeItem(fullKey(key))
        observers[fullKey(key)]?.value = null
    }

    actual fun clear() {
        val keysToRemove = mutableListOf<String>()
        for (i in 0 until storage.length) {
            val key = storage.key(i) ?: continue
            if (key.startsWith(prefix)) keysToRemove.add(key)
        }
        keysToRemove.forEach { storage.removeItem(it) }
        observers.keys.filter { it.startsWith(prefix) }.forEach { observers[it]?.value = null }
    }

    actual fun keys(): Set<String> {
        val result = mutableSetOf<String>()
        for (i in 0 until storage.length) {
            val key = storage.key(i) ?: continue
            if (key.startsWith(prefix)) result.add(key.substring(prefix.length))
        }
        return result
    }

    actual fun observeString(key: String): StateFlow<String?> {
        val fullKey = fullKey(key)
        return observers.getOrPut(fullKey) {
            MutableStateFlow(storage.getItem(fullKey)).also { flow ->
                // Escuchar cambios de localStorage en otras pestañas
                window.addEventListener("storage") { event: StorageEvent ->
                    if (event.key == fullKey) {
                        flow.value = event.newValue
                    }
                }
            }.asStateFlow()
        } as StateFlow<String?>
    }

    actual fun observeBoolean(key: String): StateFlow<Boolean> {
        return observeString(key).map { it?.toBoolean() ?: false }
    }

    actual fun observeInt(key: String): StateFlow<Int> {
        return observeString(key).map { it?.toIntOrNull() ?: 0 }
    }

    actual fun observeLong(key: String): StateFlow<Long> {
        return observeString(key).map { it?.toLongOrNull() ?: 0L }
    }
}

actual object PlatformStorageFactory {
    actual fun create(scope: String): PlatformStorage = PlatformStorage(scope)
}

/**
 * Motor local Web - usa Stockfish WASM cargado en un Web Worker.
 */
actual class LocalEngine {

    private var worker: Worker? = null
    private var pendingRequests = mutableMapOf<Int, Channel<String>>()
    private var requestId = 0
    private var _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady

    init {
        initWorker()
    }

    private fun initWorker() {
        try {
            // El worker se genera en compile time y se incluye en el bundle
            worker = Worker(URL("stockfish-worker.js", window.location.href))
            worker?.onmessage = { event ->
                val data = event.data as Map<*, *>
                val id = data["id"] as Int
                val response = data["response"] as String?
                val ready = data["ready"] as Boolean?
                
                if (ready == true) {
                    _isReady.value = true
                } else if (id != 0) {
                    pendingRequests[id]?.send(response ?: "")
                    pendingRequests.remove(id)
                }
            }
            worker?.onerror = { _isReady.value = false }
        } catch (e: Exception) {
            console.error("Failed to init Stockfish worker: $e")
        }
    }

    actual suspend fun bestMove(fen: String, strengthPercent: Int): String {
        return withContext(kotlinx.coroutines.Dispatchers.Default) {
            requestEngine("bestmove_fen", mapOf("fen" to fen, "strength" to strengthPercent))
        }
    }

    actual suspend fun bestMoveFromMoves(moves: List<String>, strengthPercent: Int): String {
        return withContext(kotlinx.coroutines.Dispatchers.Default) {
            requestEngine("bestmove_moves", mapOf("moves" to moves, "strength" to strengthPercent))
        }
    }

    private suspend fun requestEngine(method: String, params: Map<String, Any>): String {
        val id = (++requestId)
        val channel = Channel<String>(1)
        pendingRequests[id] = channel
        
        worker?.postMessage(mapOf(
            "id" to id,
            "method" to method,
            "params" to params
        ))
        
        return channel.receive()
    }

    actual fun isReady(): Boolean = _isReady.value

    actual fun stop() {
        worker?.terminate()
        worker = null
        _isReady.value = false
    }
}

actual object PlatformStorageFactory {
    actual fun create(scope: String): PlatformStorage = PlatformStorage(scope)
}

/**
 * Red P2P Web usando WebRTC DataChannels + Firebase/Signaling.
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
 * Cámara Web usando MediaDevices API + jsQR / BarcodeDetector.
 */
actual interface CameraManager {
    private var stream: MediaStream? = null
    private var videoElement: HTMLVideoElement? = null
    private var scanning = false
    private val _isScanning = MutableStateFlow(false)
    
    actual val isScanning: StateFlow<Boolean> = _isScanning

    actual suspend fun startScanner(onQrCode: (String) -> Unit): Boolean {
        return suspendCancellableCoroutine { cont ->
            try {
                val constraints = mapOf(
                    "video" to mapOf(
                        "facingMode" to "environment",
                        "width" to mapOf("ideal" to 1280),
                        "height" to mapOf("ideal" to 720)
                    )
                )
                val promise = navigator.mediaDevices.getUserMedia(constraints)
                
                promise.then { mediaStream ->
                    stream = mediaStream
                    val video = window.document.createElement("video") as HTMLVideoElement
                    video.srcObject = mediaStream
                    video.setAttribute("playsinline", "true")
                    video.play()
                    videoElement = video
                    scanning = true
                    _isScanning.value = true
                    
                    // Loop de escaneo
                    fun scanLoop() {
                        if (!scanning) return
                        if (video.readyState === HTMLVideoElement.HAVE_ENOUGH_DATA) {
                            val canvas = window.document.createElement("canvas") as HTMLCanvasElement
                            canvas.width = video.videoWidth
                            canvas.height = video.videoHeight
                            val ctx = canvas.getContext("2d") as CanvasRenderingContext2D
                            ctx.drawImage(video, 0, 0, canvas.width, canvas.height)
                            val imageData = ctx.getImageData(0, 0, canvas.width, canvas.height)
                            
                            // Usar BarcodeDetector API nativa si está disponible
                            try {
                                val detector = window.BarcodeDetector(mapOf("formats" to listOf("qr_code")))
                                detector.detect(imageData).then { barcodes ->
                                    if (barcodes.isNotEmpty()) {
                                        scanning = false
                                        _isScanning.value = false
                                        stopScanner()
                                        cont.resume(barcodes[0].rawValue)
                                        return@then
                                    }
                                    window.requestAnimationFrame(::scanLoop)
                                }.catch { _ ->
                                    // Fallback a jsQR si BarcodeDetector falla
                                    window.requestAnimationFrame(::scanLoop)
                                }
                            } catch (_: Exception) {
                                // Fallback a jsQR
                                window.requestAnimationFrame(::scanLoop)
                            }
                        } else {
                            window.requestAnimationFrame(::scanLoop)
                        }
                    }
                    window.requestAnimationFrame(::scanLoop)
                    
                    cont.invokeOnCancellation { stopScanner() }
                }.catch { e: Exception ->
                    _isScanning.value = false
                    cont.resumeWithException(e)
                }
            } catch (e: Exception) {
                cont.resumeWithException(e)
            }
        }
    }

    actual fun stopScanner() {
        scanning = false
        _isScanning.value = false
        stream?.getTracks()?.forEach { it.stop() }
        stream = null
        videoElement = null
    }
}

actual object CameraManager {
    actual suspend fun startScanner(onQrCode: (String) -> Unit): Boolean {
        return CameraManagerImpl().startScanner(onQrCode)
    }
    actual fun stopScanner() = CameraManagerImpl().stopScanner()
    actual val isScanning: StateFlow<Boolean> = CameraManagerImpl()._isScanning.asStateFlow()
}

private class CameraManagerImpl : CameraManager {
    override suspend fun startScanner(onQrCode: (String) -> Unit): Boolean = this.startScanner(onQrCode)
    override fun stopScanner() = this.stopScanner()
    override val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
}

/**
 * Sonido Web usando Web Audio API.
 */
actual interface SoundPlayer {
    private val audioContext = window.AudioContext()
    private val enabled = MutableStateFlow(true)
    private val volume = MutableStateFlow(1.0)
    private val buffers = mutableMapOf<SoundType, AudioBuffer>()

    init {
        loadSounds()
    }

    private fun loadSounds() {
        val soundUrls = mapOf(
            SoundType.MOVE to "sounds/move.mp3",
            SoundType.CAPTURE to "sounds/capture.mp3",
            SoundType.CHECK to "sounds/check.mp3",
            SoundType.CHECKMATE to "sounds/checkmate.mp3",
            SoundType.DRAW to "sounds/draw.mp3",
            SoundType.VICTORY to "sounds/victory.mp3",
            SoundType.DEFEAT to "sounds/defeat.mp3",
            SoundType.LOW_TIME to "sounds/lowtime.mp3",
            SoundType.PREMOVE to "sounds/premove.mp3",
            SoundType.ERROR to "sounds/error.mp3",
            SoundType.NOTIFICATION to "sounds/notification.mp3"
        )
        
        soundUrls.forEach { (type, url) ->
            fetch(url).then { response -> response.arrayBuffer() }.then { arrayBuffer ->
                audioContext.decodeAudioData(arrayBuffer).then { buffer ->
                    buffers[type] = buffer
                }
            }
        }
    }

    actual suspend fun play(soundType: SoundType) {
        if (!enabled.value) return
        val buffer = buffers[soundType] ?: return
        val source = audioContext.createBufferSource()
        source.buffer = buffer
        val gainNode = audioContext.createGain()
        gainNode.gain.value = volume.value
        source.connect(gainNode)
        gainNode.connect(audioContext.destination)
        source.start(0)
    }

    actual fun setEnabled(enabled: Boolean) {
        this.enabled.value = enabled
    }

    actual fun setVolume(volume: Int) {
        this.volume.value = (volume / 100.0).coerceIn(0.0, 1.0)
    }

    actual fun release() {
        audioContext.close()
    }
}

actual enum class SoundType {
    actual MOVE, CAPTURE, CHECK, CHECKMATE, DRAW, VICTORY, DEFEAT, LOW_TIME, PREMOVE, ERROR, NOTIFICATION
}

/**
 * Crypto Web usando Web Crypto API + UUID v4.
 */
actual object PlatformCrypto {
    actual fun randomUUID(): String = Uuid.randomUuid().toString()

    actual fun generateSecureRandom(bytes: Int): ByteArray {
        val array = ByteArray(bytes)
        val crypto = window.crypto
        crypto.getRandomValues(array)
        return array
    }
}

/**
 * Reloj del sistema Web.
 */
actual object PlatformClock {
    actual fun currentTimeMillis(): Long = (window.performance.now() + window.performance.timeOrigin).toLong()
    actual fun nanoTime(): Long = (window.performance.now() * 1_000_000).toLong()
}

/**
 * Ciclo de vida Web usando visibilitychange / pagehide.
 */
actual interface AppLifecycle {
    private val _isActive = MutableStateFlow(true)
    
    init {
        window.addEventListener("visibilitychange") {
            _isActive.value = window.document.visibilityState == "visible"
        }
        window.addEventListener("pagehide") { _isActive.value = false }
        window.addEventListener("pageshow") { _isActive.value = true }
    }

    actual val isActive: StateFlow<Boolean> = _isActive

    actual fun onPause() { /* Web no tiene pause explícito */ }
    actual fun onResume() { /* Web no tiene resume explícito */ }
    actual fun onDestroy() { /* Cleanup si necesario */ }
}

actual object AppConfig {
    actual val versionName: String = "1.0.0-web"
    actual val versionCode: Int = 1000000
    actual val isDebug: Boolean = true
    actual val firebaseDatabaseUrl: String? = "https://bchess-default-rtdb.firebaseio.com"
    actual val signalingServerUrl: String = "wss://bchess-signaling.fly.dev"
}