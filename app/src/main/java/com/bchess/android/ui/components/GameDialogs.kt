/*
 * CHESS-X · © S4moth
 * Diálogos de finalización: fin de partida (mismo color / nuevo color / torneo),
 * fin de torneo (marcador) y selección de pieza al promover.
 */

package com.bchess.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bchess.android.R
import com.bchess.android.core.Color as ChessColor
import com.bchess.android.core.GameEnd
import com.bchess.android.core.Piece
import com.bchess.android.core.PieceType
import com.bchess.android.data.GameRecord
import com.bchess.android.data.PieceSet
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64

private fun decodePhoto(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    val raw = base64.substringAfter("base64,", base64)
    return try {
        val bytes = Base64.decode(raw, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) { null }
}

// ---------- Fin de partida ----------

/**
 * Pregunta al jugador si quiere guardar la partida recién terminada y, si
 * acepta, permite añadir un comentario/anotación que luego se podrá consultar
 * en el historial. Se muestra ANTES que el diálogo de resultado.
 */
@Composable
fun SaveGameDialog(
    record: GameRecord,
    onSave: (String) -> Unit,
    onDiscard: () -> Unit,
    // compact=true: solo campo de comentario + botón Guardar (flujo Práctica).
    // El panel de resultado (Victoria/Derrota) se muestra DESPUÉS de guardar.
    compact: Boolean = false
) {
    var note by rememberSaveable { mutableStateOf("") }

    val resultLabel = when (record.localWon) {
        true -> "Victoria"
        false -> "Derrota"
        null -> "Tablas"
    }
    val resultColor = when (record.localWon) {
        true -> Color(0xFF3DDC97)
        false -> Color(0xFFFF6B6B)
        null -> Color(0xFFD29922)
    }
    val opponent = record.opponent.ifBlank { "Rival" }
    val moves = record.movesSan.size
    // En tablet el diálogo no debe ocupar todo el ancho; en móvil sí.
    val isWide = LocalConfiguration.current.screenWidthDp >= 600

    Dialog(
        // Normal: si se cierra con Atrás se guarda por defecto (no perder la partida).
        // Compacto (Práctica): Atrás/tocar fuera = no guardar y seguir al resultado.
        onDismissRequest = { if (compact) onDiscard() else onSave(note) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            // imePadding: el diálogo sube SOBRE el teclado (clave en horizontal,
            // donde sin esto el campo quedaba tapado por el teclado).
            modifier = Modifier.fillMaxSize().imePadding().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    // En tablet se limita el ancho; en móvil ocupa todo.
                    .then(if (isWide) Modifier.widthIn(max = 460.dp) else Modifier)
                    .fillMaxWidth()
                    .background(Color(0xFF1C2433), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF3A4A5E), RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (compact) 420.dp else 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                if (!compact) {
                Text(
                    "¿Guardar esta partida?",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFEEF1F5)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(resultLabel, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = resultColor)
                    Text(
                        "vs $opponent · $moves jugadas",
                        fontSize = 12.5.sp,
                        color = Color(0xFF8B96A5),
                        fontWeight = FontWeight.Medium
                    )
                }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Comentario / anotación (opcional)", fontSize = 12.sp) },
                    placeholder = { Text("Ej.: buena apertura, error en el final…", fontSize = 12.sp, color = Color(0xFF8B96A5)) }
                )

                if (!compact) {
                Text(
                    "El comentario aparecerá en el historial de partidas.",
                    fontSize = 10.5.sp,
                    color = Color(0xFF8B96A5)
                )
                }

                Button(
                    onClick = { onSave(note) },
                    modifier = Modifier.fillMaxWidth().height(if (compact) 56.dp else 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC9B15A),
                        contentColor = Color(0xFF17130A)
                    )
                ) {
                    Text("Guardar partida", fontSize = if (compact) 16.sp else 14.sp, fontWeight = FontWeight.ExtraBold)
                }

                OutlinedButton(
                    onClick = onDiscard,
                    modifier = Modifier.fillMaxWidth().height(if (compact) 38.dp else 46.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2A3440))
                ) {
                    Text("No guardar", fontSize = if (compact) 12.sp else 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF9B9B))
                }
                }
            }
        }
    }
}

