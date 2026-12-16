package com.bchess.android

import android.app.Activity
import android.os.Bundle
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.bchess.android.data.AppLanguage
import com.bchess.android.data.AppPreferences
import com.bchess.android.data.BtState
import com.bchess.android.data.GameHistoryStore
import com.bchess.android.data.GameRecord
import com.bchess.android.data.HybridEngineManager
import com.bchess.android.data.DeveloperAvatarCache
import com.bchess.android.data.UpdateManager
import com.bchess.android.data.UpdateState
import com.bchess.android.network.TcpBridgeNetwork
import com.bchess.android.data.NetworkMode
import com.bchess.android.data.discoverableIntent
import com.bchess.android.data.requiredPermissions
import com.bchess.android.data.rating.RatingService
import com.bchess.android.ui.GameViewModel
import com.bchess.android.ui.components.SaveGameDialog
import com.bchess.android.ui.components.BroadcastPanelDialog
import com.bchess.android.ui.components.ScreenCutRelayViewerDialog
import com.bchess.android.ui.screens.ConnectionFlowScreen
import com.bchess.android.ui.screens.ConnectionsHubScreen
import com.bchess.android.ui.screens.GameScreen
import com.bchess.android.ui.screens.HomeScreen
import com.bchess.android.ui.screens.InternetMatchScreen
import com.bchess.android.ui.screens.LobbyScreen
import com.bchess.android.ui.screens.PracticeScreen
import com.bchess.android.ui.screens.ReplayScreen
import com.bchess.android.ui.screens.RivalProfileScreen
import com.bchess.android.ui.screens.RoomScreen
import com.bchess.android.ui.screens.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, CONNECT, PROFILE, GAME, SETTINGS, REPLAY, ROOM, PRACTICE, INTERNET, RIVAL_PROFILE, CONEXIONES }

private val NavGold = Color(0xFF00CA02)
private val NavMuted = Color(0xFF8FA3A8)
private val NavBg = Color(0xFF11161C)
private val NavLine = Color(0xFF2A323C)
private val NavActiveBg = Color(0xFF152A20)

/**
 * Boton flotante "Volver a la partida".
 *
 * Es un overlay global: vive en el Box raiz de MainActivity, de modo que
 * aparece sobre cualquier pantalla (Inicio, Ajustes, Perfil, Conexiones...)
 * mientras hay una partida en curso y devuelve al usuario a ella con un toque.
 *
 * - No se muestra cuando ya estamos en la pantalla de la partida.
 * - Solo ocupa su propia superficie: los toques que caen fuera del boton
 *   siguen llegando a la pantalla de debajo, porque no intercepta eventos.
 */
/**
 * Boton global "Volver a la partida" estilo rail de Desktop.
 *
 * En Desktop no hay tarjeta flotante: la vuelta a la partida es el boton
 * "Partida" del rail lateral, en verde (#00ca02) con punto de partida en
 * curso. Aqui, fuera de la pantalla de tablero, se muestra como chip
 * rectangular plano (sin sombra ni redondeo grande) con el mismo verde,
 * punto en vivo y texto en mayusculas, para distinguirse del resto de
 * botones de la app.
 */
@Composable
private fun BackToGameButton(
    visible: Boolean,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = fadeOut(animationSpec = tween(durationMillis = 140))
    ) {
        Row(
            modifier = Modifier
                .background(Color(0xFF0C1210), RoundedCornerShape(2.dp))
                .border(1.dp, accent, RoundedCornerShape(2.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Punto de partida en curso (rail-live-dot de Desktop)
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.dp, Color(0xFF0C1210), CircleShape)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = "VOLVER A LA PARTIDA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = Color.White
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle.uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = accent
                    )
                }
            }
        }
    }
}

class MainActivity : ComponentActivity() {

