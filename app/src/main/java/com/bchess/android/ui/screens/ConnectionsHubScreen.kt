/*
 * B-Chess · © S4moth
 * Conexiones: centro de la sesión activa (BT / P2P / IP).
 *
 * Estilo inspirado en B-Chess Desktop: fondo negro puro, paneles casi negros,
 * bordes finos #1D1E21, acento dorado #CFA64F, tipografía Inter-like y
 * botones con esquinas cerradas (10 dp).
 *
 * - Con conexión: ver el perfil del rival, seguir configurando la partida
 *   (Sala) o volver a ella si está en curso. Cerrar esta pantalla NO cierra
 *   la conexión.
 * - Sin conexión: botones grandes con iconos, secciones claras y torneos.
 */

package com.bchess.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ChevronRight

// ===== Paleta B-Chess Desktop (css/app.css :root) =====
private val Bg = Color(0xFF000000)          // fondo de la app
private val Panel = Color(0xFF101012)       // paneles / tarjetas
private val PanelDeep = Color(0xFF0A0A0B)   // paneles hundidos / secundarios
private val Line = Color(0xFF1D1E21)        // borde fino
private val LineSoft = Color(0xFF16171A)    // separador interno
private val Line2 = Color(0xFF2B2C31)       // borde algo más visible
private val TextMain = Color(0xFFE6E6E6)
private val TextMuted = Color(0xFF9AA0AB)
private val TextDim = Color(0xFF6B7280)
private val Gold = Color(0xFFCFA64F)
private val GoldDim = Color(0x24CFA64F)     // rgba(207,166,79,0.14)
private val GoldBorder = Color(0x80CFA64F)  // 50% alpha
private val OkGreen = Color(0xFF6FAE8F)
private val Danger = Color(0xFFD08D82)

private val CardShape = RoundedCornerShape(12.dp)
private val ButtonShape = RoundedCornerShape(8.dp)
private val TileShape = RoundedCornerShape(10.dp)

@Composable
fun ConnectionsHubScreen(
    connected: Boolean,
    networkModeName: String,
    isHost: Boolean,
    localName: String,
    remoteName: String,
    remoteProfile: com.bchess.android.data.RemoteProfile?,
    gameInProgress: Boolean,
    lobby: com.bchess.android.data.LobbyState = com.bchess.android.data.LobbyState(),
    onViewRivalProfile: () -> Unit,
    onConfigureMatch: () -> Unit,
    onBackToGame: () -> Unit,
    onFinishConnection: () -> Unit,
    onCreateMatch: () -> Unit,
    onSearchMatch: () -> Unit,
    onPlayOnline: () -> Unit,
    onPlayLan: () -> Unit,
    onTournamentHistory: () -> Unit,
    onStartTournament: (String) -> Unit,
    onBack: () -> Unit
) {
    var showTournamentDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Volver
        TextButton(
            onClick = onBack,
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Text("‹ Volver", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }

        // ===== Cabecera =====
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Conexiones",
                    color = TextMain,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp
                )
                Text(
                    if (connected) "Sesión en curso" else "Elige cómo jugar",
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
            Spacer(Modifier.weight(1f))
            StatusPill(connected)
        }

        if (connected) {
            ConnectedContent(
                isHost = isHost,
                remoteName = remoteName,
                remoteProfile = remoteProfile,
                networkModeName = networkModeName,
                gameInProgress = gameInProgress,
                lobby = lobby,
                onViewRivalProfile = onViewRivalProfile,
                onConfigureMatch = onConfigureMatch,
                onBackToGame = onBackToGame,
                onFinishConnection = onFinishConnection
            )
        } else {
            // ===== Bluetooth (prioridad alta) =====
            SectionLabel("POR BLUETOOTH")
            BigAction(
                icon = Icons.Outlined.Bluetooth,
                title = "Crear partida Bluetooth",
                subtitle = "Sé anfitrión: muestra tu QR o espera al invitado",
                primary = true,
                onClick = onCreateMatch
            )
            RowActionCard(
                rows = listOf(
                    IconRowSpec(
                        icon = Icons.Outlined.Search,
                        title = "Unirse a un móvil",
                        subtitle = "Busca anfitriones cercanos o escanea su QR",
                        onClick = onSearchMatch
                    )
                )
            )

            // ===== En línea / red local =====
            SectionLabel("EN LÍNEA Y RED LOCAL")
            RowActionCard(
                rows = listOf(
                    IconRowSpec(
                        icon = Icons.Outlined.Public,
                        title = "Peer-to-Peer",
                        subtitle = "Juega en línea con un código de sala",
                        onClick = onPlayOnline
                    ),
                    IconRowSpec(
                        icon = Icons.Outlined.Lan,
                        title = "Red local",
                        subtitle = "Cross-play con B-Chess Desktop (IP:puerto)",
                        onClick = onPlayLan
                    )
                )
            )

            // ===== Torneos =====
            SectionLabel("TORNEOS")
            RowActionCard(
                rows = listOf(
                    IconRowSpec(
                        icon = Icons.Outlined.EmojiEvents,
                        title = "Crear torneo",
                        subtitle = "Elige Bluetooth, P2P o red local",
                        onClick = { showTournamentDialog = true }
                    ),
                    IconRowSpec(
                        icon = Icons.Outlined.History,
                        title = "Torneos guardados",
                        subtitle = "Historial y resultados de tus series",
                        onClick = onTournamentHistory
                    )
                )
            )
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showTournamentDialog) {
        TournamentDialog(
            onSelect = { kind ->
                showTournamentDialog = false
                onStartTournament(kind)
            },
            onDismiss = { showTournamentDialog = false }
        )
    }
}

