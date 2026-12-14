/*
 * B-Chess · © S4moth
 * Conexiones: centro de la sesión activa (BT / P2P / IP).
 *
 * Estilo alineado con el B-Chess Desktop ACTUAL (css/app.css @ db79e7a):
 *  - Selector de transporte: tiles ".conn-mode" (icono + nombre + estado),
 *    el activo se resalta en verde #2FD36F / texto #9FE0BA.
 *  - Acciones: grid 2 columnas de tiles ".online-tile" (icono verde
 *    #6FAE8F, título en negrita, subtítulo atenuado, hover/press con borde
 *    verde), no botones dorados.
 *  - Barra de estado ".conn-status-bar" / píldoras ".conn-focus" con punto
 *    verde brillante cuando hay algo conectado.
 *  - El dorado #CFA64F se reserva para el CTA principal (".btn-primary").
 *
 * - Con conexión: ver el perfil del rival, seguir configurando la partida
 *   (Sala) o volver a ella si está en curso. Cerrar esta pantalla NO cierra
 *   la conexión.
 * - Sin conexión: selector de transporte + acciones contextuales + torneos.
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

/** Transporte seleccionado en el selector de modos (como las pestañas del Desktop). */
private enum class TransportMode { BLUETOOTH, P2P, LAN }

/** Especificación visual de un modo: icono, nombre, subtítulo y color propio. */
private data class ModeSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val name: String,
    val sub: String,
    val accent: Color
)

/** Dato de una baldosa de acción (patrón .online-tile del Desktop). */
private data class ActionTileData(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

// ===== Paleta B-Chess Desktop actual (css/app.css :root @ db79e7a) =====
private val Bg = Color(0xFF000000)          // fondo de la app
private val Panel = Color(0xFF101012)       // paneles / tiles (--panel-2)
private val PanelDeep = Color(0xFF0A0A0B)   // paneles hundidos (--panel)
private val Line = Color(0xFF1D1E21)        // borde fino (--line)
private val Line2 = Color(0xFF2B2C31)       // borde algo más visible (--line-2)
private val TextMain = Color(0xFFE6E6E6)    // --text
private val TextMuted = Color(0xFF9AA0AB)   // --muted
private val TextDim = Color(0xFF6B7280)
private val Gold = Color(0xFFCFA64F)        // --accent (CTA principal)
private val GoldDim = Color(0x24CFA64F)     // rgba(207,166,79,0.14)
private val GoldBorder = Color(0x80CFA64F)  // 50% alpha
// Verde de conexión (el acento del Desktop actual para todo lo que es "conectividad")
private val OkGreen = Color(0xFF6FAE8F)     // --ok
private val LiveGreen = Color(0xFF2FD36F)   // verde "en vivo" (antenas / focus pills)
private val LiveGreenSoft = Color(0xFF9FE0BA)
private val LiveGreenDim = Color(0x142FD36F)   // rgba(47,211,111,0.08)
private val LiveGreenBorder = Color(0x802FD36F) // rgba(47,211,111,0.5)
private val Danger = Color(0xFFD08D82)

private val CardShape = RoundedCornerShape(2.dp)
private val ButtonShape = RoundedCornerShape(2.dp)
private val TileShape = RoundedCornerShape(2.dp)
private val ModeShape = RoundedCornerShape(2.dp)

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
    var mode by remember { mutableStateOf<TransportMode?>(null) }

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
            shape = RoundedCornerShape(2.dp),
            border = BorderStroke(1.dp, Line2),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp)
        ) {
            Text("‹ Volver", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }

        // ===== Cabecera =====
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Conexiones",
                    color = TextMain,
                    fontSize = 28.sp,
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
            // ===== Selector de transporte (como .conn-mode del Desktop) =====
            SectionLabel("MODO DE CONEXIÓN")
            ModeSelector(selected = mode, onSelect = { selected -> mode = if (mode == selected) null else selected })

            // ===== Acciones del modo elegido (solo al entrar al botón) =====
            if (mode != null) {
                SectionLabel("ACCIÓN")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val actions = when (mode) {
                        TransportMode.BLUETOOTH -> listOf(
                            ActionTileData(Icons.Outlined.AddCircle, "Crear partida", "Sé anfitrión: muestra tu QR", onCreateMatch),
                            ActionTileData(Icons.Outlined.Search, "Unirme", "Busca anfitriones o escanea su QR", onSearchMatch)
                        )
                        TransportMode.P2P -> listOf(
                            ActionTileData(Icons.Outlined.AddCircle, "Crear sala", "Código para tu rival", onPlayOnline),
                            ActionTileData(Icons.Outlined.Search, "Unirme con código", "El anfitrión te comparte el código", onPlayOnline)
                        )
                        TransportMode.LAN -> listOf(
                            ActionTileData(Icons.Outlined.Lan, "Crear sala LAN", "En tu red local (IP:puerto)", onPlayLan),
                            ActionTileData(Icons.Outlined.Search, "Unirme (LAN)", "IP:puerto del anfitrión", onPlayLan)
                        )
                        null -> emptyList()
                    }
                    actions.forEach { spec -> ActionTile(spec, Modifier.weight(1f)) }
                }
            }

            // ===== Torneos =====
            SectionLabel("TORNEOS")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(
                    ActionTileData(Icons.Outlined.EmojiEvents, "Crear torneo", "Bluetooth, P2P o LAN", { showTournamentDialog = true }),
                    Modifier.weight(1f),
                    tint = Gold
                )
                ActionTile(
                    ActionTileData(Icons.Outlined.History, "Guardados", "Historial y resultados", onTournamentHistory),
                    Modifier.weight(1f),
                    tint = Gold
                )
            }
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

    // Barra de estado ".conn-focus": qué está en vivo ahora mismo
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FocusPill(text = networkModeName, on = true)
        FocusPill(text = if (isHost) "Anfitrión" else "Invitado", on = true)
        FocusPill(text = if (gameInProgress) "Partida en curso" else "En sala", on = gameInProgress)
    }

    // Perfil del rival
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onViewRivalProfile),
        shape = CardShape,
        color = Panel,
        border = BorderStroke(1.dp, Line)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RemoteAvatarMini(remoteProfile?.photoBase64, rivalName)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Ver perfil de $rivalName",
                    color = TextMain,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$networkModeName · ${if (isHost) "Anfitrión" else "Invitado"}",
                    color = TextMuted,
                    fontSize = 12.5.sp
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

    // Acción principal: con partida en curso es un botón verde rectangular
    // estilo rail de Desktop (distinto del dorado de configurar), y sin
    // partida mantiene la baldosa dorada de configuración.
    if (gameInProgress) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .background(Color(0xFF0C1A10), RoundedCornerShape(2.dp))
                .border(1.dp, Color(0xFF00CA02), RoundedCornerShape(2.dp))
                .clickable(onClick = onBackToGame)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(Color(0xFF00CA02).copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                    .border(1.dp, Color(0xFF00CA02).copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = Color(0xFF00CA02),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "VOLVER A LA PARTIDA",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    "LA PARTIDA SIGUE EN CURSO",
                    color = Color(0xFF00CA02),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF00CA02),
                modifier = Modifier.size(20.dp)
            )
        }
    } else {
        BigAction(
            icon = Icons.Outlined.AddCircle,
            title = "Configurar partida",
            subtitle = if (isHost) "Elige modo y reloj; el rival te espera"
            else "Espera a que el anfitrión inicie la partida",
            primary = true,
            onClick = onConfigureMatch
        )
    }

    // Finalizar conexión (botón de peligro, estilo Desktop)
    DangerButton(
        text = "Finalizar conexión",
        onClick = onFinishConnection
    )
}