@Composable
fun GameEndDialog(
    end: GameEnd,
    isHost: Boolean,
    tournamentActive: Boolean,
    tournamentFinished: Boolean,
    localName: String,
    remoteName: String,
    localPhotoBase64: String = "",
    remotePhotoBase64: String? = null,
    winnerName: String? = null,
    localColor: ChessColor = ChessColor.WHITE, // Color del jugador local
    onNewGameSame: () -> Unit,
    onNewGameRandom: () -> Unit,
    onTournamentNext: () -> Unit,
    onBackToRoom: () -> Unit,
    onReplayPgn: () -> Unit,
    onDismiss: () -> Unit,
    // Guardar con comentario DENTRO de este mismo panel (null = sin guardado).
    // Se guarda al pulsar Guardar o al salir con cualquier acción/cierre.
    onSaveWithComment: ((String) -> Unit)? = null
) {
    var note by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf(false) }
    fun saveIfNeeded() {
        if (!saved && onSaveWithComment != null) {
            onSaveWithComment(note)
            saved = true
        }
    }
    val resultColorStr = if (end.winner == null) "draw" else
        (if (end.winner == ChessColor.WHITE) "white" else "black")

    // Resultado desde la perspectiva del jugador LOCAL
    val localWon = end.winner?.let { it == localColor }
    val localResultLabel = when (localWon) {
        true -> "HAS GANADO"
        false -> "HAS PERDIDO"
        null -> "TABLAS"
    }
    val localResultColor = when (localWon) {
        true -> Color(0xFF3DDC97)  // Green
        false -> Color(0xFFFF6B6B) // Red
        null -> Color(0xFFD29922)  // Gold
    }
    val localResultBgColor = when (localWon) {
        true -> Color(0xFF101A14)
        false -> Color(0xFF1A1212)
        null -> Color(0xFF1A1810)
    }
    val localResultBorderColor = when (localWon) {
        true -> Color(0xFF3DDC97)
        false -> Color(0xFFFF6B6B)
        null -> Color(0xFFD29922)
    }

    val winnerDisplayName = winnerName ?: (when (resultColorStr) {
        "white" -> if (localName.isNotBlank()) localName else "Blancas"
        "black" -> if (remoteName.isNotBlank()) remoteName else "Negras"
        else -> "Empate"
    })

    // En tablet el diálogo no debe ocupar todo el ancho; en móvil sí.
    val isWideEnd = LocalConfiguration.current.screenWidthDp >= 600
    Dialog(
        onDismissRequest = { saveIfNeeded(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            // imePadding: el teclado no tapa el campo de comentario (horizontal)
            modifier = Modifier.fillMaxSize().imePadding().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    // En tablet se limita el ancho; en móvil ocupa todo.
                    .then(if (isWideEnd) Modifier.widthIn(max = 380.dp) else Modifier)
                    .fillMaxWidth()
                    .background(Color(0xFF151B24), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF2C3746), RoundedCornerShape(4.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 620.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                // RESULTADO LOCAL — cabecera tipográfica, sin círculo ni emoji
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .background(localResultBgColor, RoundedCornerShape(2.dp))
                        .border(1.dp, localResultBorderColor.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "RESULTADO",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                            color = localResultColor.copy(alpha = 0.7f)
                        )
                        Text(
                            text = localResultLabel,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = localResultColor,
                            textAlign = TextAlign.Center
                        )
                        // Detalle del ganador (color + nombre)
                        if (resultColorStr != "draw") {
                            Text(
                                text = "${if (resultColorStr == "white") "Blancas" else "Negras"} ganan: $winnerDisplayName",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFE8EAF0),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "Ambos jugadores empataron",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF8B96A5),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Text(
                    text = end.message.ifBlank { "Partida finalizada" },
                    fontSize = 13.sp,
                    color = Color(0xFF8B96A5),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                // Comentario DENTRO del mismo panel de resultado (si hay guardado).
                if (onSaveWithComment != null) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 500) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(2.dp),
                        label = { Text("Comentario (opcional)", fontSize = 12.sp) },
                        placeholder = { Text("Ej.: buena partida, error en el final…", fontSize = 12.sp, color = Color(0xFF8B96A5)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFC9B15A),
                            unfocusedBorderColor = Color(0xFF2B2C31),
                            focusedLabelColor = Color(0xFFC9B15A),
                            cursorColor = Color(0xFFC9B15A)
                        )
                    )
                    if (!saved) {
                        Button(
                            onClick = { saveIfNeeded() },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(2.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0C1A12),
                                contentColor = Color(0xFF2FD36F)
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2FD36F).copy(alpha = 0.55f)),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                        ) {
                            Text("GUARDAR PARTIDA", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, maxLines = 1)
                        }
                    } else {
                        Text(
                            "✓ Guardada en el historial con tu comentario",
                            color = Color(0xFF2FD36F),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (tournamentActive && !tournamentFinished) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF26200F), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFC9B15A), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Torneo en curso · " + (if (isHost) "controlado por el anfitrión" else "controlado por el rival"),
                            fontSize = 11.5.sp,
                            color = Color(0xFFC9B15A),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                if (!isHost && !tournamentActive) {
                    // Invitado: no puede iniciar la siguiente partida; espera al anfitrión
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF26200F), RoundedCornerShape(2.dp))
                            .border(1.dp, Color(0xFFC9B15A), RoundedCornerShape(2.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Esperando al anfitrión… pulsa «Comenzar nueva partida» cuando esté listo.",
                            fontSize = 11.5.sp,
                            color = Color(0xFFC9B15A),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Acciones en cuadrícula de DOS por fila, cada una con su estilo
                // y color: iniciar=verde sólido, nuevo color=ámbar, torneo=violeta,
                // reproducir=azul, volver=pizarra. Al pulsar cualquiera se guarda
                // antes el comentario si aún no se guardó.
                val endActions = mutableListOf<EndAction>()
                if (isHost || tournamentActive) {
                    endActions += EndAction("Iniciar partida", "Mismo color", Color(0xFF1F8A46), true, Icons.Filled.Refresh) { onNewGameSame() }
                    endActions += EndAction("Nuevo color", "Aleatorio", Color(0xFFF2C94C), false, Icons.Outlined.Shuffle) { onNewGameRandom() }
                }
                if (tournamentActive && !tournamentFinished) {
                    endActions += EndAction("Siguiente torneo", "Color alternado", Color(0xFFB79CFF), false, Icons.Filled.Refresh) { onTournamentNext() }
                }
                endActions += EndAction("Reproducir PGN", "Ver la partida", Color(0xFF60A5FA), false, Icons.Filled.PlayArrow) { onReplayPgn() }
                endActions += EndAction("Volver a la sala", "Lobby del rival", Color(0xFF9FB4C7), false, Icons.Filled.Home) { onBackToRoom() }

                endActions.chunked(2).forEach { rowActions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowActions.forEach { act ->
                            EndGameGridButton(act, Modifier.weight(1f)) { saveIfNeeded(); act.onClick() }
                        }
                        if (rowActions.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { saveIfNeeded(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(0.7f).height(38.dp),
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF161A23), contentColor = Color(0xFFEEF1F5))
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text("CERRAR", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Color(0xFF3DDC97))
                        Spacer(Modifier.width(4.dp))
                        Text("→", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3DDC97))
                    }
                }
                }
            }
        }
    }
}