@Composable
private fun ConnectedContent(
    isHost: Boolean,
    remoteName: String,
    remoteProfile: com.bchess.android.data.RemoteProfile?,
    networkModeName: String,
    gameInProgress: Boolean,
    lobby: com.bchess.android.data.LobbyState,
    onViewRivalProfile: () -> Unit,
    onConfigureMatch: () -> Unit,
    onBackToGame: () -> Unit,
    onFinishConnection: () -> Unit
) {
    val rivalName = remoteName.ifBlank { "Rival" }

    // Perfil del rival
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onViewRivalProfile),
        shape = CardShape,
        color = Panel,
        border = BorderStroke(1.dp, Line)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RemoteAvatarMini(remoteProfile?.photoBase64, rivalName)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Ver perfil de $rivalName",
                    color = TextMain,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$networkModeName · ${if (isHost) "Anfitrión" else "Invitado"}",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = TextDim,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    // Acción principal (dorado, estilo botón primario de Desktop)
    BigAction(
        icon = if (gameInProgress) Icons.Outlined.EmojiEvents else Icons.Outlined.AddCircle,
        title = if (gameInProgress) "Volver a la partida" else "Configurar partida",
        subtitle = if (gameInProgress) "La partida sigue en curso"
        else if (isHost) "Elige modo y reloj; el rival te espera"
        else "Espera a que el anfitrión inicie la partida",
        primary = true,
        onClick = if (gameInProgress) onBackToGame else onConfigureMatch
    )

    // Finalizar conexión (botón de peligro, estilo Desktop)
    DangerButton(
        text = "Finalizar conexión",
        onClick = onFinishConnection
    )
}

// =====================================================================
// Piezas de estilo (tema B-Chess Desktop)
// =====================================================================

/** Fila de datos para una card de acciones: icono en baldosa, textos y chevron. */
private data class IconRowSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

@Composable
private fun RowActionCard(rows: List<IconRowSpec>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = Panel,
        border = BorderStroke(1.dp, Line)
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(LineSoft))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = row.onClick)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconTile(icon = row.icon, tint = Gold, background = GoldDim)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(row.title, color = TextMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            row.subtitle,
                            color = TextMuted,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = TextDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** Botón grande de acción. [primary] = estilo botón primario Desktop (borde y texto dorados). */
@Composable
private fun BigAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    primary: Boolean,
    onClick: () -> Unit
) {
    val border = if (primary) GoldBorder else Line
    val iconTint = if (primary) Gold else TextMuted
    val iconBg = if (primary) GoldDim else Color(0xFF17181B)
    val titleColor = if (primary) Gold else TextMain
    val chevron = if (primary) Gold else TextDim
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClick = onClick),
        shape = ButtonShape,
        color = Panel,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconTile(icon = icon, tint = iconTint, background = iconBg, big = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    color = titleColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp
                )
                Text(subtitle, color = TextMuted, fontSize = 11.5.sp, maxLines = 2)
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = chevron,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Botón de peligro estilo Desktop: fondo casi negro, borde rojizo, texto salmón. */
@Composable
private fun DangerButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable(onClick = onClick),
        shape = ButtonShape,
        color = Color(0xFF140E0E),
        border = BorderStroke(1.dp, Danger.copy(alpha = 0.45f))
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(text, color = Danger, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
        }
    }
}

/** Cuadro de icono (baldosa) al estilo Desktop. */
@Composable
private fun IconTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    background: Color,
    big: Boolean = false
) {
    val size = if (big) 46.dp else 40.dp
    Box(
        Modifier.size(size).clip(TileShape).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(if (big) 24.dp else 21.dp))
    }
}

/** Etiqueta de sección en mayúsculas (estilo Desktop). */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = TextDim,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.6.sp,
        modifier = Modifier.padding(start = 2.dp, top = 2.dp)
    )
}

/** Píldora de estado de conexión. */
@Composable
private fun StatusPill(connected: Boolean) {
    val dot = if (connected) OkGreen else TextDim
    val text = if (connected) "Conectado" else "Sin conexión"
    val bg = if (connected) Color(0x1F6FAE8F) else Panel
    val border = if (connected) OkGreen.copy(alpha = 0.45f) else Line2
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Text(
            text,
            color = if (connected) OkGreen else TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TournamentDialog(
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Panel,
            border = BorderStroke(1.dp, Line2)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Crear torneo",
                        color = TextMain,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Elige el tipo de conexión. Configurarás las partidas en la sala.",
                        color = TextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
                TournamentChoice(Icons.Outlined.Bluetooth, "Bluetooth", "Dispositivos cercanos") { onSelect("bt") }
                TournamentChoice(Icons.Outlined.Public, "Peer-to-Peer", "Internet con código de sala") { onSelect("p2p") }
                TournamentChoice(Icons.Outlined.Computer, "Red local / PC", "IP:puerto") { onSelect("lan") }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Cancelar", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TournamentChoice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ButtonShape)
            .background(PanelDeep)
            .border(1.dp, Line, ButtonShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        IconTile(icon = icon, tint = Gold, background = GoldDim)
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = TextMuted, fontSize = 11.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = Gold, modifier = Modifier.size(18.dp))
    }
}
