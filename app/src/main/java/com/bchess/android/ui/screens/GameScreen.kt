package com.bchess.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Cast
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.core.Color as ChessColor
import com.bchess.android.core.PieceType
import com.bchess.android.data.formatClock
import com.bchess.android.ui.UiGameState
import com.bchess.android.ui.components.ChessBoard
import com.bchess.android.ui.components.BoardSelection
import com.bchess.android.ui.components.GameEndDialog
import com.bchess.android.ui.components.PromotionPieceDialog
import com.bchess.android.ui.components.TournamentEndDialog
import com.bchess.core.broadcast.BroadcastState

private val Bg = Color(0xFF0B0D10)
private val Card = Color(0xFF171D25)
private val Line = Color(0xFF252E39)
private val Line2 = Color(0xFF2F3947)
private val Text1 = Color(0xFFEEF1F5)
private val Muted = Color(0xFF8B96A5)
private val Gold = Color(0xFFC9B15A)
private val GoldLight = Color(0xFFF3D478)
private val GoldDeep = Color(0xFFDFA93C)
private val Green = Color(0xFF3DDC97)
private val Red = Color(0xFFFF6B6B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    ui: UiGameState,
    isFullscreen: Boolean,
    tabletMode: Boolean = false,
    boardTheme: com.bchess.android.data.BoardTheme = com.bchess.android.data.BoardTheme.LICHESS,
    pieceSet: com.bchess.android.data.PieceSet = com.bchess.android.data.PieceSet.DEFAULT,
    moveIndicators: Boolean = true,
    showCoordinates: Boolean = true,
    localPhotoBase64: String = "",
    localNameOverride: String = "", // nombre local fiable desde prefs (evita duplicados en invitado)
    remoteProfile: com.bchess.android.data.RemoteProfile? = null,
    onToggleFullscreen: () -> Unit,
    onSquareTap: (Int) -> Unit,
    onClearSelection: () -> Unit = {},
    onTogglePause: () -> Unit,
    onOfferDraw: () -> Unit,
    onAcceptDraw: () -> Unit,
    onRejectDraw: () -> Unit,
    onResign: () -> Unit,
    onPromotion: (PieceType) -> Unit,
    onCancelPromotion: () -> Unit,
    onToggleSound: () -> Unit,
    onDisconnect: () -> Unit,
    onTogglePremoveMode: () -> Unit = {},
    onNewGameSame: () -> Unit = {},
    onNewGameRandom: () -> Unit = {},
    onTournamentNext: () -> Unit = {},
    onBackToRoom: () -> Unit = {},
    onGameEndDismiss: () -> Unit = {},
    onNewTournament: () -> Unit = {},
    onReplayPgn: () -> Unit = {},
    showEndDialog: Boolean = true,
    onViewEndResult: () -> Unit = {},
    onBackToHome: () -> Unit = {},
    onBackToConnections: () -> Unit = {},
    onViewProfile: () -> Unit = {},
    onViewHistory: () -> Unit = {},
    onOpenBroadcast: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    // Modo espectador: el tablero muestra el stream ajeno (solo lectura).
    // La partida local NO se toca: solo cambia lo que se pinta.
    val spectatorSnapshot = ui.broadcastSnapshot
    val spectatorBoard = ui.broadcastBoard
    val isSpectating = ui.broadcastState is BroadcastState.Spectating && spectatorBoard != null
    val shownBoard = if (isSpectating) spectatorBoard!! else ui.snapshot
    val shownWhiteName = if (isSpectating) spectatorSnapshot?.whiteName.orEmpty() else ""
    val shownBlackName = if (isSpectating) spectatorSnapshot?.blackName.orEmpty() else ""

    // Clock values shared by both player bars (opponent's above the board, local below)
    val localClockMs = if (ui.localColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs
    val localIsLowTime = ui.lobby.timeMs > 0 && localClockMs < 30000 // 30 seconds threshold
    val remoteClockMs = if (ui.remoteColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs
    val remoteIsLowTime = ui.lobby.timeMs > 0 && remoteClockMs < 30000

    val opponentBar: @Composable () -> Unit = {
        // Oponenta arriba: username + reloj grande
        StackedBar(
            name = if (isSpectating) shownWhiteName.ifBlank { "Blancas" } else ui.remoteName.ifBlank { remoteProfile?.name ?: "Rival" },
            isYou = false,
            isTurn = shownBoard.sideToMove == if (isSpectating) ChessColor.WHITE else ui.remoteColor,
            clockMs = if (isSpectating) spectatorSnapshot?.whiteMs ?: 0L else remoteClockMs,
            totalMs = if (isSpectating) spectatorSnapshot?.whiteMs ?: 0L else ui.lobby.timeMs,
            showClock = if (isSpectating) (spectatorSnapshot?.whiteMs ?: 0L) > 0L else ui.lobby.timeMs > 0,
            inCheck = ui.inCheck && shownBoard.sideToMove == if (isSpectating) ChessColor.WHITE else ui.remoteColor,
            sideLabel = if (isSpectating) "BLANCAS" else if (ui.remoteColor == ChessColor.WHITE) "BLANCAS" else "NEGRAS",
            remotePhoto = remoteProfile?.photoBase64,
            isLowTime = remoteIsLowTime
        )
    }
    val localBar: @Composable () -> Unit = {
        // Tu barra abajo (con reloj, menú y opciones) — usa localNameOverride (desde prefs) como fuente principal para evitar duplicados en invitado
        StackedBar(
            name = if (isSpectating) shownBlackName.ifBlank { "Negras" } else localNameOverride.ifBlank { ui.localName.ifBlank { "Jugador" } },
            isYou = true,
            isTurn = shownBoard.sideToMove == if (isSpectating) ChessColor.BLACK else ui.localColor,
            clockMs = if (isSpectating) spectatorSnapshot?.blackMs ?: 0L else localClockMs,
            totalMs = if (isSpectating) spectatorSnapshot?.blackMs ?: 0L else ui.lobby.timeMs,
            showClock = if (isSpectating) (spectatorSnapshot?.blackMs ?: 0L) > 0L else ui.lobby.timeMs > 0,
            inCheck = ui.inCheck && shownBoard.sideToMove == if (isSpectating) ChessColor.BLACK else ui.localColor,
            sideLabel = if (isSpectating) "NEGRAS" else if (ui.localColor == ChessColor.WHITE) "BLANCAS" else "NEGRAS",
            photoBase64 = localPhotoBase64,
            isLowTime = localIsLowTime,
            showMenu = false,
            gameEnd = ui.gameEnd,
            onExitFullscreen = onToggleFullscreen,
            onResign = onResign
        )
    }
    val boardArea: @Composable (Modifier) -> Unit = { boardModifier ->
        BoxWithConstraints(
            modifier = boardModifier.clickable { if (!isSpectating) onClearSelection() },
            contentAlignment = Alignment.Center
        ) {
            // En modo tablet/horizontal: priorizar ancho, limitar por altura disponible
            // En modo vertical: usar el espacio disponible sin forzar zoom
            val boardSize = when {
                // Pantalla completa: el tablero toca los bordes (arriba/abajo
                // en horizontal, izquierda/derecha en vertical).
                isFullscreen -> minOf(maxWidth, maxHeight)
                maxWidth > maxHeight -> minOf(maxWidth * 0.99f, maxHeight * 0.99f)
                else -> minOf(maxWidth, maxHeight)
            }
            ChessBoard(
                snapshot = shownBoard,
                perspective = if (isSpectating) ChessColor.WHITE else ui.localColor,
                selection = if (isSpectating) BoardSelection(null) else BoardSelection(
                    from = ui.selection.from,
                    legalTargets = ui.selection.legalTargets,
                    lastMove = ui.selection.lastMove,
                    checkKingSquare = ui.checkKing,
                    errorSquare = ui.selection.errorSquare
                ),
                onSquareTap = { square -> if (!isSpectating) onSquareTap(square) },
                modifier = Modifier.size(boardSize).aspectRatio(1f),
                theme = boardTheme,
                pieceSet = pieceSet,
                showMoveIndicators = moveIndicators,
                showCoordinates = showCoordinates,
                premoves = if (isSpectating) emptyList() else ui.premoves
            )
        }
    }
    val topStatus: @Composable () -> Unit = {
        // Fila superior: estado + control + menú de tres puntos
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).background(Green, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(
                text = statusText(ui),
                color = Muted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            val broadcastLive = ui.broadcastState is BroadcastState.Live
            if (broadcastLive) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFF12241B), RoundedCornerShape(2.dp))
                        .border(1.dp, Color(0xFF1E3B2B), RoundedCornerShape(2.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "EN VIVO · ${ui.broadcastSpectators}",
                        color = Green,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            if (ui.premoves.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFF1A1F2E), RoundedCornerShape(2.dp))
                        .border(1.dp, Color(0xFF3A4460), RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "PREMUEVE (${ui.premoves.size})",
                        color = Color(0xFF8AB4FF),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            // Volver a la configuración de la partida (Sala): en el tablero no
            // hay barra de herramientas, así que este botón la sustye y además
            // devuelve la barra inferior al navegar (Home, Perfil, Conexiones...).
            Box(
                modifier = Modifier
                    .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
                    .border(1.dp, Color(0xFF00CA02).copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                    .clickable { onBackToRoom() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "CONFIGURACIÓN",
                    color = Color(0xFF00CA02),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            // Botón de modo premove: en este modo puedes encolar premueves incluso en tu turno
            Box(
                modifier = Modifier
                    .background(if (ui.premoveMode) Color(0xFF1A2E1F) else Color(0xFF1A1F2E), RoundedCornerShape(2.dp))
                    .border(1.dp, if (ui.premoveMode) Color(0xFF3DDC97) else Color(0xFF3A4460), RoundedCornerShape(2.dp))
                    .clickable { onTogglePremoveMode() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (ui.premoveMode) "PREMOVE ON" else "PREMOVE OFF",
                    color = if (ui.premoveMode) Color(0xFF3DDC97) else Color(0xFF8AB4FF),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            // Boton de pantalla completa: SIEMPRE visible (tambien dentro de
            // pantalla completa) para poder salir, igual que en Desktop.
            Box(
                modifier = Modifier
                    .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
                    .border(
                        1.dp,
                        if (isFullscreen) Gold.copy(alpha = 0.6f) else Line2,
                        RoundedCornerShape(2.dp)
                    )
                    .clickable { onToggleFullscreen() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    if (isFullscreen) "Salir de pantalla completa" else "Pantalla completa",
                    color = if (isFullscreen) Gold else Color(0xFFC9D2DE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (ui.gameEnd == null) {
                Spacer(Modifier.width(6.dp))
                OverflowMenu(
                    onResign = onResign,
                    onExitFullscreen = onDisconnect,
                    onStartBroadcast = onOpenBroadcast
                )
            }
        }
    }
    val infoControls: @Composable () -> Unit = {
        ui.lastError?.let {
            Text(it, color = Red, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
        }

        Spacer(Modifier.height(8.dp))

        if (ui.gameEnd != null && !showEndDialog) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onViewEndResult,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF17130A))
                ) {
                    Text("Ver resultado de la partida", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
                if (ui.lobby.isHost) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBackToHome,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(2.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Line2)
                        ) {
                            Text("Inicio", color = Text1, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onBackToConnections,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(2.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Line2)
                        ) {
                            Text("Conexiones", color = Text1, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                } else {
                    Text(
                        "Esperando al anfitrión… pulsa «Comenzar nueva partida» cuando esté listo.",
                        color = Muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                }
            }
        }

        if (ui.gameEnd == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ActionBtn(
                    label = if (ui.pendingReconnect) "Esperando rival…" else if (ui.paused) "Reanudar" else "Pausar",
                    weak = true,
                    modifier = Modifier.weight(1f),
                    enabled = !ui.pendingReconnect
                ) { onTogglePause() }

                if (!isFullscreen) {
                    ActionBtn(
                        label = if (ui.lastError?.contains("ofrece tablas") == true) "Aceptar Tablas" else "Solicitar Tablas",
                        color = Color(0xFF4FB3AC),
                        weak = false,
                        modifier = Modifier.weight(1f)
                    ) { if (ui.lastError?.contains("ofrece tablas") == true) onAcceptDraw() else onOfferDraw() }
                }
            }
        }

        if (ui.gameEnd == null && ui.lastError?.contains("ofrece tablas") == true) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAcceptDraw,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color(0xFF0B0D10))
                ) { Text("Aceptar") }
                OutlinedButton(
                    onClick = onRejectDraw,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(2.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line2)
                ) { Text("Rechazar", color = Text1) }
            }
        }

        if (!isFullscreen) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sonido ${if (ui.soundEnabled) "ON" else "OFF"}", color = Muted, fontSize = 11.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onToggleSound) {
                        Text(if (ui.soundEnabled) "Desactivar" else "Activar", color = Gold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Bg)
    ) {
        val landscape = maxWidth > maxHeight
        // Modo lateral (desktop-style): horizontal siempre, o tablet forzada.
        val sideLayout = landscape || tabletMode
        var showHistoryPanel by remember { mutableStateOf(true) }
        if (sideLayout && isFullscreen) {
            // Pantalla completa + tablero completo (como Desktop): tablero a
            // todo el alto tocando arriba/abajo, relojes a la izquierda
            // (arriba/abajo) y botón de salir arriba a la derecha.
            Box(modifier = Modifier.fillMaxSize()) {
                boardArea(Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .width(176.dp)
                ) {
                    opponentBar()
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .width(176.dp)
                ) {
                    localBar()
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(36.dp)
                        .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
                        .border(1.dp, Line2, RoundedCornerShape(2.dp))
                        .clickable { onToggleFullscreen() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", color = Color(0xFFC9D2DE), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else if (sideLayout) {
            // Normal horizontal: relojes a la IZQUIERDA (arriba/abajo, como el
            // modo completo de Desktop), tablero a todo el alto tocando los
            // bordes superior e inferior, e historial + botones a la derecha.
            // Sin rail lateral en el tablero para dar sitio a los relojes (en
            // Desktop el rail se oculta en pantalla completa + tablero
            // completo). El panel derecho se estrecha en pantallas pequeñas y
            // desaparece por debajo de 580dp (como los niveles de Desktop).
            val screenW = maxWidth
            val clockW = when {
                screenW >= 960.dp -> 190.dp
                screenW >= 760.dp -> 170.dp
                else -> 160.dp
            }
            val panelW = when {
                screenW >= 960.dp -> 270.dp
                screenW >= 760.dp -> 220.dp
                screenW >= 580.dp -> 180.dp
                else -> 0.dp
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Relojes a la izquierda: rival arriba, tú abajo.
                Column(
                    modifier = Modifier
                        .width(clockW)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    opponentBar()
                    Spacer(Modifier.weight(1f))
                    localBar()
                }
                // Tablero central a todo el alto (toca arriba y abajo).
                boardArea(Modifier.weight(1f).fillMaxHeight())
                // Columna derecha: estado, controles e historial (panel fijo).
                if (panelW > 0.dp) {
                Column(
                    modifier = Modifier
                        .width(panelW)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    topStatus()
                    infoControls()
                    // Historial de jugadas: se abre o se oculta.
                    Row(
                        Modifier.fillMaxWidth().clickable { showHistoryPanel = !showHistoryPanel },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Historial",
                            color = Text1, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (showHistoryPanel) "Ocultar" else "Abrir",
                            color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (showHistoryPanel) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Card, RoundedCornerShape(6.dp))
                                .border(1.dp, Line, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (ui.history.isEmpty()) {
                                Text("Sin jugadas todavía", color = Muted, fontSize = 11.sp)
                            } else {
                                ui.history.forEachIndexed { index, san ->
                                    Text("${index + 1}. $san", color = Text1, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Vertical: el tablero toca los bordes izquierdo/derecho.
                    // El resto de elementos lleva su propio margen lateral.
                    .padding(vertical = if (isFullscreen) 0.dp else 6.dp),
                verticalArrangement = if (isFullscreen) Arrangement.Top else Arrangement.spacedBy(0.dp)
            ) {
                Box(Modifier.padding(horizontal = 8.dp)) {
                    Column {
                        topStatus()
                        Spacer(Modifier.height(6.dp))
                        opponentBar()
                    }
                }
                Spacer(Modifier.height(if (isFullscreen) 2.dp else 4.dp))
                // El tablero recibe el espacio restante (weight): en pantallas
                // pequeñas se encoge en vez de desbordar y cortarse. Toca los
                // bordes laterales de la pantalla.
                boardArea(Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(if (isFullscreen) 2.dp else 6.dp))
                Box(Modifier.padding(horizontal = 8.dp)) {
                    Column {
                        localBar()
                        infoControls()
                    }
                }
            }
        }

        ui.promotionPending?.let {
            PromotionPieceDialog(
                localColor = ui.localColor,
                pieceSet = pieceSet,
                onPromote = onPromotion,
                onCancel = onCancelPromotion
            )
        }

        // Cuenta regresiva 3-2-1 — visible y sincronizada en los DOS móviles
        ui.countdown?.let { n ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB30B0D10))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("COMENZAR", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                    Text("$n", color = Gold, fontSize = 150.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 150.sp)
                    Text(
                        if (ui.localColor == ChessColor.WHITE) "Blancas mueven primero" else "Negras mueven segundo",
                        color = Text1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (showEndDialog) {
            ui.gameEnd?.let { end ->
                // Determine winner name and photo
                val resultColorStr = if (end.winner == null) "draw" else
                    (if (end.winner == ChessColor.WHITE) "white" else "black")
                val winnerName = when (resultColorStr) {
                    "white" -> ui.localName
                    "black" -> ui.remoteName
                    else -> null
                }
                val winnerPhoto = when (resultColorStr) {
                    "white" -> localPhotoBase64
                    "black" -> remoteProfile?.photoBase64
                    else -> null
                }

                GameEndDialog(
                    end = end,
                    isHost = ui.lobby.isHost,
                    tournamentActive = ui.tournament.active && !ui.tournament.finished,
                    tournamentFinished = ui.tournament.finished,
                    localName = ui.localName,
                    remoteName = ui.remoteName,
                    localPhotoBase64 = localPhotoBase64,
                    remotePhotoBase64 = remoteProfile?.photoBase64,
                    winnerName = winnerName,
                    localColor = ui.localColor,
                    onNewGameSame = onNewGameSame,
                    onNewGameRandom = onNewGameRandom,
                    onTournamentNext = onTournamentNext,
                    onBackToRoom = onBackToRoom,
                    onReplayPgn = onReplayPgn,
                    onDismiss = onGameEndDismiss
                )
            }

            if (ui.tournament.finished && !ui.tournament.active) {
                TournamentEndDialog(
                    totalGames = ui.tournament.totalGames,
                    localWins = ui.tournament.localWins,
                    remoteWins = ui.tournament.remoteWins,
                    draws = ui.tournament.draws,
                    timeControl = if (ui.tournament.config.timeMs == 0L) "Ilimitado" else "${ui.tournament.config.timeMs / 60000} + ${ui.tournament.config.incrementMs / 1000}",
                    localName = ui.localName.ifBlank { localNameOverride },
                    remoteName = ui.remoteName,
                    localPhotoBase64 = localPhotoBase64,
                    remotePhotoBase64 = remoteProfile?.photoBase64,
                    isHost = ui.lobby.isHost,
                    onViewProfile = onViewProfile,
                    onViewHistory = onViewHistory,
                    onNewGame = onNewGameSame,
                    onNewTournament = onNewTournament,
                    onBackToRoom = onBackToRoom,
                    onDismiss = onGameEndDismiss
                )
            }
        }
    }
}

private fun statusText(ui: UiGameState): String = when {
    ui.broadcastState is BroadcastState.Spectating ->
        "Viendo la transmisión ${ui.broadcastStreamId.orEmpty()} · solo lectura"
    ui.gameEnd != null -> ui.gameEnd.message
    ui.pendingReconnect && ui.disconnectedSide == "remote" -> "Rival desconectado · reintentando conexión..."
    ui.pendingReconnect && ui.disconnectedSide == "local" -> "Conexión perdida · reintentando..."
    ui.paused -> "En pausa por ${ui.pauseBy}"
    ui.inCheck -> if (ui.snapshot.sideToMove == ui.localColor) "¡Jaque! Protege a tu rey" else "¡Jaque! Ataca"
    ui.snapshot.sideToMove == ui.localColor -> "Tu turno · mueve una pieza"
    else -> "Turno del rival"
}

@Composable
private fun StackedBar(
    name: String,
    isYou: Boolean,
    isTurn: Boolean,
    clockMs: Long,
    totalMs: Long,
    showClock: Boolean,
    inCheck: Boolean,
    sideLabel: String,
    photoBase64: String = "",
    remotePhoto: String? = null,
    isLowTime: Boolean = false,
    showMenu: Boolean = false,
    gameEnd: com.bchess.android.core.GameEnd? = null,
    onExitFullscreen: (() -> Unit)? = null,
    onResign: (() -> Unit)? = null
) {
    val accentColor = if (isTurn) Gold else Color(0xFF2B3542)
    val clockBg = if (isTurn) Brush.linearGradient(listOf(Green, Color(0xFF7AF0BC)))
                  else Brush.linearGradient(listOf(Color(0xFF0B1016), Color(0xFF0B1016)))
    val clockBorder = when {
        isLowTime && isTurn -> Color(0xFF8A2E2E)
        isLowTime -> Color(0xFF4A2626)
        isTurn -> Color(0xFF2FA37E)
        else -> Color(0xFF2A3341)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141A22), RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (isTurn) Color(0xFF2E3A26) else Color(0xFF232C38),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Fila del nombre + avatar
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .background(accentColor, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(8.dp))

            val avatarPhoto = if (isYou) photoBase64 else (remotePhoto ?: "")
            val bmp = remember(avatarPhoto) { decodePhoto(avatarPhoto) }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isYou) Color(0xFF15251D) else Color(0xFF251A1A))
                    .border(
                        2.dp,
                        if (isYou) Green.copy(alpha = 0.75f) else Color(0xFFFF8A8A).copy(alpha = 0.75f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Foto de perfil",
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Text(
                        text = (name.firstOrNull() ?: if (isYou) 'T' else 'R').uppercaseChar().toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isYou) Green else Color(0xFFFF9B9B)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))

            Text(
                text = name,
                color = if (inCheck) Red else Text1,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = sideLabel,
                fontSize = 7.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isYou) Color(0xFF9BE3BD) else Color(0xFF8FD3FF),
                modifier = Modifier
                    .background(if (isYou) Color(0xFF12241B) else Color(0xFF122033), RoundedCornerShape(4.dp))
                    .border(1.dp, if (isYou) Color(0xFF1E3B2B) else Color(0xFF1E3A54), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )

            Spacer(Modifier.weight(1f))

            if (showMenu && isYou && gameEnd == null) {
                OverflowMenu(
                    onResign = onResign!!,
                    compact = true,
                    onExitFullscreen = onExitFullscreen
                )
            }
        }

        // Fila del reloj (grande)
        if (showClock) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(clockBg, RoundedCornerShape(12.dp))
                    .border(1.dp, clockBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatClock(clockMs),
                    color = when {
                        isTurn -> Color(0xFF06231A)
                        isLowTime -> Color(0xFFFF8A8A)
                        else -> Color(0xFFDCE3EC)
                    },
                    modifier = Modifier.alpha(LowTimeBlink(isLowTime)),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp
                )
            }
        }
    }
}

@Composable
private fun CompactHud(ui: UiGameState, remotePhotoBase64: String?, onExit: () -> Unit, onResign: () -> Unit) {
    val remoteTurn = ui.snapshot.sideToMove == ui.remoteColor
    val remoteClock = if (ui.remoteColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs
    val localClock = if (ui.localColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF11161D), RoundedCornerShape(12.dp))
            .border(1.dp, Line, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).background(Color(0xFFFF8A8A), CircleShape))
        Spacer(Modifier.width(6.dp))
        HudAvatar(photoBase64 = remotePhotoBase64, name = ui.remoteName.ifBlank { "Rival" }, tint = Color(0xFFFF9B9B))
        Spacer(Modifier.width(6.dp))
        Text(
            text = ui.remoteName.ifBlank { "Rival" },
            color = Text1,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        HudClock(ms = remoteClock, active = remoteTurn, visible = ui.lobby.timeMs > 0)
        Spacer(Modifier.width(8.dp))
        Text("VS", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.width(8.dp))
        HudClock(ms = localClock, active = !remoteTurn, visible = ui.lobby.timeMs > 0)
        Spacer(Modifier.width(6.dp))
        Text(
            text = ui.localName.ifBlank { "Tú" },
            color = Text1,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(Color(0xFF161C24), RoundedCornerShape(9.dp))
                .border(1.dp, Line2, RoundedCornerShape(9.dp))
                .clickable { onExit() },
            contentAlignment = Alignment.Center
        ) {
            Text("Salir", color = Color(0xFFC9D2DE), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        if (ui.gameEnd == null) {
            Spacer(Modifier.width(8.dp))
            OverflowMenu(onResign = onResign, compact = true)
        }
    }
}

@Composable
private fun FullscreenHud(
    ui: UiGameState,
    remotePhotoBase64: String?,
    onToggleFullscreen: () -> Unit,
    onResign: () -> Unit
) {
    val remoteTurn = ui.snapshot.sideToMove == ui.remoteColor
    val remoteClockMs = if (ui.remoteColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs
    val localClockMs = if (ui.localColor == ChessColor.WHITE) ui.clock.whiteMs else ui.clock.blackMs
    val remoteIsLowTime = ui.lobby.timeMs > 0 && remoteClockMs < 30000
    val localIsLowTime = ui.lobby.timeMs > 0 && localClockMs < 30000

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // TOP: Opponent clock bar
        PlayerBar(
            name = ui.remoteName.ifBlank { "Rival" },
            isYou = false,
            isTurn = ui.snapshot.sideToMove == ui.remoteColor,
            clockMs = remoteClockMs,
            totalMs = ui.lobby.timeMs,
            showClock = ui.lobby.timeMs > 0,
            inCheck = ui.inCheck && ui.snapshot.sideToMove == ui.remoteColor,
            sideLabel = if (ui.remoteColor == ChessColor.WHITE) "BLANCAS" else "NEGRAS",
            remotePhoto = remotePhotoBase64,
            isLowTime = remoteIsLowTime,
            compact = true
        )

        // BOARD AREA - spacer to push local clock to bottom
        Spacer(modifier = Modifier.weight(1f))

        // BOTTOM: Local clock bar with three-dots menu (Salir, Abandonar)
        PlayerBar(
            name = ui.localName.ifBlank { "Tú" },
            isYou = true,
            isTurn = ui.snapshot.sideToMove == ui.localColor,
            clockMs = localClockMs,
            totalMs = ui.lobby.timeMs,
            showClock = ui.lobby.timeMs > 0,
            inCheck = ui.inCheck && ui.snapshot.sideToMove == ui.localColor,
            sideLabel = if (ui.localColor == ChessColor.WHITE) "BLANCAS" else "NEGRAS",
            photoBase64 = "",
            isLowTime = localIsLowTime,
            compact = true,
            showMenu = true,
            onExitFullscreen = onToggleFullscreen,
            onResign = onResign
        )
    }
}

@Composable
private fun HudAvatar(photoBase64: String?, name: String, tint: Color) {
    val bmp = remember(photoBase64) { decodePhoto(photoBase64) }
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xFF251A1A))
            .border(1.dp, Color(0xFFFF8A8A).copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            androidx.compose.foundation.Image(
                bitmap = b.asImageBitmap(),
                contentDescription = "Foto de $name",
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                (name.firstOrNull() ?: 'R').uppercaseChar().toString(),
                fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = tint
            )
        }
    }
}

@Composable
private fun LowTimeBlink(isLow: Boolean): Float {
    // Cuando el reloj NO está bajo no creamos ninguna animación infinita:
    // antes el `rememberInfiniteTransition` corría SIEMPRE (aunque el
    // resultado fuera 1f) y disparaba recomposición perpetua cada frame,
    // haciendo la app ultra lenta y los botones lentos. Solo animar si hace
    // falta (reloj < 30 s y tu turno).
    if (!isLow) return 1f
    val infiniteTransition = rememberInfiniteTransition(label = "ClockBlink")
    val blink by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = EaseInOut)),
        label = "ClockBlinkAlpha"
    )
    return 0.35f + 0.65f * (1f - blink)
}

@Composable
private fun HudClock(ms: Long, active: Boolean, visible: Boolean) {
    if (!visible) return
    val low = ms < 30_000
    Box(
        modifier = Modifier
            .background(
                if (active) Brush.linearGradient(listOf(Green, Color(0xFF7AF0BC)))
                else Brush.linearGradient(listOf(Color(0xFF0B1016), Color(0xFF0B1016))),
                RoundedCornerShape(9.dp)
            )
            .border(
                1.dp,
                when {
                    active && low -> Color(0xFF8A2E2E)
                    active -> Color(0xFF2FA37E)
                    low -> Color(0xFF4A2626)
                    else -> Color(0xFF2A3341)
                },
                RoundedCornerShape(9.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = formatClock(ms),
            color = if (active) Color(0xFF06231A) else if (low) Red else Color(0xFFDCE3EC),
            modifier = Modifier.alpha(LowTimeBlink(low)),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun ActionBtn(label: String, weak: Boolean, modifier: Modifier = Modifier, color: Color = if (weak) Text1 else Gold, enabled: Boolean = true, onClick: () -> Unit) {
    val accent = if (weak) Color(0xFF3A4654) else Gold
    Box(
        modifier = modifier
            .height(44.dp)
            .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
            .border(
                1.dp,
                if (weak) Color(0xFF2A3440) else Color(0xFF5A4A1E),
                RoundedCornerShape(2.dp)
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // Franja superior de acento: boton recto, estilo consola.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(if (enabled) accent else Muted.copy(alpha = 0.35f))
        )
        Text(
            label.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = if (enabled) color else Muted,
            maxLines = 1
        )
    }
}

@Composable
private fun OverflowMenu(
    onResign: () -> Unit,
    compact: Boolean = false,
    onExitFullscreen: (() -> Unit)? = null,
    onStartBroadcast: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val buttonSize = if (compact) 30.dp else 34.dp
    val corner = 2.dp
    Box {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .background(Color(0xFF161C24), RoundedCornerShape(corner))
                .border(1.dp, Line2, RoundedCornerShape(corner))
                .clickable { expanded = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Más opciones",
                tint = Color(0xFFC9D2DE),
                modifier = Modifier.size(if (compact) 18.dp else 19.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Card,
            shape = RoundedCornerShape(12.dp)
        ) {
            DropdownMenuItem(
                text = { Text("Abandonar", color = Red, fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = null,
                        tint = Red,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = { expanded = false; onResign() }
            )
            if (onStartBroadcast != null) {
                DropdownMenuItem(
                    text = { Text("Transmitir partida", color = Text1, fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = null,
                            tint = Green,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = { expanded = false; onStartBroadcast() }
                )
            }
            if (onExitFullscreen != null) {
                DropdownMenuItem(
                    text = { Text("Salir", color = Text1, fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = null,
                            tint = Text1,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = { expanded = false; onExitFullscreen() }
                )
            }
        }
    }
}

@Composable
private fun PlayerBar(
    name: String,
    isYou: Boolean,
    isTurn: Boolean,
    clockMs: Long,
    totalMs: Long,
    showClock: Boolean,
    inCheck: Boolean,
    sideLabel: String,
    photoBase64: String = "",
    remotePhoto: String? = null,
    isLowTime: Boolean = false,
    compact: Boolean = false,
    showMenu: Boolean = false,
    gameEnd: com.bchess.android.core.GameEnd? = null,
    onExitFullscreen: (() -> Unit)? = null,
    onResign: (() -> Unit)? = null
) {
    val accentColor = if (isTurn) Gold else Color(0xFF2B3542)
    val clockColor = when {
        isLowTime && isTurn -> Red
        isLowTime -> Color(0xFFFF8A8A)
        isTurn -> Color(0xFFC9B15A)
        else -> Color(0xFF8B96A5)
    }
    val padding = if (compact) 6.dp else 8.dp
    val avatarSize = if (compact) 32.dp else 42.dp
    val clockFontSize = if (compact) 15.sp else 19.sp
    val nameFontSize = if (compact) 11.sp else 14.sp
    val statusFontSize = if (compact) 8.sp else 10.sp
    val clockPadding = if (compact) 8.dp else 10.dp
    val cornerRadius = if (compact) 10.dp else 14.dp
    val accentBarWidth = if (compact) 2.dp else 3.dp
    val accentBarHeight = if (compact) 20.dp else 30.dp
    val clockBoxPadding = if (compact) 6.dp else 10.dp
    val timeBarWidth = if (compact) 60.dp else 84.dp
    val timeBarHeight = if (compact) 2.dp else 3.dp
    val spacing = if (compact) 4.dp else 6.dp
    val titleSpacing = if (compact) 2.dp else 4.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141A22), RoundedCornerShape(cornerRadius))
            .border(
                1.dp,
                if (isTurn) Color(0xFF2E3A26) else Color(0xFF232C38),
                RoundedCornerShape(cornerRadius)
            )
            .padding(horizontal = spacing, vertical = padding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Active-turn accent bar
        Box(
            Modifier
                .width(accentBarWidth)
                .height(accentBarHeight)
                .background(accentColor, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(spacing))

        // Circular avatar + online dot
        val avatarPhoto = if (isYou) photoBase64 else (remotePhoto ?: "")
        val bmp = remember(avatarPhoto) { decodePhoto(avatarPhoto) }
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(if (isYou) Color(0xFF15251D) else Color(0xFF251A1A))
                .border(
                    2.dp,
                    if (isYou) Green.copy(alpha = 0.75f) else Color(0xFFFF8A8A).copy(alpha = 0.75f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Foto de perfil",
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Text(
                    text = (name.firstOrNull() ?: if (isYou) 'T' else 'R').uppercaseChar().toString(),
                    fontSize = if (compact) 12.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isYou) Green else Color(0xFFFF9B9B)
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(if (compact) 8.dp else 10.dp)
                    .background(Green, CircleShape)
                    .border(2.dp, Color(0xFF12171F), CircleShape)
            )
        }
        Spacer(Modifier.width(spacing))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    color = if (inCheck) Red else Text1,
                    fontWeight = FontWeight.Bold,
                    fontSize = nameFontSize,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = sideLabel,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isYou) Color(0xFF9BE3BD) else Color(0xFF8FD3FF),
                    modifier = Modifier
                        .background(
                            if (isYou) Color(0xFF12241B) else Color(0xFF122033),
                            RoundedCornerShape(4.dp)
                        )
                        .border(
                            1.dp,
                            if (isYou) Color(0xFF1E3B2B) else Color(0xFF1E3A54),
                            RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            Text(
                text = if (isYou) "TÚ · ${if (isTurn) "Jugando" else "En espera"}"
                       else "RIVAL · ${if (isTurn) "Jugando" else "En espera"}",
                fontSize = statusFontSize,
                color = if (isTurn) Green else Muted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        if (showClock) {
            Spacer(Modifier.width(spacing))
            Column(horizontalAlignment = Alignment.End) {
                Box(
                    modifier = Modifier
                        .background(
                            if (isTurn) Brush.linearGradient(listOf(Green, Color(0xFF7AF0BC)))
                            else Brush.linearGradient(listOf(Color(0xFF0B1016), Color(0xFF0B1016))),
                            RoundedCornerShape(if (compact) 8.dp else 10.dp)
                        )
                        .border(
                            1.dp,
                            when {
                                isLowTime && isTurn -> Color(0xFF8A2E2E)
                                isLowTime -> Color(0xFF4A2626)
                                isTurn -> Color(0xFF2FA37E)
                                else -> Color(0xFF2A3341)
                            },
                            RoundedCornerShape(if (compact) 8.dp else 10.dp)
                        )
                        .padding(horizontal = clockPadding, vertical = if (compact) 3.dp else 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatClock(clockMs),
                        color = when {
                            isTurn -> Color(0xFF06231A)
                            isLowTime && isTurn -> Color(0xFFFF0000)
                            isLowTime -> Color(0xFFFF8A8A)
                            else -> Color(0xFFDCE3EC)
                        },
                        modifier = Modifier.alpha(LowTimeBlink(isLowTime)),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = clockFontSize
                    )
                }
                Spacer(Modifier.height(titleSpacing))
                Box(
                    Modifier
                        .width(timeBarWidth)
                        .height(timeBarHeight)
                        .background(Color(0xFF202834), RoundedCornerShape(2.dp))
                ) {
                    val fraction = if (totalMs > 0) (clockMs.toFloat() / totalMs).coerceIn(0f, 1f) else 1f
                    val fractionColor = if (isTurn) when {
                        isLowTime -> Red
                        else -> Green
                    } else Color(0xFF202834)
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(
                                if (isTurn && !isLowTime) Brush.horizontalGradient(listOf(Green, Color(0xFF7AF0BC)))
                                else if (isLowTime && isTurn) Brush.horizontalGradient(listOf(Red, Color(0xFFFF5C5C)))
                                else Brush.horizontalGradient(listOf(Color(0xFF202834), Color(0xFF202834))),
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        }

        // Menú de tres puntos (Salir / Abandonar) en vista compacta
        if (showMenu && isYou && gameEnd == null) {
            Spacer(Modifier.width(spacing))
            OverflowMenu(
                onResign = onResign!!,
                compact = true,
                onExitFullscreen = onExitFullscreen
            )
        }
    }
}