/** Acción del panel de fin de partida (cuadrícula 2 columnas, color propio). */
private data class EndAction(
    val title: String,
    val subtitle: String,
    val color: Color,
    val filled: Boolean,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun EndGameGridButton(action: EndAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val square = RoundedCornerShape(2.dp)
    val contentColor = if (action.filled) Color.White else action.color
    Column(
        modifier = modifier
            .heightIn(min = 78.dp)
            .background(if (action.filled) action.color else action.color.copy(alpha = 0.14f), square)
            .border(1.5.dp, action.color.copy(alpha = if (action.filled) 0.9f else 0.65f), square)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        androidx.compose.material3.Icon(
            imageVector = action.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(26.dp)
        )
        Text(
            action.title.uppercase(),
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            action.subtitle,
            color = if (action.filled) Color.White.copy(alpha = 0.85f) else Color(0xFF8B96A5),
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun EndGameOption(title: String, subtitle: String, enabled: Boolean, highlight: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (enabled) Color(0xFF1B222C) else Color(0xFF12141A), RoundedCornerShape(2.dp))
            .border(1.dp, if (highlight) Color(0xFFC9B15A) else Color(0xFF2A3440), RoundedCornerShape(2.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = if (enabled) Color(0xFFEEF1F5) else Color(0xFF6B6244)
            )
            Text(subtitle, fontSize = 10.sp, color = Color(0xFF8B96A5), maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(if (highlight) Color(0xFF2E3A26) else Color(0xFF1E2A36), RoundedCornerShape(2.dp))
                .border(1.dp, if (highlight) Color(0xFFC9B15A) else Color(0xFF2A3440), RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("→", color = if (highlight) Color(0xFFC9B15A) else Color(0xFF8B96A5), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        }
    }
}

@Composable
fun TournamentEndDialog(
    totalGames: Int,
    localWins: Int,
    remoteWins: Int,
    draws: Int,
    timeControl: String,
    localName: String,
    remoteName: String,
    localPhotoBase64: String?,
    remotePhotoBase64: String?,
    isHost: Boolean,
    onViewProfile: () -> Unit,
    onViewHistory: () -> Unit,
    onNewGame: () -> Unit,
    onNewTournament: () -> Unit,
    onBackToRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    val total = localWins + remoteWins + draws
    val localWinner = localWins > remoteWins
    val remoteWinner = remoteWins > localWins
    val winnerColor = when {
        localWinner -> Color(0xFF3DDC97)
        remoteWinner -> Color(0xFFFF6B6B)
        else -> Color(0xFF5B9DF9)
    }
    val winnerText = when {
        localWinner -> "¡USTED GANA EL TORNEO!"
        remoteWinner -> "¡GANA EL RIVAL!"
        else -> "TORNEO EMPATADO"
    }
    val localDisplayName = localName.ifBlank { "Tú" }
    val remoteDisplayName = remoteName.ifBlank { "Rival" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF12141A), RoundedCornerShape(20.dp))
                .border(2.dp, Color(0xFF3A3524), RoundedCornerShape(20.dp))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF26200F), RoundedCornerShape(14.dp))
                        .border(1.dp, winnerColor, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("TORNEO COMPLETADO", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = winnerColor, letterSpacing = 1.sp)
                        Text(
                            if (total == totalGames) "¡¡$winnerText $totalGames/$totalGames!!" else "Torneo finalizado",
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFC9B15A),
                            textAlign = TextAlign.Center
                        )
                        if (timeControl.isNotBlank()) {
                            Text(timeControl, fontSize = 11.sp, color = Color(0xFF8B96A5), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Tarjetas de ambos jugadores con nombre, foto real y victorias
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentPlayerCard(
                        name = localDisplayName,
                        photo = localPhotoBase64,
                        wins = localWins,
                        isWinner = localWinner,
                        accent = Color(0xFF3DDC97),
                        modifier = Modifier.weight(1f)
                    )
                    TournamentPlayerCard(
                        name = remoteDisplayName,
                        photo = remotePhotoBase64,
                        wins = remoteWins,
                        isWinner = remoteWinner,
                        accent = Color(0xFFFF6B6B),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "PARTIDAS: $total / $totalGames" + if (draws > 0) " · TABLAS: $draws" else "",
                    fontSize = 12.sp, color = Color(0xFF8B96A5), fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TournamentActionButton("Ver perfil", Color(0xFF8AB4FF), Modifier.weight(1f), onViewProfile)
                    TournamentActionButton("Ver historial", Color(0xFFC9B15A), Modifier.weight(1f), onViewHistory)
                }
                if (isHost) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TournamentActionButton("Nueva partida", Color(0xFF3DDC97), Modifier.weight(1f), onNewGame)
                        TournamentActionButton("Nuevo torneo", Color(0xFFC9B15A), Modifier.weight(1f), onNewTournament)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF151C25), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF232C38), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "El anfitrión puede configurar una nueva partida o torneo.",
                            fontSize = 11.5.sp, color = Color(0xFF8B96A5), fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Button(
                    onClick = onBackToRoom,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F0F0F), contentColor = Color(0xFFEEF1F5))
                ) { Text("Volver a la sala", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEEF1F5)) }
            }
        }
    }
}

