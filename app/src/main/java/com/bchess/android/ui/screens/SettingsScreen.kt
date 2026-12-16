package com.bchess.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.bchess.android.data.AppLanguage
import com.bchess.android.data.AppPreferences
import com.bchess.android.data.BackupManager
import com.bchess.android.data.BoardTheme
import com.bchess.android.data.LastMoveColor
import com.bchess.android.data.PieceSet
import com.bchess.android.data.UpdateManager
import com.bchess.android.data.UpdateState
import com.bchess.android.data.UpdateCheckResult
import com.bchess.android.data.export.BchessExport
import com.bchess.android.data.rating.RatingService
import com.bchess.android.core.ChessEngine
import com.bchess.android.core.Color as ChessColor
import com.bchess.android.ui.components.BoardSelection
import com.bchess.android.ui.components.BoardThemeGridSelector
import com.bchess.android.ui.components.ChessBoard
import com.bchess.android.ui.components.PieceSetDial
import com.bchess.android.ui.screens.RatingFromProfile
import com.bchess.android.ui.screens.RatingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import androidx.compose.material3.TextFieldDefaults

private val Bg = Color(0xFF000000)
private val Card = Color(0xFF0A0A0B)
private val Card2 = Color(0xFF101012)
private val Line = Color(0xFF1D1E21)
private val Line2 = Color(0xFF2B2C31)
private val Text1 = Color(0xFFE6E6E6)
private val Muted = Color(0xFF9AA0AB)
private val Gold = Color(0xFFCFA64F)
private val Green = Color(0xFF2FD36F)
private val UpdateAccent = Color(0xFF2DD4BF)
private val UpdateAccentLight = Color(0xFF5EEAD4)
private val UpdatePanel = Color(0xFF12262E)
private val UpdatePanelDeep = Color(0xFF0F242C)
private val Shape = RoundedCornerShape(2.dp)  // Botones cuadrados (panel grande)
private val Pill = RoundedCornerShape(999.dp)  // botón redondo completo

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    gameInProgress: Boolean = false,
    onDisconnectBt: () -> Unit = {},
    onOpenBtSettings: () -> Unit = {},
    onExit: () -> Unit = {},
    activity: Activity? = null,
    onBackToPractice: (() -> Unit)? = null,
    onBackToGame: (() -> Unit)? = null,
    onPreviewSoundPack: (com.bchess.android.data.SoundPack) -> Unit = {}
) {
    val isEn = prefs.language == AppLanguage.EN
    fun t(es: String, en: String) = if (isEn) en else es
    
    val context = LocalContext.current
    val updateManager = remember { UpdateManager.getInstance(context) }
    val updateState: com.bchess.android.data.UpdateState by updateManager.updateState.collectAsStateWithLifecycle()
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // ---- Copia de seguridad (perfil + historial + ajustes) ----
    var backupStatus by remember { mutableStateOf("") }
    var showMigration by remember { mutableStateOf(false) }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupStatus = withContext(Dispatchers.IO) {
                    runCatching {
                        val payload = BackupManager.exportJson(context, prefs)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("No se pudo escribir el archivo")
                        "Copia guardada. Guárdala fuera del móvil antes de desinstalar."
                    }.getOrElse { "No se pudo guardar la copia: ${it.message ?: "error"}" }
                }
            }
        }
    }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupStatus = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalStateException("No se pudo leer el archivo")
                        BackupManager.importJson(context, prefs, json).message
                    }.getOrElse { "No se pudo importar la copia: ${it.message ?: "error"}" }
                }
            }
        }
    }

    // Detección de actualización en tiempo real mientras Ajustes está abierto:
    // chequeo inmediato al entrar y uno silencioso cada 90 s hasta salir.
    LaunchedEffect(Unit) {
        updateManager.checkForUpdate(quiet = true)
        while (true) {
            kotlinx.coroutines.delay(90_000)
            updateManager.checkForUpdate(quiet = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("Ajustes", "Settings"),
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Text1,
                modifier = Modifier.weight(1f)
            )
        }
        Text(t("Todo se guarda al instante en este móvil.", "Everything saves instantly on this phone."), color = Muted, fontSize = 11.5.sp)

        // ===== GRUPO: INTERFAZ Y TABLERO =====
        GroupHeader(t("INTERFAZ Y TABLERO", "INTERFACE & BOARD"), accent = Color(0xFF5B9DF9))

        // ============ IDIOMA ============
        Section(t("IDIOMA", "LANGUAGE"))
        SectionBody {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val sel = prefs.language == lang
                    Chip(lang.label, sel, Modifier.weight(1f)) { prefs.setLanguage(lang) }
                }
            }
        }

        // ============ TABLERO ============
        Section(t("TABLERO", "BOARD"))
        SectionBody {
            // Vista previa en vivo: limitada para no ocupar toda la pantalla en tablet
            val previewSnapshot = remember { ChessEngine().startingPosition() }
            Column(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ChessBoard(
                    snapshot = previewSnapshot,
                    perspective = ChessColor.WHITE,
                    selection = BoardSelection(null),
                    onSquareTap = { },
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    theme = prefs.boardTheme,
                    pieceSet = prefs.pieceSet,
                    showMoveIndicators = false,
                    showCoordinates = false,
                    interactionEnabled = false
                )
                Text(t("Vista previa", "Preview"), color = Muted, fontSize = 9.sp)
            }
            // Conjunto de piezas
            Text(t("Conjunto de piezas", "Piece set"), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            PieceSetDial(
                selected = prefs.pieceSet,
                isEn = isEn,
                onSelect = { set -> prefs.setPieceSet(set) }
            )
            // Tema
            Text(t("Tema", "Theme"), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            BoardThemeGridSelector(
                selected = prefs.boardTheme,
                isEn = isEn,
                onSelect = { theme -> prefs.setBoardTheme(theme) }
            )
            ToggleRow(
                t("Indicadores de movimiento", "Move indicators"),
                t("Puntos y anillos con las jugadas legales", "Dots and rings with legal moves"),
                prefs.moveIndicators
            ) { prefs.setMoveIndicators(it) }
            ToggleRow(
                t("Coordenadas del tablero", "Board coordinates"),
                t("Letras y números en los bordes (a-h, 1-8)", "Letters and numbers on the edges (a-h, 1-8)"),
                prefs.showCoordinates
            ) { prefs.setShowCoordinates(it) }
            ToggleRow(
                t("Señal de jaque (rey en rojo)", "Check signal (red king)"),
                t("Solo en jaque o jaque mate", "Only on check or checkmate"),
                prefs.checkSignal
            ) { prefs.setCheckSignal(it) }
            ToggleRow(
                t("Modo premove", "Premove mode"),
                t("Activa el premove en todas las partidas (botón PREMOVE)", "Enable premove in every match (PREMOVE button)"),
                prefs.premoveEnabled
            ) { prefs.setPremoveEnabled(it) }
            ToggleRow(
                t("Cancelar solo la jugada imposible", "Cancel only the impossible move"),
                t("Si una jugada premeditada deja de ser legal, se descarta solo esa; el resto de la cola sigue en orden en los turnos siguientes, tras la jugada del rival. Desactivado cancela toda la cola al fallar una. El jaque que resuelve el premove se ejecuta siempre; clic fuera cancela.", "If a premoved move becomes illegal, only that one is discarded; the rest of the queue still plays in order on following turns, after the opponent's move. Off clears the whole queue when one fails. Check-resolving premoves always play; tap outside cancels."),
                prefs.premoveCancelPartial
            ) { prefs.setPremoveCancelPartial(it) }
            // Paleta de color para el resaltado del último movimiento
            Text(t("Color del último movimiento", "Last move color"), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            LastMoveColorPalette(
                selected = prefs.lastMoveColor,
                isEn = isEn,
                onSelect = { color -> prefs.setLastMoveColor(color) }
            )
        }

        // ===== GRUPO: SONIDO Y VIBRACIÓN =====
        GroupHeader(t("SONIDO Y VIBRACIÓN", "SOUND & VIBRATION"), accent = Color(0xFFB79CFF))

        // ============ SONIDOS ============
        Section(t("SONIDOS", "SOUND"))
        SectionBody {
            ToggleRow(
                t("Sonidos activados", "Sound enabled"),
                t("Sonidos estándar: movimientos, capturas, jaque y mate", "Standard sound set: moves, captures, check and mate"),
                prefs.soundEnabled
            ) { prefs.setSoundEnabled(it) }
            if (prefs.soundEnabled) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(t("Volumen", "Volume"), color = Text1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("${prefs.soundVolume}%", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Slider(
                    value = prefs.soundVolume.toFloat(),
                    onValueChange = { prefs.setSoundVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Line2)
                )
            }
            // Paquete de sonidos con vista previa
            Text(t("Paquete de sonidos", "Sound pack"), color = Text1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.bchess.android.data.SoundPack.entries.forEach { pack ->
                    val selected = prefs.soundPack == pack
                    val packLabel = when (pack) {
                        com.bchess.android.data.SoundPack.LICHESS -> t("Lichess", "Lichess")
                        com.bchess.android.data.SoundPack.GM3000 -> t("GM-3000", "GM-3000")
                        com.bchess.android.data.SoundPack.CLASSIC -> t("Clásico · Retro", "Classic · Retro")
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) Color(0xFF26200F) else Card2, RoundedCornerShape(12.dp))
                            .border(1.dp, if (selected) Gold else Line2, RoundedCornerShape(12.dp))
                            .clickable { prefs.setSoundPack(pack) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            packLabel,
                            color = if (selected) Gold else Text1,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        TextButton(
                            onClick = { onPreviewSoundPack(pack) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = if (selected) Gold else Muted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    t("Vista previa", "Preview"),
                                    color = if (selected) Gold else Muted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // ============ VIBRACIÓN ============
        Section(t("VIBRACIÓN", "VIBRATION"))
        SectionBody {
            ToggleRow(
                t("Vibrar en jaque", "Vibrate on check"),
                t("Vibra cuando tu rey está en jaque", "Vibrate when your king is in check"),
                prefs.vibrateOnCheck
            ) { prefs.setVibrateOnCheck(it) }
            ToggleRow(
                t("Vibrar en mi turno", "Vibrate on my turn"),
                t("Vibra cuando te toca mover", "Vibrate when it's your turn to move"),
                prefs.vibrateOnMyTurn
            ) { prefs.setVibrateOnMyTurn(it) }
        }

        // ===== GRUPO: PARTIDA =====
        GroupHeader(t("PARTIDA", "GAME"), accent = Color(0xFF2FD36F))

        // ============ RELOJ POR DEFECTO ============
        Section(t("RELOJ POR DEFECTO", "DEFAULT CLOCK"))
        SectionBody {
            // Advertencia: no se pueden cambiar ajustes cruciales mientras hay una partida en curso
            if (gameInProgress) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2A1A0F), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFFF6B6B), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("!", color = Color(0xFFFF6B6B), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(
                            if (isEn) "Warning: Cannot change clock during game" else "¡Advertencia!: No se puede cambiar el reloj durante la partida",
                            color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold, fontSize = 11.sp
                        )
                    }
                }
            }
            var stMin by remember { mutableIntStateOf((if (prefs.defaultTimeMs > 0) prefs.defaultTimeMs / 60000 else 5).toInt().coerceIn(1, 120)) }
            var stInc by remember { mutableIntStateOf((prefs.defaultIncrementMs / 1000).toInt().coerceIn(0, 30)) }
            // Deshabilitar steppers si hay partida en curso
            val stepperEnabled = if (gameInProgress) false else true
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stepper(t("Minutos", "Minutes"), stMin, 1, 120, Modifier.weight(1f), enabled = stepperEnabled) { v ->
                    stMin = v; prefs.setDefaultTime(v * 60_000L, stInc * 1000L)
                }
                Stepper(t("Incremento (s)", "Increment (s)"), stInc, 0, 30, Modifier.weight(1f), enabled = stepperEnabled) { v ->
                    stInc = v; prefs.setDefaultTime(stMin * 60_000L, v * 1000L)
                }
            }
            Text(
                t("Se usa al crear una sala si no eliges otro. 1–120 min · 0–30 s de incremento.",
                  "Used when hosting a room if none is picked. 1–120 min · 0–30 s increment."),
                color = Muted, fontSize = 11.sp, lineHeight = 15.sp
            )
        }

        // ============ STOCKFISH (PRÁCTICA) ============
        Section(t("STOCKFISH (PRÁCTICA)", "STOCKFISH (PRACTICE)"))
        SectionBody {
            // --- Tipo de motor: Cloud (API) vs Local ---
            Text(t("Motor de análisis", "Analysis engine"), color = Text1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.bchess.android.data.AppPreferences.EngineType.entries.forEach { type ->
                    val sel = prefs.engineType == type
                    val label = if (isEn) type.labelEn else type.labelEs
                    Chip(label, sel, Modifier.weight(1f)) { prefs.setEngineType(type) }
                }
            }
            Text(
                t(
                    "Nube: Stockfish real en servidor (más fuerte, requiere internet). Local: motor integrado (offline, siempre disponible).",
                    "Cloud: real Stockfish on server (stronger, needs internet). Local: built-in engine (offline, always available)."
                ),
                color = Muted, fontSize = 10.sp, lineHeight = 14.sp
            )

            var strength by remember { mutableIntStateOf(prefs.strengthPercent) }
            val levelName = com.bchess.android.data.strengthLevelName(strength, isEn)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        t("Nivel de dificultad", "Difficulty level"),
                        color = Text1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$strength% · $levelName",
                        color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
                androidx.compose.material3.Slider(
                    modifier = Modifier.fillMaxWidth(),
                    value = strength.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { strength = it.toInt(); prefs.setStrengthPercent(strength) },
                    steps = 100,
                    enabled = true,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Gold,
                        activeTrackColor = Gold,
                        inactiveTrackColor = Line2
                    )
                )
                // Etiquetas de referencia
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(t("Principiante (0%)", "Beginner (0%)"), color = Muted, fontSize = 9.sp)
                    Text(t("Intermedio (50%)", "Intermediate (50%)"), color = Muted, fontSize = 9.sp)
                    Text(t("Muy difícil (100%)", "Very hard (100%)"), color = Muted, fontSize = 9.sp)
                }
                // Velocidad de respuesta del motor
                Text(
                    t("Velocidad de respuesta", "Response speed"),
                    color = Text1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
                Text(
                    when (prefs.aiSpeed) {
                        com.bchess.android.data.AiSpeed.INSTANT -> t("instantánea: el motor responde al instante", "Instant: the engine replies at once")
                        com.bchess.android.data.AiSpeed.FAST -> t("rápida: la mitad de tiempo de cálculo", "Fast: half the thinking time")
                        com.bchess.android.data.AiSpeed.SLOW -> t("lenta: el doble de tiempo para pensar", "Slow: twice the thinking time")
                        else -> t("normal: equilibrio entre rapidez y fuerza", "Normal: balance of speed and strength")
                    },
                    color = Muted, fontSize = 11.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    com.bchess.android.data.AiSpeed.ALL.forEach { id ->
                        val sel = prefs.aiSpeed == id
                        val label = when (id) {
                            com.bchess.android.data.AiSpeed.INSTANT -> t("Instantáneo", "Instant")
                            com.bchess.android.data.AiSpeed.FAST -> t("Rápido", "Fast")
                            com.bchess.android.data.AiSpeed.SLOW -> t("Lento", "Slow")
                            else -> t("Normal", "Normal")
                        }
                        Chip(label, sel, Modifier.weight(1f)) { prefs.setAiSpeed(id) }
                    }
                }
                ToggleRow(
                    t("Progresión automática", "Auto progression"),
                    t("Sube el nivel tras ganar X partidas", "Raise level after winning X games"),
                    prefs.progressiveLevel
                ) { prefs.setProgressiveLevel(it) }
                Text(
                    t(
                        "0% = aleatorio · 25% = casual · 50% = club · 75% = fuerte · 100% = experto. Cambios surten efecto en la siguiente partida.",
                        "0% = random · 25% = casual · 50% = club · 75% = strong · 100% = expert. Changes take effect in the next game."
                    ),
                    color = Muted, fontSize = 10.sp, lineHeight = 14.sp
                )
            }
        }

        // ============ MODOS DE VISTA ============
        Section(t("MODOS DE VISTA", "VIEW MODES"))
        SectionBody {
            ToggleRow(
                t("Modo tablet (pantalla dividida)", "Tablet mode (split screen)"),
                t("Tablero a la izquierda y relojes/historial a la derecha, también en vertical", "Board on the left, clocks/history on the right, even in portrait"),
                prefs.isTabletMode
            ) { prefs.setTabletMode(it) }
        }

        // ===== GRUPO: RED Y PRIVACIDAD =====
        GroupHeader(t("RED Y PRIVACIDAD", "NETWORK & PRIVACY"), accent = Color(0xFF22D3EE))

        // ============ PRIVACIDAD Y COMPARTIR ============
        Section(t("COMPARTIR CON EL RIVAL", "SHARING WITH OPPONENT"))
        SectionBody {
            ToggleRow(
                t("Foto de perfil", "Profile photo"),
                t("Tu rival verá tu avatar", "Opponent sees your avatar"),
                prefs.privacy.sharePhoto
            ) { prefs.setPrivacy(prefs.privacy.copy(sharePhoto = it)) }
            ToggleRow(
                t("Historial", "History"),
                t("Partidas recientes y resultados", "Recent games and results"),
                prefs.privacy.shareHistory
            ) { prefs.setPrivacy(prefs.privacy.copy(shareHistory = it)) }
            ToggleRow(
                t("PGN", "PGN"),
                t("Permitir revisar tus partidas", "Allow reviewing your games"),
                prefs.privacy.sharePgn
            ) { prefs.setPrivacy(prefs.privacy.copy(sharePgn = it)) }
        }

        // ============ CONEXIÓN BLUETOOTH ============
        Section(t("CONEXIÓN BLUETOOTH", "BLUETOOTH CONNECTION"))
        SectionBody {
            ActionRow(
                title = t("Liberar conexión", "Release connection"),
                subtitle = t("Cierra el socket Bluetooth de esta app", "Closes this app's Bluetooth socket"),
                danger = true,
                onClick = onDisconnectBt
            )
            ActionRow(
                title = t("Ajustes BT del sistema", "System BT settings"),
                subtitle = t("Desvincula o apaga el Bluetooth en Android", "Unpair or turn Bluetooth off in Android"),
                onClick = onOpenBtSettings
            )
        }

        // ===== GRUPO: CUENTA Y DATOS =====
        GroupHeader(t("CUENTA Y DATOS", "ACCOUNT & DATA"), accent = Color(0xFFF2B33D))

        // ============ ELO v2.0 — RATING Y CUENTA ============
        EloSection(
            prefs = prefs,
            scope = scope,
            activity = activity
        )

        // ============ COPIA DE SEGURIDAD ============
        // Permite desinstalar y reinstalar sin perder perfil, foto, historial ni ajustes.
        Section(t("COPIA DE SEGURIDAD", "BACKUP"))
        SectionBody {
            // Panel profesional (no lista): tarjetas-botón con acciones claras.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(36.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp)).border(1.dp, Line2, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Backup,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(t("Datos y recuperación", "Data & recovery"), color = Text1, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            t("Perfil, foto, historial, ajustes. Desinstala y restaura sin perder nada.", "Profile, photo, history, settings. Uninstall and restore without losing anything."),
                            color = Muted, fontSize = 11.sp, lineHeight = 15.sp
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupActionCard(
                        title = t("Exportar datos", "Export data"),
                        subtitle = t("Copiar datos a un archivo", "Copy data to a file"),
                        icon = androidx.compose.material.icons.Icons.Default.UploadFile,
                        accent = Gold,
                        modifier = Modifier.weight(1f),
                        onClick = { exportBackup.launch(BackupManager.suggestedFileName()) }
                    )
                    BackupActionCard(
                        title = t("Restaurar app", "Restore app"),
                        subtitle = t("Importar copia hecha", "Import existing backup"),
                        icon = androidx.compose.material.icons.Icons.Default.Restore,
                        accent = Green,
                        modifier = Modifier.weight(1f),
                        onClick = { importBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    )
                }

                BackupActionCard(
                    title = t("Migrar datos a otro móvil (QR)", "Migrate data to another phone (QR)"),
                    subtitle = t("Escanea QR y transfiere historial por Wi-Fi local.", "Scan QR and transfer history over local Wi-Fi."),
                    icon = androidx.compose.material.icons.Icons.Default.QrCodeScanner,
                    accent = Color(0xFF5B9DF9),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showMigration = true }
                )

                if (backupStatus.isNotBlank()) {
                    Box(
                        Modifier.fillMaxWidth().background(Color(0xFF12241B), RoundedCornerShape(8.dp)).border(1.dp, Green.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(10.dp)
                    ) {
                        Text(backupStatus, color = Green, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ===== GRUPO: APLICACIÓN =====
        GroupHeader(t("APLICACIÓN", "APP"), accent = Color(0xFFF472B6))

        // ============ ACTUALIZACIONES ============
        Section(t("ACTUALIZACIONES", "UPDATES"))
        SectionBody {
            UpdateSection(
                updateState = updateState,
                updateManager = updateManager,
                activity = activity,
                isChecking = checking,
                isDownloading = downloading,
                onCheckClick = { scope.launch { updateManager.checkForUpdate() } },
                onDownloadClick = { downloading = true },
                onExportBackup = { exportBackup.launch(BackupManager.suggestedFileName()) },
                onImportBackup = { importBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                onOpenReleasesClick = { activity?.let { updateManager.openReleasesPage(it) } },
                onOpenRepoClick = { activity?.let { updateManager.openRepoPage(it) } },
                translate = { es, en -> t(es, en) },
                scope = scope,
                onResetFlags = { checking = false; downloading = false }
            )
        }

        // ============ APLICACIÓN ============
        Section(t("APLICACIÓN", "APP"))
        SectionBody {
            if (onBackToGame != null && !gameInProgress) {
                ActionRow(
                    title = t("Volver a la partida", "Back to game"),
                    subtitle = t("Reanuda la partida en curso contra el rival", "Resume the ongoing game with your opponent"),
                    onClick = onBackToGame
                )
            }
            if (onBackToPractice != null && !gameInProgress) {
                ActionRow(
                    title = t("Volver a la partida (VS IA)", "Back to the game (vs AI)"),
                    subtitle = t("Vuelve al tablero sin perder la partida en curso", "Return to the board without losing the current game"),
                    onClick = onBackToPractice
                )
            }
            ActionRow(
                title = t("Cerrar aplicación", "Exit app"),
                subtitle = t("Termina la sesión y cierra B-Chess", "Ends the session and closes B-Chess"),
                danger = true,
                onClick = onExit
            )
            Text(
                "B-Chess ${updateManager.getCurrentVersion().versionName} · Stockfish · ${t("conexión SPP segura", "secure SPP link")}",
                color = Muted, fontSize = 10.sp
            )
        }

        // ==== BADGE DE VERSIÓN (configuración) ====
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val versionUpToDate = updateState is UpdateState.UpToDate
            Box(
                Modifier
                    .size(24.dp)
                    .background(if (versionUpToDate) Color(0xFF14241D) else Color(0xFF241414), CircleShape)
                    .border(1.dp, if (versionUpToDate) Color(0xFF4CAF50) else Color(0xFFE53935), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (versionUpToDate) "✓" else "✗",
                    color = if (versionUpToDate) Color(0xFF4CAF50) else Color(0xFFE53935),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                if (versionUpToDate) "Versión al día" else "Actualización disponible",
                color = if (versionUpToDate) Color(0xFF4CAF50) else Color(0xFFE53935),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showMigration) {
        DataMigrationDialog(prefs = prefs, onClose = { showMigration = false })
    }
}

/** Cabecera de grupo temático: banda grande y cuadrada que agrupa secciones. */
@Composable
private fun GroupHeader(title: String, accent: Color = Gold) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 2.dp)
            .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
            .border(1.dp, Line2, RoundedCornerShape(2.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.width(6.dp).height(28.dp).background(accent, RoundedCornerShape(2.dp)))
        Text(
            title,
            color = Text1,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.4.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 18.dp, start = 2.dp, bottom = 8.dp))
}

@Composable
private fun SectionBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card, Shape)
            .border(1.dp, Line, Shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val chipShape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .background(if (selected) Green.copy(alpha = 0.15f) else Card2, chipShape)
            .border(1.dp, if (selected) Green else Line2, chipShape)
            .clickable { onClick() }
            .padding(vertical = 16.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) Green else Text1, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card2, Shape)
            .border(1.dp, Line, Shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Text1, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Green, checkedTrackColor = Green.copy(alpha = 0.3f))
        )
    }
}

@Composable
private fun BackupActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconShape = RoundedCornerShape(2.dp)
    Column(
        modifier = modifier
            .background(Card2, Shape)
            .border(1.dp, Line2, Shape)
            .clickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(44.dp).background(Color(0xFF151C25), iconShape).border(1.dp, accent.copy(alpha = 0.35f), iconShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ActionRow(
    title: String, subtitle: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card2, Shape)
            .border(1.dp, if (danger) Color(0xFF3A2222) else Line, Shape)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) Color(0xFFFF9B9B) else Gold, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text("→", color = if (danger) Color(0xFFFF9B9B) else Gold, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (Int) -> Unit) {
    Column(modifier.background(Card2, Shape).border(1.dp, Line, Shape).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = if (enabled) Muted else Muted.copy(alpha = 0.4f), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallBtn("−", enabled) { if (value > min) onChange(value - 1) }
            Text("$value", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = if (enabled) Text1 else Text1.copy(alpha = 0.4f))
            SmallBtn("+", enabled) { if (value < max) onChange(value + 1) }
        }
    }
}

@Composable
private fun SmallBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).background(Color(0xFF10151C), RoundedCornerShape(2.dp)).border(1.dp, Line2, RoundedCornerShape(2.dp)).clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (enabled) Text1 else Text1.copy(alpha = 0.35f), fontWeight = FontWeight.Bold, fontSize = 20.sp) }
}