    private lateinit var vm: GameViewModel
    private lateinit var prefs: AppPreferences

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val granted = results.values.all { it }
        if (!granted) android.util.Log.w("Perms", "Some BT permissions denied: $results")
    }

    private val discoverableLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ ->
        try { vm.bluetooth.hostListen() } catch (_: Exception) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La ventana se encoge con el teclado (los diálogos usan imePadding):
        // el campo de comentario queda siempre visible sobre el teclado.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        prefs = AppPreferences(applicationContext)

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = GameViewModel(applicationContext) as T
        }
        vm = ViewModelProvider(this, factory)[GameViewModel::class.java]
        vm.init()
        requestPermissionsIfNeeded()

        // ELO v2.0: servicio singleton + perfil Room sembrado con el nivel
        // declarado en el onboarding (si el perfil ya está configurado).
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val service = RatingService.getOrCreate(applicationContext)
                if (prefs.profileConfigured) {
                    service.repo.initProfile(prefs.profileName, prefs.seedEloFromDeclaredLevel)
                }
            } catch (e: Exception) {
                Log.w("Rating", "No se pudo inicializar el perfil de rating", e)
            }
        }

        // Al volver del instalador del sistema: si la versión no cambió (el usuario
        // canceló o falló el análisis del paquete), se libera el candado de descarga
        // y se restaura "Actualización disponible" para poder reintentar.
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                UpdateManager.getInstance(applicationContext).onAppResumedAfterInstall()
            }
        })

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF090C10), surface = Color(0xFF121A22), surfaceVariant = Color(0xFF1B242D),
                    primary = Color(0xFFC9B15A), onPrimary = Color(0xFF131313),
                    onBackground = Color(0xFFEFF3F8), onSurface = Color(0xFFEFF3F8),
                    onSurfaceVariant = Color(0xFF9CA8B4), outline = Color(0xFF2C3742)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF0B0D10)),
                    color = Color(0xFF0B0D10)
                ) {
                    ChessApp(vm, prefs, this@MainActivity, permissionLauncher, discoverableLauncher)
                }
            }
        }
    }

    private fun requestPermissionsIfNeeded() {
        val perms = requiredPermissions()
        val toAsk = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (toAsk.isNotEmpty() && Build.VERSION.SDK_INT >= 23) permissionLauncher.launch(toAsk.toTypedArray())
        // No encendemos Bluetooth automáticamente: el usuario decide cuándo
        // activarlo. Así tampoco se dispara el aviso de ubicación/GPS que
        // algunos fabricantes muestran al encender la radio.
    }

    override fun onDestroy() {
        super.onDestroy()
        try { vm.onClearedCleanup() } catch (_: Exception) {}
    }

    @Composable
    fun ChessApp(
        vm: GameViewModel,
        prefs: AppPreferences,
        activity: Activity,
        permissionLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
        discoverableLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
    ) {
        var screen by remember { mutableStateOf(Screen.HOME) }
        var isHostMode by remember { mutableStateOf(false) }
        var profileNextScreen by remember { mutableStateOf(Screen.HOME) }
        var connectReturnScreen by remember { mutableStateOf(Screen.HOME) }
        var replayReturnScreen by remember { mutableStateOf(Screen.HOME) } // Pantalla anterior cuando se abre Replay
        var fullscreen by remember { mutableStateOf(false) }
        var roomTournament by remember { mutableStateOf(false) }
        var internetInitialTab by remember { mutableStateOf("web") }
        var practiceInProgress by remember { mutableStateOf(false) }
        var practiceSetupVisible by remember { mutableStateOf(true) }
        var history by remember { mutableStateOf(GameHistoryStore.load(activity)) }
        var replayRecord by remember { mutableStateOf<GameRecord?>(null) }
        var rivalProfileFromScreen by remember { mutableStateOf<Screen?>(null) }
        var returnToPracticeFromSettings by remember { mutableStateOf(false) }
        var practiceResumeSignal by remember { mutableStateOf(0) }
        var broadcastPanelOpen by remember { mutableStateOf(false) }
        var screenCutRelayOpen by remember { mutableStateOf(false) }
        val updateScope = remember { CoroutineScope(Dispatchers.IO + SupervisorJob()) }

        // Gesto de retroceso (botón atrás / swipe desde el borde):
        // - Durante un juego activo (fullscreen=true + practiceInProgress=true): DESHABILITADO
        //   para evitar salir accidentalmente con el dedo.
        // - Cuando fullscreen=true pero no hay juego: HABILITADO, vuelve al modo normal.
        val canGoBack = !fullscreen || !practiceInProgress
        BackHandler(enabled = canGoBack) {
            fullscreen = false
        }

        LaunchedEffect(screen) { if (screen == Screen.PROFILE) history = GameHistoryStore.load(activity) }

        val ui by vm.ui.collectAsState()

        // Modo inmersivo / bloqueo de gestos del sistema:
        // Cuando hay partida activa (práctica o online) y fullscreen=true,
        // ocultar barra de navegación y barra de estado, y bloquear swipes
        // desde los bordes (gestos de "atrás", "inicio", "recientes").
        DisposableEffect(practiceInProgress, fullscreen, ui.lobby.gameStarted, ui.gameEnd) {
            val window = activity.window
            val decorView = window.decorView
            val gameActive = practiceInProgress || (ui.lobby.gameStarted && ui.gameEnd == null)

            if (gameActive && fullscreen) {
                // Modo inmersivo "sticky": oculta barras y bloquea gestos de borde
                val flags = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
                decorView.systemUiVisibility = flags
                // También mantener la pantalla encendida
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                // Restaurar barras del sistema
                decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            onDispose {
                // Al desmontar: restaurar barras y quitar keep-screen-on
                decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val btState by vm.bluetooth.state.collectAsState()
        val devices by vm.bluetooth.devices.collectAsState()
        val btError by vm.bluetooth.lastError.collectAsState()
        val internetState by vm.internet.state.collectAsState()
        val internetMatchId by vm.internet.currentMatchId.collectAsState()
        val internetError by vm.internet.lastError.collectAsState()
        val tcpState by vm.tcp.state.collectAsState()
        val tcpMatchId by vm.tcp.currentMatchId.collectAsState()
        val tcpError by vm.tcp.lastError.collectAsState()
        val netConnected = btState == BtState.CONNECTED || internetState == BtState.CONNECTED || tcpState == BtState.CONNECTED
        val showEndDialog by vm.showGameEndDialog.collectAsState()
        val pendingSave by vm.pendingSave.collectAsState()
        val remoteProfile by vm.remoteProfile.collectAsState()
        val isEn = prefs.language == AppLanguage.EN
        // Encendido de Bluetooth solo cuando el usuario pulsa una acción.
        var pendingBtAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        val enableBtLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val action = pendingBtAction
            pendingBtAction = null
            if (result.resultCode == Activity.RESULT_OK) action?.invoke()
        }
        val runWithBluetooth: ((() -> Unit) -> Unit) = { action ->
            if (vm.bluetooth.isBluetoothOn()) {
                action()
            } else {
                pendingBtAction = action
                try {
                    enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (_: Exception) {
                    pendingBtAction = null
                }
            }
        }
        val startHostListening: () -> Unit = {
            runWithBluetooth {
                vm.bluetooth.setVisibleDeviceName("B-Chess · ${prefs.profileName} · Anfitrión")
                try {
                    discoverableLauncher.launch(discoverableIntent())
                } catch (_: Exception) {
                    try { vm.bluetooth.hostListen() } catch (_: Exception) {}
                }
            }
        }
        val startGuestScanning: () -> Unit = {
            runWithBluetooth {
                vm.bluetooth.setVisibleDeviceName("B-Chess · ${prefs.profileName} · Invitado")
                vm.bluetooth.startDiscovery()
            }
        }
        val continueFromProfile: () -> Unit = {
            prefs.completeProfile()
            vm.sendProfile() // asegura que el rival reciba nombre + bio + foto
            // ELO v2.0: sembrar perfil Room con el nivel declarado.
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    RatingService.getOrCreate(this@MainActivity).repo.initProfile(
                        prefs.profileName, prefs.seedEloFromDeclaredLevel
                    )
                } catch (_: Exception) {}
            }
            when (profileNextScreen) {
                Screen.ROOM -> {
                    screen = Screen.ROOM
                    if (isHostMode) startHostListening()
                }
                Screen.CONNECT -> {
                    // No encendemos Bluetooth ni iniciamos la búsqueda al
                    // entrar: el usuario pulsa "Activar modo anfitrión" o
                    // "Buscar anfitriones" cuando quiera.
                    screen = Screen.CONNECT
                }
                Screen.GAME -> { screen = Screen.GAME; if (ui.lobby.gameStarted) fullscreen = true }
                Screen.SETTINGS -> screen = Screen.SETTINGS
                Screen.PRACTICE -> screen = Screen.PRACTICE
                else -> screen = Screen.HOME
            }
            profileNextScreen = Screen.HOME
        }

        LaunchedEffect(prefs.soundEnabled, prefs.soundVolume) {
            try { vm.sound.setEnabled(prefs.soundEnabled); vm.sound.setVolume(prefs.soundVolume) } catch (_: Exception) {}
        }
        LaunchedEffect(prefs.soundPack) {
            try { vm.sound.setPack(prefs.soundPack) } catch (_: Exception) {}
        }
        LaunchedEffect(prefs.profileName) { vm.setLocalName(prefs.profileName) }

        LaunchedEffect(fullscreen) {
            try {
                val controller = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                if (fullscreen) {
                    controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            } catch (_: Exception) {}
        }

        LaunchedEffect(btState) {
            if (btState == BtState.CONNECTED) {
                vm.sendHello()
                vm.sendProfile()
                if (ui.lobby.isHost) vm.sendLobbyConfig()
                if (screen == Screen.CONNECT) screen = Screen.ROOM
            }
        }
        // Internet (WebRTC): mismo protocolo de mensajes -> mismo flujo de inicio
        LaunchedEffect(internetState) {
            if (internetState == BtState.CONNECTED) {
                vm.sendHello()
                vm.sendProfile()
                if (ui.lobby.isHost) vm.sendLobbyConfig()
                if (screen == Screen.INTERNET) screen = Screen.ROOM
            }
        }
        // Red local / cross-play PC: mismo protocolo de mensajes -> mismo flujo
        LaunchedEffect(tcpState) {
            if (tcpState == BtState.CONNECTED) {
                vm.sendHello()
                vm.sendProfile()
                if (ui.lobby.isHost) vm.sendLobbyConfig()
                if (screen == Screen.INTERNET) screen = Screen.ROOM
            }
        }
        LaunchedEffect(ui.lobby.gameStarted) {
            if (ui.lobby.gameStarted && (screen == Screen.PROFILE || screen == Screen.ROOM)) {
                fullscreen = true // el tablero debe abrirse grande desde el inicio
                screen = Screen.GAME
            }
        }

        // Mantener pantalla encendida durante la partida
        // Mantener pantalla encendida durante la partida: con FLAG_KEEP_SCREEN_ON
        // (no requiere permiso WAKE_LOCK, a diferencia de los wake locks).
        LaunchedEffect(ui.lobby.gameStarted, ui.gameEnd) {
            val keepOn = ui.lobby.gameStarted && ui.gameEnd == null
            try {
                val attrs = activity.window.attributes
                attrs.flags = if (keepOn) {
                    attrs.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                } else {
                    attrs.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
                }
                activity.window.attributes = attrs
            } catch (e: Exception) {
                Log.e("BChess", "keep screen on failed", e)
            }
        }

        val updateManager = remember { UpdateManager.getInstance(activity) }
        val engineManager = remember { HybridEngineManager(prefs, activity) }
        val updateState by updateManager.updateState.collectAsStateWithLifecycle()
        var dismissedUpdateCode by remember { mutableStateOf<Long?>(null) }
        // Chequeo de actualización y avatar del desarrollador: SOLO al abrir la app.
        // Ambos usan caché local y no hacen peticiones en background con la app cerrada.
        // forceRefresh: al abrir la app se revalida el manifiesto contra la red
        // (gracias al ETag, un 304 no descarga nada), para que una versión recién
        // publicada se detecte INMEDIATAMENTE sin esperar a que caduque la caché.
        LaunchedEffect(true) {
            updateScope.launch { updateManager.checkForUpdate(forceRefresh = true) }
            updateScope.launch { DeveloperAvatarCache.getOrRefresh(activity) }
        }

        // Partida en curso contra otro dispositivo (Bluetooth, P2P o red local).
        val onlineGameActive = ui.lobby.gameStarted && ui.gameEnd == null
        // La partida contra Stockfish sobrevive al paseo por Ajustes: se mantiene
        // montada debajo (oculta) y se desmonta al salir de Ajustes/Práctica.
        // Mantiene la partida contra Stockfish montada al pasar por Ajustes.
        // OJO: solo cuando hay partida REAL detrás. Si se activara siempre en
        // Ajustes, la capa que consume toques se come los gestos y el scroll
        // de Ajustes se queda congelado al llegar al fondo.
        val keepPractice = screen == Screen.PRACTICE ||
            (screen == Screen.SETTINGS && practiceInProgress)
        // El boton global solo aparece si hay partida y no estamos ya en su
        // pantalla (en GAME o en PRACTICE no aporta nada). Para la practica
        // además hace falta que siga montada: si se ha cerrado, ya no hay
        // partida a la que volver.
        val showBackToGame =
            (onlineGameActive && screen != Screen.GAME) ||
                (practiceInProgress && keepPractice && screen != Screen.PRACTICE)
        val backToGameSubtitle = when {
            onlineGameActive -> "Partida en curso"
            practiceInProgress -> "vs Stockfish"
            else -> ""
        }
        val backToGameIcon =
            if (onlineGameActive) Icons.Filled.Link else Icons.Filled.SportsEsports
        val backToGameAccent = Color(0xFF00CA02) // --ok de Desktop (rail "Partida" activo)

        Column(Modifier.fillMaxSize().background(Color(0xFF0B0D10))) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
            // La partida contra Stockfish sobrevive al paseo por Ajustes:
            // se mantiene montada debajo (oculta) y se desmonta al salir de Ajustes/Práctica.
            if (keepPractice) {
                PracticeScreen(
                    engineManager = engineManager,
                    boardTheme = prefs.boardTheme,
                    pieceSet = prefs.pieceSet,
                    showCoordinates = prefs.showCoordinates,
                    moveIndicators = prefs.moveIndicators,
                    checkSignal = prefs.checkSignal,
                    // Práctica: por defecto 10 minutos sin incremento (el reloj
                    // por defecto de Ajustes se sigue usando en los otros modos).
                    // Se puede cambiar dentro de la configuración de la práctica.
                    initialTimeMs = 600_000L,
                    initialIncrementMs = 0L,
                    onBack = {
                        fullscreen = false
                        returnToPracticeFromSettings = false
                        screen = Screen.HOME
                    },
                    onOpenSettings = {
                        fullscreen = false
                        returnToPracticeFromSettings = true
                        screen = Screen.SETTINGS
                    },
                    onOpenStockfishSettings = {
                        fullscreen = false
                        returnToPracticeFromSettings = true
                        screen = Screen.SETTINGS
                    },
                    isFullscreen = fullscreen,
                    onToggleFullscreen = { fullscreen = !fullscreen },
                    prefs = prefs,
                    sound = vm.sound,
                    onReplay = { record ->
                        replayRecord = record
                        replayReturnScreen = Screen.PRACTICE
                        screen = Screen.REPLAY
                    },
                    onGameStateChange = { practiceInProgress = it },
                    onSetupChange = { practiceSetupVisible = it },
                    resumeSignal = practiceResumeSignal
                )
            }
            when (screen) {
                Screen.HOME -> HomeScreen(
                    inSession = netConnected,
                    isGuestSession = netConnected && !ui.lobby.isHost,
                    profileConfigured = prefs.profileConfigured,
                    profileName = prefs.profileName,
                    profilePhotoBase64 = prefs.profilePhotoBase64,
                    clockSummary = if (prefs.defaultTimeMs == 0L) "∞" else "${prefs.defaultTimeMs / 60_000} + ${prefs.defaultIncrementMs / 1_000}",
                    onProfile = {
                        profileNextScreen = Screen.HOME
                        screen = Screen.PROFILE
                    },
                    onPractice = {
                        fullscreen = false
                        if (prefs.profileConfigured) {
                            screen = Screen.PRACTICE
                        } else {
                            profileNextScreen = Screen.PRACTICE
                            screen = Screen.PROFILE
                        }
                    },
                    onOpenConexiones = { screen = Screen.CONEXIONES },
                    remoteName = ui.remoteName,
                    onFinishConnection = {
                        vm.sendDisconnect()
                        screen = Screen.HOME
                    },
                    onExit = {
                        try { vm.sendDisconnect() } catch (_: Exception) { }
                        activity.finishAffinity()
                    },
                )

                Screen.CONNECT -> ConnectionFlowScreen(
                    isHost = isHostMode,
                    state = btState,
                    devices = devices,
                    playerName = ui.localName.ifBlank { prefs.profileName },
                    remoteName = ui.remoteName,
                    error = btError,
                    onListen = startHostListening,
                    onSearch = startGuestScanning,
                    onConnect = { addr -> vm.bluetooth.connectTo(addr) },
                    onBack = { vm.disconnect(); screen = Screen.HOME },
                    onCancel = { vm.disconnect(); screen = Screen.HOME },  // Cancelar conexión/escaneo
                    remoteProfile = remoteProfile,
                    onViewRivalProfile = { rivalProfileFromScreen = Screen.CONNECT; screen = Screen.RIVAL_PROFILE },
                    btVisibleName = { vm.bluetooth.visibleDeviceName() }
                )

                Screen.INTERNET -> InternetMatchScreen(
                    state = internetState,
                    matchId = internetMatchId,
                    playerName = ui.localName.ifBlank { prefs.profileName },
                    error = internetError,
                    onCreateMatch = { customCode ->
                        vm.setNetworkMode(NetworkMode.INTERNET)
                        isHostMode = true
                        vm.setIsHost(true)
                        vm.internet.createMatch(customCode) { /* el código llega vía currentMatchId */ }
                    },
                    onJoinMatch = { code ->
                        vm.setNetworkMode(NetworkMode.INTERNET)
                        isHostMode = false
                        vm.setIsHost(false)
                        vm.internet.joinMatch(code)
                    },
                    onCancelCreate = { vm.internet.cancelCreate() },
                    onCancelJoin = { vm.internet.cancelJoin() },
                    tcpState = tcpState,
                    tcpMatchId = tcpMatchId,
                    tcpError = tcpError,
                    onCreateTcp = { port ->
                        vm.setNetworkMode(NetworkMode.TCP)
                        isHostMode = true
                        vm.setIsHost(true)
                        vm.tcp.createMatch(port.toIntOrNull() ?: TcpBridgeNetwork.DEFAULT_PORT)
                    },
                    onJoinTcp = { ip, port ->
                        vm.setNetworkMode(NetworkMode.TCP)
                        isHostMode = false
                        vm.setIsHost(false)
                        vm.tcp.joinMatch("$ip:${port.ifBlank { TcpBridgeNetwork.DEFAULT_PORT.toString() }}")
                    },
                    // Volver a CONEXIONES en lugar de HOME
                    onBack = { screen = Screen.CONEXIONES },
                    onFinishConnection = {
                        vm.sendDisconnect()
                        screen = Screen.HOME
                    },
                    initialTab = internetInitialTab
                )

                Screen.PROFILE -> LobbyScreen(
                    lobby = ui.lobby, localName = ui.localName, remoteName = ui.remoteName,
                    photoBase64 = prefs.profilePhotoBase64, history = history,
                    strengthPercent = prefs.strengthPercent,
                    profileSetupRequired = !prefs.profileConfigured,
                    profileBio = prefs.profileBio,
                    remoteProfile = remoteProfile,
                    connected = netConnected,
                    onViewRivalProfile = { rivalProfileFromScreen = screen; screen = Screen.RIVAL_PROFILE },
                    continueLabel = when (profileNextScreen) {
                        Screen.HOME -> if (!prefs.profileConfigured) "Guardar perfil y comenzar" else "Guardar cambios"
                        Screen.CONNECT -> "Guardar perfil y conectar"
                        Screen.ROOM -> "Continuar · configurar partida"
                        else -> "Guardar perfil y continuar"
                    },
                    onContinue = continueFromProfile,
                    onNameChange = { prefs.setProfileName(it); vm.setLocalName(it); vm.sendHello(); vm.sendProfile() },
                    onBioChange = { prefs.setProfileBio(it) },
                    onProfileSaved = { vm.sendProfile() },
                    onReplay = { rec -> replayRecord = rec; replayReturnScreen = Screen.PROFILE; screen = Screen.REPLAY },
                    onDeleteGame = { rec -> GameHistoryStore.remove(activity, rec.id); history = GameHistoryStore.load(activity) },
                    onClearHistory = { GameHistoryStore.clear(activity); history = emptyList() },
                    onImportGames = { records ->
                        val imported = GameHistoryStore.importRecords(activity, records)
                        history = GameHistoryStore.load(activity)
                        imported
                    },
                    onPhotoCropped = { prefs.setProfilePhotoBase64(it); vm.sendProfile() },
                    onBack = {
                        screen = profileNextScreen
                        profileNextScreen = Screen.HOME
                    }
                )

                Screen.ROOM -> RoomScreen(
                    lobby = ui.lobby, localName = ui.localName, remoteName = ui.remoteName,
                    localPhotoBase64 = prefs.profilePhotoBase64,
                    remoteProfile = remoteProfile,
                    onViewRivalProfile = { rivalProfileFromScreen = screen; screen = Screen.RIVAL_PROFILE },
                    onTimePick = { timeMs, inc -> vm.setTimeControl(timeMs, inc); if (ui.lobby.isHost) vm.sendLobbyConfig() },
                    onColorPick = { color -> vm.setLocalColor(color) },
                    onRandomColor = { vm.setRandomColor() },
                    startInTournamentMode = roomTournament,
                    isStartingGame = ui.isStartingGame,
                    onConnect = {
                        if (vm.networkMode != NetworkMode.INTERNET) {
                            isHostMode = true
                            vm.setIsHost(true)
                            startHostListening()
                        }
                    },
                    onStartGame = vm::startGameAsHost,
                    onStartTournament = { games -> vm.startTournament(games, ui.lobby.timeMs, ui.lobby.incrementMs) },
                    // Volver a CONEXIONES en lugar de HOME
                    onBack = { screen = Screen.CONEXIONES; roomTournament = false }
                )

                Screen.REPLAY -> {
                    val rec = replayRecord
                    if (rec != null) ReplayScreen(
                        rec,
                        showCoordinates = prefs.showCoordinates,
                        onBackToResult = { screen = replayReturnScreen },
                        onBackToPracticeSetup = { screen = Screen.PRACTICE },
                        activity = this@MainActivity
                    )
                    else LobbyScreen(
                        lobby = ui.lobby, localName = ui.localName, remoteName = ui.remoteName,
                        photoBase64 = prefs.profilePhotoBase64, history = history,
                        strengthPercent = prefs.strengthPercent,
                        remoteProfile = remoteProfile,
                        connected = netConnected,
                        profileBio = prefs.profileBio,
                        onViewRivalProfile = { rivalProfileFromScreen = screen; screen = Screen.RIVAL_PROFILE },
                        continueLabel = "Volver al perfil",
                        onContinue = { screen = Screen.PROFILE },
                        onNameChange = { prefs.setProfileName(it); vm.setLocalName(it); vm.sendHello(); vm.sendProfile() },
                        onBioChange = { prefs.setProfileBio(it) },
                        onProfileSaved = { vm.sendProfile() },
                        onReplay = { rec -> replayRecord = rec; replayReturnScreen = Screen.PROFILE; screen = Screen.REPLAY },
                        onDeleteGame = { r -> GameHistoryStore.remove(activity, r.id); history = GameHistoryStore.load(activity) },
                        onClearHistory = { GameHistoryStore.clear(activity); history = emptyList() },
                        onImportGames = { records ->
                            val imported = GameHistoryStore.importRecords(activity, records)
                            history = GameHistoryStore.load(activity)
                            imported
                        },
                        onPhotoCropped = { prefs.setProfilePhotoBase64(it); vm.sendProfile() },
                        onBack = { screen = connectReturnScreen }
                    )
                }

                Screen.GAME -> GameScreen(
                    ui = ui, isFullscreen = fullscreen, tabletMode = prefs.isTabletMode, boardTheme = prefs.boardTheme,
                    pieceSet = prefs.pieceSet,
                    moveIndicators = prefs.moveIndicators,
                    showCoordinates = prefs.showCoordinates,
                    localPhotoBase64 = prefs.profilePhotoBase64,
                    localNameOverride = prefs.profileName,
                    remoteProfile = remoteProfile,
                    onToggleFullscreen = { fullscreen = !fullscreen },
                    onSquareTap = vm::onSquareTap,
                    onClearSelection = vm::clearSelection,
                    onTogglePause = vm::togglePause,
                    onOfferDraw = vm::offerDraw,
                    onAcceptDraw = { vm.respondDraw(true) },
                    onRejectDraw = { vm.respondDraw(false) },
                    onResign = vm::resign,
                    onPromotion = vm::confirmPromotion,
                    onCancelPromotion = vm::cancelPromotion,
                    onToggleSound = { prefs.setSoundEnabled(!prefs.soundEnabled) },
                    onTogglePremoveMode = vm::togglePremoveMode,
                    onDisconnect = { fullscreen = false; vm.disconnect(); screen = Screen.HOME },
                    onNewGameSame = { vm.requestNewGame("same") },
                    onNewGameRandom = { vm.requestNewGame("random") },
                    onTournamentNext = { vm.requestNewGame("tournament") },
                    onBackToRoom = { vm.backToRoom() },
                    onGameEndDismiss = { vm.dismissEndDialog() },
                    showEndDialog = showEndDialog && pendingSave == null,
                    onViewEndResult = { vm.showEndDialog() },
                    onNewTournament = { roomTournament = true; screen = Screen.ROOM },
                    onViewProfile = { rivalProfileFromScreen = Screen.GAME; screen = Screen.RIVAL_PROFILE },
                    onViewHistory = { screen = Screen.PROFILE },
                    onOpenBroadcast = { broadcastPanelOpen = true },
                    onBackToHome = { fullscreen = false; screen = Screen.HOME },
                    onBackToConnections = { fullscreen = false; screen = Screen.CONEXIONES },
                    onOpenProfile = {
                        fullscreen = false
                        profileNextScreen = Screen.GAME
                        screen = Screen.PROFILE
                    },
                    onOpenSettings = {
                        fullscreen = false
                        screen = Screen.SETTINGS
                    },
                    onReplayPgn = {
                        // Se reproduce la partida recién terminada aunque el
                        // jugador haya decidido no guardarla en el historial.
                        val rec = vm.lastFinishedForReplay()
                            ?: GameHistoryStore.load(activity).firstOrNull()
                        if (rec != null) {
                            replayRecord = rec
                            replayReturnScreen = Screen.CONEXIONES
                            screen = Screen.REPLAY
                        }
                    },
                )

                Screen.SETTINGS -> Box(
                    // Capa que consume toques sobrantes (sólo con partida detrás): no llegan al tablero oculto
                    modifier = if (keepPractice) Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
                            }
                        }
                    } else Modifier
                ) {
                    SettingsScreen(
                    prefs = prefs,
                    gameInProgress = ui.lobby.gameStarted && ui.gameEnd == null,
                    onDisconnectBt = { try { vm.disconnect() } catch (_: Exception) {} },
                    onOpenBtSettings = {
                        try { activity.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) } catch (_: Exception) {}
                    },
                    onExit = { activity.finish() },
                    activity = activity,
                    onBackToPractice = if (returnToPracticeFromSettings || practiceInProgress) {
                        {
                            returnToPracticeFromSettings = false
                            practiceResumeSignal++
                            screen = Screen.PRACTICE
                        }
                    } else {
                        null
                    },
                    onBackToGame = if (ui.lobby.gameStarted && ui.gameEnd == null) {
                        {
                            fullscreen = true
                            screen = Screen.GAME
                        }
                    } else {
                        null
                    },
                    onPreviewSoundPack = { vm.sound.playPreview(it) }
                    )
                }

                Screen.PRACTICE -> Unit

                Screen.CONEXIONES -> ConnectionsHubScreen(
                    connected = netConnected,
                    networkModeName = when (vm.networkMode) {
                        NetworkMode.INTERNET -> "Peer-to-Peer · Internet"
                        NetworkMode.TCP -> "Red local / PC"
                        else -> "Bluetooth"
                    },
                    isHost = ui.lobby.isHost,
                    localName = ui.localName,
                    remoteName = ui.remoteName,
                    remoteProfile = remoteProfile,
                    gameInProgress = ui.lobby.gameStarted && ui.gameEnd == null,
                    lobby = ui.lobby,
                    onViewRivalProfile = { rivalProfileFromScreen = Screen.CONEXIONES; screen = Screen.RIVAL_PROFILE },
                    onConfigureMatch = { screen = Screen.ROOM },
                    onBackToGame = { fullscreen = true; screen = Screen.GAME },
                    onFinishConnection = { vm.sendDisconnect(); screen = Screen.HOME },
                    onCreateMatch = {
                        vm.setNetworkMode(NetworkMode.BT)
                        isHostMode = true
                        vm.setIsHost(true)
                        if (prefs.profileConfigured) {
                            screen = Screen.CONNECT
                            startHostListening()
                        } else {
                            profileNextScreen = Screen.CONNECT
                            screen = Screen.PROFILE
                        }
                    },
                    onSearchMatch = {
                        vm.setNetworkMode(NetworkMode.BT)
                        isHostMode = false
                        vm.setIsHost(false)
                        if (prefs.profileConfigured) {
                            screen = Screen.CONNECT
                            startGuestScanning()
                        } else {
                            profileNextScreen = Screen.CONNECT
                            screen = Screen.PROFILE
                        }
                    },
                    onPlayOnline = {
                        internetInitialTab = "web"
                        vm.setNetworkMode(NetworkMode.INTERNET)
                        screen = Screen.INTERNET
                    },
                    onPlayLan = {
                        internetInitialTab = "lan"
                        screen = Screen.INTERNET
                    },
                    onTournamentHistory = {
                        profileNextScreen = Screen.CONEXIONES
                        screen = Screen.PROFILE
                    },
                    onStartTournament = { kind ->
                        roomTournament = true
                        when (kind) {
                            "p2p" -> {
                                internetInitialTab = "web"
                                vm.setNetworkMode(NetworkMode.INTERNET)
                                if (prefs.profileConfigured) screen = Screen.INTERNET
                                else { profileNextScreen = Screen.INTERNET; screen = Screen.PROFILE }
                            }
                            "lan" -> {
                                internetInitialTab = "lan"
                                if (prefs.profileConfigured) screen = Screen.INTERNET
                                else { profileNextScreen = Screen.INTERNET; screen = Screen.PROFILE }
                            }
                            else -> {
                                vm.setNetworkMode(NetworkMode.BT)
                                isHostMode = true
                                vm.setIsHost(true)
                                if (prefs.profileConfigured) {
                                    screen = Screen.CONNECT
                                    startHostListening()
                                } else {
                                    profileNextScreen = Screen.CONNECT
                                    screen = Screen.PROFILE
                                }
                            }
                        }
                    },
                    onBack = { screen = Screen.HOME }
                )

                Screen.RIVAL_PROFILE -> RivalProfileScreen(
                    profile = remoteProfile?.takeUnless { it.name.isBlank() }
                        ?: com.bchess.android.data.RemoteProfile(name = ui.remoteName.ifBlank { "Rival" }),
                    prefs = prefs,
                    onBack = {
                        screen = rivalProfileFromScreen ?: Screen.HOME
                        rivalProfileFromScreen = null
                    },
                    onReplayGame = { game ->
                        replayRecord = GameRecord(
                            id = "remote-${game.dateMs}-${game.moves}",
                            dateMs = game.dateMs,
                            opponent = game.opponent,
                            result = game.result,
                            localWon = game.won,
                            localColorWhite = game.localColorWhite,
                            timeLabel = game.timeLabel,
                            movesSan = game.movesSan,
                            pgn = game.pgn,
                            finalFen = "",
                            playerName = game.playerName,
                            uciMoves = game.uciMoves
                        )
                        screen = Screen.REPLAY
                    }
                )
            }

            // Boton global "Volver a la partida": overlay flotante sobre
            // cualquier pantalla mientras haya una partida en curso.
            BackToGameButton(
                visible = showBackToGame,
                subtitle = backToGameSubtitle,
                icon = backToGameIcon,
                accent = backToGameAccent,
                onClick = {
                    if (onlineGameActive) {
                        fullscreen = true
                        screen = Screen.GAME
                    } else if (practiceInProgress) {
                        returnToPracticeFromSettings = false
                        practiceResumeSignal++
                        screen = Screen.PRACTICE
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 10.dp)
            )

            }

            if (screen == Screen.HOME || screen == Screen.SETTINGS) {
                UpdateFooter(
                isEn = isEn,
                currentVersion = updateManager.getCurrentVersion(),
                latestVersion = updateManager.getLatestKnownVersion(),
                updateState = updateState,
                isDeferred = dismissedUpdateCode == (updateState as? UpdateState.UpdateAvailable)?.result?.remoteVersion?.versionCode,
                onDefer = { dismissedUpdateCode = it.remoteVersion.versionCode },
                onUpdate = { update ->
                    dismissedUpdateCode = update.remoteVersion.versionCode
                    updateScope.launch {
                        // Descarga el APK universal de la release.
                        val result = updateManager.downloadAndInstall(update)
                        if (result.isFailure) {
                            withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    activity,
                                    "No se pudo instalar la actualización: ${result.exceptionOrNull()?.message ?: "error desconocido"}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            )
            }

            // La barra inferior se oculta SOLO en el tablero (partida/práctica)
            // y en pantalla completa. En el resto de pantallas se mantiene para
            // poder navegar (p. ej. abrir Ajustes).
            val isBoardScreen = screen == Screen.GAME || screen == Screen.PRACTICE
            // La barra inferior se oculta en el tablero real, pero VUELVE a
            // aparecer en la configuración de Stockfish/Práctica (setup),
            // donde no hay tablero y hacen falta los botones de navegación.
            val practiceSetupShown = screen == Screen.PRACTICE && practiceSetupVisible
            if ((!fullscreen || practiceSetupShown) && (!isBoardScreen || practiceSetupShown)) {
                BottomNav(current = if (screen == Screen.REPLAY) Screen.PROFILE else screen, isEn = isEn, gameInProgress = ui.lobby.gameStarted && ui.gameEnd == null, onSelect = { target ->
                    when (target) {
                        Screen.HOME -> {
                            fullscreen = false
                            screen = Screen.HOME
                        }
                        Screen.PROFILE, Screen.REPLAY -> {
                            fullscreen = false
                            profileNextScreen = when (screen) {
                                Screen.ROOM -> Screen.ROOM
                                Screen.CONNECT -> Screen.CONNECT
                                Screen.GAME -> Screen.GAME
                                Screen.SETTINGS -> Screen.SETTINGS
                                else -> Screen.HOME
                            }
                            screen = Screen.PROFILE
                        }
                        Screen.GAME -> {
                            if (ui.lobby.gameStarted && ui.gameEnd == null) {
                                fullscreen = true // vuelve a la partida en grande
                                screen = Screen.GAME
                            } else if (practiceInProgress) {
                                // Partida contra Stockfish en curso: volver a ella
                                fullscreen = false
                                screen = Screen.PRACTICE
                            }
                        }
                        Screen.CONEXIONES -> {
                            fullscreen = false
                            screen = Screen.CONEXIONES
                        }
                        Screen.SETTINGS -> {
                            fullscreen = false
                            screen = Screen.SETTINGS
                        }
                        else -> { /* ROOM not in bottom nav */ }
                    }
                }, gameEnabled = (ui.lobby.gameStarted && ui.gameEnd == null) || practiceInProgress)
            }

            // Cartel sincronizado cuando la conexión se finaliza (por cualquiera de los dos lados)
            // o cuando el rival se desconecta inesperadamente.
            LaunchedEffect(ui.disconnectNotice) {
                if (ui.disconnectNotice != null && screen == Screen.GAME) {
                    fullscreen = false
                    screen = Screen.CONEXIONES
                }
            }
            ui.disconnectNotice?.let { notice ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { vm.clearDisconnectNotice() },
                    confirmButton = {
                        TextButton(onClick = { vm.clearDisconnectNotice() }) {
                            Text("Aceptar", color = Color(0xFF3DDC97), fontWeight = FontWeight.Bold)
                        }
                    },
                    title = { Text("Conexión finalizada", fontWeight = FontWeight.Bold) },
                    text = { Text(notice) }
                )
            }

            // Al terminar una partida se pregunta si guardarla y se permite
            // añadir un comentario que quedará visible en el historial.
            pendingSave?.let { record ->
                SaveGameDialog(
                    record = record,
                    onSave = { note -> vm.confirmPendingSave(note) },
                    onDiscard = { vm.discardPendingSave() }
                )
            }

            // Panel de transmisión/espectador en vivo.
            if (broadcastPanelOpen) {
                BroadcastPanelDialog(
                    ui = ui,
                    onDismiss = { broadcastPanelOpen = false },
                    onStart = { relayUrl, streamId, password, token ->
                        vm.startBroadcast(
                            config = com.bchess.core.broadcast.BroadcastConfig(
                                enabled = true,
                                role = com.bchess.core.broadcast.BroadcastRole.BROADCASTER,
                                targets = setOf(
                                    com.bchess.core.broadcast.BroadcastTarget.MOBILE,
                                    com.bchess.core.broadcast.BroadcastTarget.DESKTOP_EXE,
                                    com.bchess.core.broadcast.BroadcastTarget.DESKTOP_WEB
                                ),
                                password = password.ifBlank { null },
                                maxSpectators = 50,
                                relayUrl = relayUrl,
                                relayToken = token.ifBlank { null }
                            ),
                            streamId = streamId
                        )
                    },
                    onStop = { vm.stopBroadcast("Transmisión detenida") },
                    onJoin = { relayUrl, streamId, password, token ->
                        vm.joinBroadcastAsSpectator(
                            relayUrl = relayUrl,
                            streamId = streamId,
                            password = password.ifBlank { null },
                            token = token.ifBlank { null }
                        )
                    },
                    onOpenScreenCutRelay = { screenCutRelayOpen = true }
                )
            }

            // Visor de ScreenCutRelay (solo lectura de otra transmision).
            if (screenCutRelayOpen) {
                ScreenCutRelayViewerDialog(
                    onDismiss = { screenCutRelayOpen = false }
                )
            }
        }

    }
}