@Composable
private fun TournamentPlayerCard(
    name: String,
    photo: String?,
    wins: Int,
    isWinner: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(if (isWinner) Color(0xFF20281C) else Color(0xFF151C25), RoundedCornerShape(14.dp))
            .border(if (isWinner) 2.dp else 1.dp, if (isWinner) accent else Color(0xFF232C38), RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TournamentAvatar(photo = photo, name = name, size = 52, accent = accent, isWinner = isWinner)
        Text(
            name,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFEEF1F5),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .background(if (isWinner) accent else Color(0xFF232C38), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                if (wins == 1) "1 victoria" else "$wins victorias",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isWinner) Color(0xFF10140F) else Color(0xFFC9D2DE)
            )
        }
    }
}

@Composable
private fun TournamentAvatar(photo: String?, name: String, size: Int, accent: Color, isWinner: Boolean) {
    val bmp = remember(photo) { decodePhoto(photo)?.asImageBitmap() }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(0xFF1B222C), CircleShape)
            .border(if (isWinner) 3.dp else 1.dp, if (isWinner) accent else Color(0xFF2A3440), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                name.trim().take(1).ifBlank { "?" }.uppercase(),
                fontSize = (size / 2.6f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
    }
}

@Composable
private fun TournamentActionButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F0F0F), contentColor = accent)
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
    }
}