@Composable
private fun UpdateSection(
    updateState: com.bchess.android.data.UpdateState,
    updateManager: com.bchess.android.data.UpdateManager,
    activity: Activity?,
    isChecking: Boolean,
    isDownloading: Boolean,
    onCheckClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenReleasesClick: () -> Unit,
    onOpenRepoClick: () -> Unit,
    translate: (String, String) -> String,
    scope: CoroutineScope,
    onResetFlags: () -> Unit
) {
    val currentVersion = updateManager.getCurrentVersion()
    // Diagnostico del canal de actualizacion: que origen respondio y que
    // fallo en el resto. Si el canal esta roto, se ve aqui al instante.
    val manifestDiagnostics by updateManager.manifestDiagnostics.collectAsStateWithLifecycle()
    val latestVersion = when (updateState) {
        is UpdateState.UpdateAvailable -> updateState.result.remoteVersion.versionName
        UpdateState.UpToDate -> currentVersion.versionName
        else -> updateManager.getLatestKnownVersion().versionName
    }
    
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Versión actual
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(translate("Versión actual", "Current version"), color = Muted, fontSize = 12.sp)
            Text(currentVersion.versionName, color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(translate("Última versión", "Latest version"), color = Muted, fontSize = 12.sp)
            Text(latestVersion, color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }

        // Estado del canal de actualizacion (diagnostico). Si el manifiesto no
        // responde, se ve aqui que host falla: no hace falta mirar los logs.
        val diagHost = manifestDiagnostics.sourceHost
        val diagErrors = manifestDiagnostics.errors
        if (diagHost.isNotBlank() || diagErrors.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    translate("Canal de actualización", "Update channel"),
                    color = Muted,
                    fontSize = 12.sp
                )
                Column(horizontalAlignment = Alignment.End) {
                    if (diagHost.isNotBlank()) {
                        Text(
                            "$diagHost ✓",
                            color = Green,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            translate("sin respuesta", "no response"),
                            color = Color(0xFFE57373),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (diagErrors.isNotEmpty()) {
                        Text(
                            diagErrors.joinToString(" · "),
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Divider(color = Line, thickness = 1.dp)
        
        when (updateState) {
            is UpdateState.Idle -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Card2, RoundedCornerShape(12.dp))
                        .border(1.dp, Line, RoundedCornerShape(12.dp))
                        .clickable { onCheckClick() }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(translate("Buscar actualizaciones", "Check for updates"), color = UpdateAccentLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(translate("Comprueba GitHub Releases por nueva versión", "Checks GitHub Releases for new version"), color = Muted, fontSize = 11.sp)
                    }
                    Text("→", color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold)
                }
            }
            is UpdateState.Checking -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Card2, RoundedCornerShape(12.dp))
                        .border(1.dp, UpdateAccent, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(translate("Buscando actualización…", "Checking for update…"), color = UpdateAccentLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(translate("Consultando GitHub Releases…", "Querying GitHub Releases…"), color = Muted, fontSize = 11.sp)
                    }
                    androidx.compose.material3.CircularProgressIndicator(
                        color = UpdateAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            is UpdateState.UpToDate -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF12241B), RoundedCornerShape(12.dp))
                        .border(1.dp, Green, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(translate("¡App actualizada!", "App is up to date!"), color = Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(translate("Tienes la última versión disponible", "You have the latest version available"), color = Muted, fontSize = 11.sp)
                    }
                    Text("Listo", color = Green, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            is UpdateState.UpdateAvailable -> {
                val result = (updateState as UpdateState.UpdateAvailable).result
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Info de la actualización
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(UpdatePanel, RoundedCornerShape(12.dp))
                            .border(1.dp, UpdateAccent, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(translate("Actualización disponible", "Update available"), color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            Text(result.remoteVersion.versionName, color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(result.releaseName, color = Text1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(result.releaseNotes, color = Muted, fontSize = 11.sp, maxLines = 3)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(translate("Tamaño: ${result.formattedSize()}", "Size: ${result.formattedSize()}"), color = Muted, fontSize = 10.sp)
                            if (result.isPrerelease) {
                                Text("BETA", color = Color(0xFFFF9B9B), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier
                                    .background(Color(0xFF3A2222), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }

                    // Botones de acción: descarga a ancho completo y acciones
                    // secundarias en una fila, para que no se solapen ni
                    // desborden el texto en pantallas estrechas.
                    Button(
                        onClick = { onDownloadClick(); scope.launch { updateManager.downloadAndInstall(result) } },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E), contentColor = Color(0xFFF0FDFB)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, UpdateAccent),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = Color(0xFFF0FDFB),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                translate("Descargar e instalar", "Download & install"),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // Secundarias profesionales (no lista): 4 tarjetas-botón.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackupActionCard(
                                title = translate("Copiar / Exportar", "Copy / Export"),
                                subtitle = translate("Guardar tus datos antes de actualizar", "Save your data before updating"),
                                icon = androidx.compose.material.icons.Icons.Default.UploadFile,
                                accent = Gold,
                                modifier = Modifier.weight(1f),
                                onClick = onExportBackup
                            )
                            BackupActionCard(
                                title = translate("Restaurar app", "Restore app"),
                                subtitle = translate("Recuperar copia hecha", "Recover existing backup"),
                                icon = androidx.compose.material.icons.Icons.Default.Restore,
                                accent = Green,
                                modifier = Modifier.weight(1f),
                                onClick = onImportBackup
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackupActionCard(
                                title = translate("Ver en GitHub", "View on GitHub"),
                                subtitle = translate("Página de la release", "Release page"),
                                icon = androidx.compose.material.icons.Icons.Default.ChevronRight,
                                accent = UpdateAccentLight,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenReleasesClick
                            )
                            BackupActionCard(
                                title = translate("Ver repositorio", "View repository"),
                                subtitle = translate("Código y versiones", "Code and versions"),
                                icon = androidx.compose.material.icons.Icons.Default.Code,
                                accent = Color(0xFF8AB4FF),
                                modifier = Modifier.weight(1f),
                                onClick = onOpenRepoClick
                            )
                        }
                    }
                }
            }
            is UpdateState.Downloading -> {
                val progress = (updateState as UpdateState.Downloading).progress
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UpdatePanel, RoundedCornerShape(12.dp))
                        .border(1.dp, UpdateAccent, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(translate("Descargando actualización…", "Downloading update…"), color = UpdateAccentLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${(progress * 100).toInt()}%", color = UpdateAccentLight, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = progress,
                        color = UpdateAccent,
                        trackColor = UpdatePanelDeep,
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }
            is UpdateState.Downloaded -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF12241B), RoundedCornerShape(12.dp))
                        .border(1.dp, Green, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(translate("Descarga completa", "Download complete"), color = Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(translate("Pulsa para instalar (se abrirá instalador del sistema)", "Tap to install (system installer will open)"), color = Muted, fontSize = 11.sp)
                    Text(translate("Tus partidas y perfil se conservan (mismo keystore)", "Your games & profile are preserved (same keystore)"), color = Gold.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            is UpdateState.Installing -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UpdatePanel, RoundedCornerShape(12.dp))
                        .border(1.dp, UpdateAccent, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(translate("Instalando…", "Installing…"), color = UpdateAccentLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(translate("La app se cerrará y reiniciará con la nueva versión", "App will close and restart with new version"), color = Muted, fontSize = 11.sp)
                    androidx.compose.material3.CircularProgressIndicator(
                        color = UpdateAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.fillMaxWidth().wrapContentSize(Alignment.Center).size(32.dp)
                    )
                }
            }
            is UpdateState.Installed -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF12241B), RoundedCornerShape(12.dp))
                        .border(1.dp, Green, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(translate("¡Actualizado!", "Updated!"), color = Green, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Text(translate("Reinicia la app para usar la nueva versión", "Restart app to use new version"), color = Muted, fontSize = 11.sp)
                }
            }
            is UpdateState.Error -> {
                val error = (updateState as UpdateState.Error).message
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3A2222), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFFF9B9B), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(translate("Error", "Error"), color = Color(0xFFFF9B9B), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("✕", color = Color(0xFFFF9B9B), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onResetFlags(); updateManager.clearUpdateState() }
                                .background(Color(0xFF3A2222), RoundedCornerShape(8.dp))
                                .padding(4.dp)
                        )
                    }
                    Text(error, color = Text1, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onCheckClick() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A2222), contentColor = Color(0xFFFF9B9B)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF9B9B)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) { Text(translate("Reintentar", "Retry"), fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        Button(
                            onClick = onOpenReleasesClick,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Card2, contentColor = Text1),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) { Text(translate("Ver en GitHub", "View on GitHub"), fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    }
                }
            }
        }
        
        // Nota informativa
        Text(
            translate(
                "💡 El APK debe estar firmado con el MISMO keystore. Tus partidas, perfil y ajustes se conservan automáticamente al actualizar. Solo se borran al desinstalar manualmente, reset de fábrica o reinstalar limpio.",
                "💡 APK must be signed with SAME keystore. Your games, profile & settings are preserved on update. Only lost on manual uninstall, factory reset, or clean reinstall."
            ),
            color = Muted.copy(alpha = 0.7f), fontSize = 9.5.sp, lineHeight = 14.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

// ============ Paleta de color para resaltado del último movimiento ============
@Composable
private fun LastMoveColorPalette(
    selected: LastMoveColor,
    isEn: Boolean,
    onSelect: (LastMoveColor) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LastMoveColor.values()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        colors.forEach { color ->
            val isSelected = color == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .background(if (isSelected) Color(color.value) else Card2, RoundedCornerShape(8.dp))
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) Gold else Line2, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(color) }
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isEn) color.labelEn else color.labelEs,
                    color = if (isSelected) Color.Black else Text1,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ============ ELO v2.0 SECTION ============
@Composable
private fun EloSection(
    prefs: AppPreferences,
    scope: CoroutineScope,
    activity: Activity? = null
) {
    val context = LocalContext.current
    // getOrCreate solo prepara la instancia; nunca lanzamos consultas Room desde
    // el hilo principal (Room lanza IllegalStateException y cerraba Settings).
    val ratingService = remember(context) { RatingService.getOrCreate(context) }
    var profile by remember { mutableStateOf<com.bchess.android.data.rating.entity.ProfileEntity?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(reloadKey) {
        profile = withContext(Dispatchers.IO) {
            try { ratingService.getCurrentProfile() } catch (_: Exception) { null }
        }
    }
    var showConfirmDelete by remember { mutableStateOf(false) }
    var confirmText by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        ratingService.repo.getCurrentProfile()?.let {
                            Json { prettyPrint = true }.encodeToString(
                                com.bchess.android.data.rating.entity.ProfileEntity.serializer(),
                                it
                            )
                        }
                    } ?: return@launch
                    BchessExport.exportRating(context, "bchess20", json)
                } catch (e: Exception) {
                    // Silencioso
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = BchessExport.importRating(context, uri, "bchess20")
                    val profileEntity = Json { ignoreUnknownKeys = true }.decodeFromString(
                        com.bchess.android.data.rating.entity.ProfileEntity.serializer(),
                        json
                    )
                    withContext(Dispatchers.IO) {
                        val current = ratingService.repo.getCurrentProfile()
                        if (current != null) {
                            ratingService.repo.profileDao.update(
                                id = current.id,
                                elo = profileEntity.currentElo,
                                sigma = profileEntity.currentSigma,
                                status = profileEntity.status,
                                now = System.currentTimeMillis()
                            )
                        }
                    }
                    reloadKey++
                } catch (e: Exception) {
                    // Silencioso
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Section(prefs.t("RATING ELO v2.0", "ELO v2.0 RATING"))
        SectionBody {
            RatingFromProfile(
                profile = profile,
                showSlider = true
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                try { ratingService.repo.recalibrate() } catch (_: Exception) { }
                            }
                            reloadKey++
                        }
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E), contentColor = Color(0xFFF0FDFB)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2DD4BF)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(prefs.t("Recalibrar rating", "Recalibrate rating"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = { exportLauncher.launch("bchess_export.bchess") },
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Card2, contentColor = Text1),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(prefs.t("Exportar .bchess", "Export .bchess"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = { importLauncher.launch(arrayOf("application/octet-stream")) },
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E2A36), contentColor = Color(0xFF8AB4FF)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8AB4FF)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(prefs.t("Importar .bchess", "Import .bchess"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (!showConfirmDelete) {
                Button(
                    onClick = { showConfirmDelete = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(Color(0xFF3A2222), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFFF6B6B), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        prefs.t("Eliminar cuenta y datos ELO", "Delete account & ELO data"),
                        color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold, fontSize = 12.sp
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        prefs.t("Escribe ELIMINAR para confirmar", "Type DELETE to confirm"),
                        color = Color(0xFFFF6B6B), fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text("ELIMINAR", color = Muted) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showConfirmDelete = false; confirmText = "" },
                            modifier = Modifier.weight(1f).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Card2, contentColor = Text1),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(prefs.t("Cancelar", "Cancel"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (confirmText.trim().uppercase() == "ELIMINAR" || confirmText.trim().uppercase() == "DELETE") {
                                    // Room no permite escrituras en el hilo principal.
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            try { ratingService.repo.wipeAllData() } catch (_: Exception) { }
                                        }
                                        prefs.resetProfile()
                                        showConfirmDelete = false
                                        confirmText = ""
                                        reloadKey++
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            enabled = confirmText.trim().uppercase() == "ELIMINAR" || confirmText.trim().uppercase() == "DELETE",
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (confirmText.trim().uppercase() == "ELIMINAR" || confirmText.trim().uppercase() == "DELETE") Color(0xFF8B0000) else Color(0xFF3A2222),
                                contentColor = Color(0xFFF0FDFB)
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF6B6B)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(prefs.t("Eliminar todo", "Delete everything"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