@Composable
private fun UpdateFooter(
    isEn: Boolean,
    currentVersion: com.bchess.android.data.VersionInfo,
    latestVersion: com.bchess.android.data.VersionInfo,
    updateState: UpdateState,
    isDeferred: Boolean,
    onDefer: (com.bchess.android.data.UpdateCheckResult) -> Unit,
    onUpdate: (com.bchess.android.data.UpdateCheckResult) -> Unit
) {
    val available = (updateState as? UpdateState.UpdateAvailable)?.result
    val latest = available?.remoteVersion ?: latestVersion
    
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E242C))
            .border(1.dp, if (available != null) Color(0xFF2DD4BF) else Color(0xFF1E2A34))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isEn) "Actual ${currentVersion.versionName}" else "Ver. ${currentVersion.versionName}", color = Color(0xFF8AA7AD), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            if (available != null) {
                Text(
                    "${if (isEn) "Update" else "Nuevo"} · ${latest.versionName}",
                    color = Color(0xFF5EEAD4),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            } else {
                Text(
                    if (isEn) "Actualizado" else "Al día",
                    color = Color(0xFF8AA7AD),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (available != null && !isDeferred) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    available.releaseName,
                    modifier = Modifier.weight(1f), color = Color(0xFFD6F3EE), fontSize = 10.sp, maxLines = 1
                )
                Button(
                    onClick = { onUpdate(available) },
                    enabled = available.apkUrl != null,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E), contentColor = Color(0xFFEDEEF0)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(if (isEn) "Actualizar" else "Actualizar", color = Color(0xFFF0FDFB), fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                }
                TextButton(onClick = { onDefer(available) }) {
                    Text(if (isEn) "Ahora no" else "Ahora no", color = Color(0xFF8AA7AD), fontSize = 10.sp)
                }
            }
        } else if (available != null && isDeferred) {
            Text(
                if (isEn) "Pospuesto · Ajustes → Actualizaciones" else "Pospuesto",
                color = Color(0xFF5EEAD4), fontSize = 10.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class NavEntry(val screen: Screen, val labelEs: String, val labelEn: String, val icon: ImageVector)

@Composable
private fun BottomNav(current: Screen, isEn: Boolean, gameEnabled: Boolean, gameInProgress: Boolean, onSelect: (Screen) -> Unit) {
    val entries = listOf(
        NavEntry(Screen.HOME, "Inicio", "Home", Icons.Filled.Home),
        NavEntry(Screen.GAME, "Partida", "Game", Icons.Filled.PlayArrow),
        NavEntry(Screen.CONEXIONES, "Conexiones", "Link", Icons.Filled.Link),
        NavEntry(Screen.PROFILE, "Perfil", "Profile", Icons.Filled.Person),
        NavEntry(Screen.SETTINGS, "Ajustes", "Settings", Icons.Filled.Settings)
    )
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(NavLine))
        Row(
            modifier = Modifier.fillMaxWidth().background(NavBg).padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            entries.forEach { entry ->
                val active = current == entry.screen
                val enabled = entry.screen != Screen.GAME || gameEnabled
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (active) NavActiveBg else Color.Transparent)
                        .border(1.dp, if (active) NavGold.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable(enabled = enabled) { onSelect(entry.screen) }
                        .padding(vertical = 7.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val tint = when {
                        active -> NavGold
                        enabled -> NavMuted
                        else -> NavMuted.copy(alpha = 0.35f)
                    }
                    Icon(entry.icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
                    Text(if (isEn) entry.labelEn else entry.labelEs, color = tint, fontSize = 9.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
                    // Indicador de partida en curso solo en la pestaña GAME
                    if (entry.screen == Screen.GAME && gameInProgress) {
                        Box(
                            modifier = Modifier
                                .offset(x = -2.dp, y = -2.dp)
                                .background(Color(0xFFFF6B6B), CircleShape)
                                .padding(1.dp)
                        ) {
                            Text("•", color = Color.White, fontSize = 8.sp)
                        }
                    }
                }
            }
        }
    }
}