// ---------- Promoción ----------

private fun pieceRes(pieceType: PieceType, color: ChessColor): Int = when (pieceType) {
    PieceType.PAWN -> if (color == ChessColor.WHITE) R.drawable.piece_wp else R.drawable.piece_bp
    PieceType.KNIGHT -> if (color == ChessColor.WHITE) R.drawable.piece_wn else R.drawable.piece_bn
    PieceType.BISHOP -> if (color == ChessColor.WHITE) R.drawable.piece_wb else R.drawable.piece_bb
    PieceType.ROOK -> if (color == ChessColor.WHITE) R.drawable.piece_wr else R.drawable.piece_br
    PieceType.QUEEN -> if (color == ChessColor.WHITE) R.drawable.piece_wq else R.drawable.piece_bq
    PieceType.KING -> if (color == ChessColor.WHITE) R.drawable.piece_wk else R.drawable.piece_bk
}

@Composable
fun PromotionPieceDialog(
    localColor: ChessColor,
    pieceSet: PieceSet = PieceSet.DEFAULT,
    onPromote: (PieceType) -> Unit,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF12141A), RoundedCornerShape(20.dp))
                .border(2.dp, Color(0xFF3A3524), RoundedCornerShape(20.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (localColor == ChessColor.WHITE) "Peón BLANCO promueve" else "Peón NEGRO promueve",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (localColor == ChessColor.WHITE) Color(0xFFECECF4) else Color(0xFF141414),
                    textAlign = TextAlign.Center
                )
                Text("Elige la pieza", fontSize = 12.5.sp, color = Color(0xFF8B96A5), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(PieceType.BISHOP, PieceType.ROOK, PieceType.KNIGHT, PieceType.QUEEN).forEach { pt ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable { onPromote(pt) }
                        ) {
                            if (pieceSet == PieceSet.LICHESS || pieceSet.resKey != null) {
                                androidx.compose.foundation.Image(
                                    painter = painterResource(id = pieceResource(LocalContext.current, Piece(pt, localColor), pieceSet)),
                                    contentDescription = pt.name,
                                    modifier = Modifier.size(46.dp)
                                )
                            } else {
                                com.bchess.android.ui.components.PieceIcon(
                                    piece = Piece(pt, localColor),
                                    modifier = Modifier.size(46.dp),
                                    pieceSet = pieceSet
                                )
                            }
                            Text(
                                pt.name.take(1).uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF8B96A5)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F0F0F))
                ) {
                    Text("Cancelar", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6B6B))
                }
            }
        }
    }
}