// =====================================================================
// Piezas de estilo (tema B-Chess Desktop actual)
// =====================================================================

/** Selector de transporte: tiles ".conn-mode". El activo se resalta en verde. */
@Composable
private fun ModeSelector(selected: TransportMode?, onSelect: (TransportMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        // Cada transporte con su color: Bluetooth=azul, P2P=violeta, LAN=cyan
        val items = listOf(
            TransportMode.BLUETOOTH to ModeSpec(Icons.Outlined.Bluetooth, "Bluetooth", "Cercanos", Color(0xFF60A5FA)),
            TransportMode.P2P to ModeSpec(Icons.Outlined.Public, "P2P", "Internet", Color(0xFFA78BFA)),
            TransportMode.LAN to ModeSpec(Icons.Outlined.Lan, "Red local", "IP:puerto", Color(0xFF22D3EE))
        )
        items.forEach { (id, spec) ->
            val active = id == selected
            val icon = spec.icon; val name = spec.name; val sub = spec.sub; val accent = spec.accent
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ModeShape)
                    .background(if (active) accent.copy(alpha = 0.16f) else Panel)
                    .border(1.5.dp, if (active) accent.copy(alpha = 0.7f) else Line, ModeShape)
                    .clickable { onSelect(id) }
                    .padding(vertical = 20.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = name,
                    tint = if (active) accent else TextMuted,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    name.uppercase(),
                    color = if (active) accent else TextMain,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
                Text(sub, color = TextMuted, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** Baldosa de acción ".online-tile": icono grande, título y descripción. */
@Composable
private fun ActionTile(spec: ActionTileData, modifier: Modifier = Modifier, tint: Color = OkGreen) {
    Column(
        modifier = modifier
            .clip(TileShape)
            .background(Panel)
            .border(1.dp, Line, TileShape)
            .clickable(onClick = spec.onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .heightIn(min = 132.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            spec.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(34.dp)
        )
        Text(
            spec.title,
            color = TextMain,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.3.sp,
            maxLines = 2
        )
        Text(
            spec.subtitle,
            color = TextMuted,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2
        )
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp).clickable(onClick = onClick),
        shape = ButtonShape,
        color = Panel,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onClick),
        shape = ButtonShape,
        color = Color(0xFF140E0E),
        border = BorderStroke(1.dp, Danger.copy(alpha = 0.45f))
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(text, color = Danger, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
    val size = if (big) 56.dp else 46.dp
    Box(
        Modifier.size(size).clip(TileShape).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(if (big) 30.dp else 24.dp))
    }
}

/** Etiqueta de sección en mayúsculas (estilo Desktop). */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = TextDim,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.6.sp,
        modifier = Modifier.padding(start = 2.dp, top = 2.dp)
    )
}

/** Píldora de estado estilo ".conn-focus" del Desktop (punto verde brillante si hay conexión). */
@Composable
private fun StatusPill(connected: Boolean) {
    FocusPill(
        text = if (connected) "Conectado" else "Sin conexión",
        on = connected
    )
}

/** Píldora ".conn-focus": apagada = gris, encendida = verde con glow. */
@Composable
private fun FocusPill(text: String, on: Boolean) {
    val border = if (on) LiveGreenBorder else Color(0x29FFFFFF)
    val bg = if (on) LiveGreenDim else Color(0x0DFFFFFF)
    val dot = if (on) LiveGreen else Color(0xFF5A5A5A)
    val content = if (on) LiveGreenSoft else TextMuted
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Text(text, color = content, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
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
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        IconTile(icon = icon, tint = Gold, background = GoldDim)
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = TextMuted, fontSize = 12.5.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = Gold, modifier = Modifier.size(18.dp))
    }
}
