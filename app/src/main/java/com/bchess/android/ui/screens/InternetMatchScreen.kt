package com.bchess.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.draw.clip
import com.bchess.android.data.BtState
import com.bchess.android.network.TcpBridgeNetwork
import com.bchess.android.ui.qr.QrPairingTarget
import com.bchess.android.ui.qr.QrPayload
import com.bchess.android.ui.qr.QrScanDialog
import com.bchess.android.ui.qr.QrShowDialog
import com.bchess.android.ui.qr.QrTransport
import com.bchess.android.ui.qr.pairingTarget

private val ScreenBg = Color(0xFF101416)
private val SurfaceColor = Color(0xFF1A2021)
private val SurfaceMuted = Color(0xFF202726)
private val ScreenText = Color(0xFFF0F3F1)
private val ScreenMuted = Color(0xFFAAB5B1)
private val ScreenAccent = Color(0xFF789889)
private val ScreenLine = Color(0xFF303A39)
private val ScreenError = Color(0xFFD98B86)
private val ScreenGold = Color(0xFFC9B15A)

/**
 * Conexión por P2P. Dos "transportes" en la misma pantalla:
 * - Internet: sala con código (Firebase solo en el apretón de manos).
 * - Red local / PC: TCP directo por IP:puerto — cross-play con la app de PC
 *   (misma red WiFi, o la misma PC con dos instancias en 127.0.0.1).
 *
 * Una vez conectado, el juego pasa a la sala (RoomScreen) igual que en Bluetooth.
 */
@Composable
fun InternetMatchScreen(
    state: BtState,
    matchId: String?,
    playerName: String,
    error: String?,
    onCreateMatch: (String) -> Unit,
    onJoinMatch: (String) -> Unit,
    onCancelCreate: () -> Unit = {},
    onCancelJoin: () -> Unit = {},
    tcpState: BtState = BtState.IDLE,
    tcpMatchId: String? = null,
    tcpError: String? = null,
    onCreateTcp: (String) -> Unit = {},
    onJoinTcp: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onFinishConnection: () -> Unit = {},
    initialTab: String = "web"
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) } // "web" | "lan"
    var mode by remember { mutableStateOf<String?>(null) } // null | "create" | "join"
    var customCode by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var lanMode by remember { mutableStateOf<String?>(null) } // null | "host" | "join"
    var lanIp by remember { mutableStateOf("") }
    var lanPort by remember { mutableStateOf(TcpBridgeNetwork.DEFAULT_PORT.toString()) }
    var copied by remember { mutableStateOf(false) }
    var copiedLan by remember { mutableStateOf<String?>(null) }
    var showConnectionSuccess by remember { mutableStateOf(false) }
    // Emparejamiento por QR (P2P y red local).
    var qrPayload by remember { mutableStateOf<QrPayload?>(null) }
    var scanningQr by remember { mutableStateOf(false) }
    val localIps = remember { TcpBridgeNetwork.localIpv4() }
    val clipboard = LocalClipboardManager.current
    val waiting = state == BtState.WAITING_HOST
    val connecting = state == BtState.CONNECTING
    val connected = state == BtState.CONNECTED
    val lanWaiting = tcpState == BtState.WAITING_HOST
    val lanConnecting = tcpState == BtState.CONNECTING
    val lanConnected = tcpState == BtState.CONNECTED
    val activeError = if (tab == "lan") tcpError else error

    // Si hay un matchId activo y estamos en WAITING_HOST, mostrar "Reanudar espera"
    val hasActiveRoom = matchId != null && waiting

    if (copied) {
        LaunchedEffect(copied) {
            kotlinx.coroutines.delay(2200)
            copied = false
        }
    }
    if (copiedLan != null) {
        LaunchedEffect(copiedLan) {
            kotlinx.coroutines.delay(2200)
            copiedLan = null
        }
    }

    // Mostrar mensaje de éxito de conexión cuando se conecta
    LaunchedEffect(connected, lanConnected) {
        if (connected || lanConnected) {
            showConnectionSuccess = true
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ScreenBg).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onBack,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
            ) {
                Text("Volver", fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("PEER-TO-PEER", color = ScreenMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Jugar Peer-to-Peer", color = ScreenText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(
                if (tab == "lan") "Conexión directa por IP:puerto · $playerName"
                else "Conexión directa dispositivo a dispositivo · $playerName",
                color = ScreenMuted, fontSize = 13.sp
            )
        }

        // ---- Elegir transporte ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceColor, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val transports = listOf("web" to "Internet", "lan" to "Red local / PC")
            for ((id, label) in transports) {
                val selected = tab == id
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) ScreenAccent else Color.Transparent)
                        .clickable { tab = id }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) Color(0xFF10201A) else ScreenMuted,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == "web") {
                if (!waiting && !connecting && mode == null) {
                    if (hasActiveRoom) {
                        // ---- Sala activa: reanudar espera ----
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceColor,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("SALA ACTIVA", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                                Text(
                                    "Tienes una sala esperando invitado (código: $matchId). Puedes reanudar la espera o cancelar.",
                                    color = ScreenMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 17.sp
                                )
                                Text(
                                    matchId!!,
                                    color = ScreenGold,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    letterSpacing = 1.5.sp
                                )
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(matchId!!))
                                        copied = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (copied) ScreenAccent else ScreenLine),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (copied) ScreenAccent else ScreenText),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (copied) "¡Copiada!" else "Copiar código",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        qrPayload = QrPayload(
                                            transport = QrTransport.P2P,
                                            codeComplete = matchId ?: "",
                                            codeShort = (matchId ?: "").take(6)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                                ) {
                                    Text("Mostrar QR", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = ScreenAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text("Esperando al invitado…", color = ScreenMuted, fontSize = 13.sp)
                                }
                                TextButton(onClick = { onCancelCreate() }) {
                                    Text("Cancelar sala", color = ScreenError, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        // ---- Elegir rol ----
                        Button(
                            onClick = { mode = "create" },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Crear partida", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                                Text("Elige tu código o genera uno automático", fontSize = 12.sp, color = Color(0xFF3A2E14))
                            }
                        }

                        OutlinedButton(
                            onClick = { mode = "join" },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("Unirme con código", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Pega el código del anfitrión", fontSize = 12.sp, color = ScreenMuted)
                            }
                        }
                    }
                }

            // ---- Vista de creación (anfitrión) ----
            if (mode == "create" || waiting) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceColor,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (matchId == null && !waiting) {
                            // Formulario: código propio opcional
                            Text("CREAR SALA", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                            Text(
                                "Puedes elegir tu propio código para compartirlo con tu rival. Déjalo vacío para generar uno automático.",
                                color = ScreenMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 17.sp
                            )
                            OutlinedTextField(
                                value = customCode,
                                onValueChange = { input ->
                                    customCode = input.filter { it.isLetterOrDigit() }.take(12).uppercase()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(10.dp),
                                label = { Text("Código propio (opcional)", color = ScreenMuted, fontSize = 12.sp) },
                                placeholder = { Text("Ej. CLUBAJEDREZ", color = ScreenMuted.copy(alpha = 0.6f), fontSize = 12.sp) },
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ScreenAccent,
                                    unfocusedBorderColor = ScreenLine,
                                    focusedTextColor = ScreenText,
                                    unfocusedTextColor = ScreenText
                                )
                            )
                            Button(
                                onClick = { onCreateMatch(customCode.ifBlank { "" }) },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A))
                            ) {
                                Text("Crear sala", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                            Text(
                                "Déjalo vacío para generar un código automáticamente",
                                color = ScreenMuted.copy(alpha = 0.7f),
                                fontSize = 10.5.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 15.sp
                            )
                            OutlinedButton(
                                onClick = { onCreateMatch("") },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                            ) {
                                Text("Crear con código automático", fontSize = 13.sp)
                            }
                            TextButton(onClick = { mode = null; customCode = "" }) {
                                Text("Cancelar", color = ScreenMuted, fontSize = 13.sp)
                            }
                        } else if (matchId == null) {
                            CircularProgressIndicator(color = ScreenAccent, modifier = Modifier.size(28.dp))
                            Text("Generando partida…", color = ScreenMuted, fontSize = 13.sp)
                        } else {
                            Text("CÓDIGO DE PARTIDA", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                            Text(
                                matchId,
                                color = ScreenGold,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                letterSpacing = 1.5.sp
                            )
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(matchId!!))
                                    copied = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (copied) ScreenAccent else ScreenLine),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (copied) ScreenAccent else ScreenText),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (copied) "¡Copiada!" else "Copiar código",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    qrPayload = QrPayload(
                                        transport = QrTransport.P2P,
                                        codeComplete = matchId ?: "",
                                        codeShort = (matchId ?: "").take(6)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Text("Mostrar QR", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            if (waiting) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(color = ScreenAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Esperando al invitado…", color = ScreenMuted, fontSize = 13.sp)
                                    }
                                    TextButton(onClick = { onCancelCreate() }) {
                                        Text("Cancelar sala", color = ScreenError, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---- Vista de unión (invitado) ----
            if (mode == "join" || connecting) {
                // (contenido web)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceColor,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("CÓDIGO DEL ANFITRIÓN", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                        Text("Pega aquí el código completo que te envió el anfitrión", color = ScreenMuted, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = { input ->
                                    val t = input.trim()
                                    joinCode = if (t.startsWith("-")) t else t.filter { it.isLetterOrDigit() }.uppercase().take(24)
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = false,
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(10.dp),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ScreenAccent,
                                    unfocusedBorderColor = ScreenLine,
                                    focusedTextColor = ScreenText,
                                    unfocusedTextColor = ScreenText
                                ),
                                placeholder = {
                                    Text("Pega el código del anfitrión aquí...", color = ScreenMuted.copy(alpha = 0.7f), fontSize = 13.sp)
                                }
                            )
                            TextButton(
                                onClick = {
                                    clipboard.getText()?.let { txt ->
                                        val t = txt.toString().trim()
                                        joinCode = if (t.startsWith("-")) t else t.filter { it.isLetterOrDigit() }.uppercase().take(24)
                                    }
                                },
                                enabled = joinCode.isNotBlank()
                            ) {
                                Text("Pegar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Button(
                            onClick = { onJoinMatch(joinCode) },
                            enabled = joinCode.trim().length >= 4 && !connecting,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A)),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (connecting) {
                                    CircularProgressIndicator(color = Color(0xFF17130A), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("Conectando…", fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Conectar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { scanningQr = true },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                        ) {
                            Text("Escanear QR del anfitrión", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    if (connecting) {
                        TextButton(onClick = onCancelJoin) {
                            Text("Cancelar conexión", color = ScreenError, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(onClick = { mode = null; joinCode = "" }) {
                            Text("Cancelar", color = ScreenMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
            } // fin pestaña Internet

            // ===== Pestaña Red local / PC (TCP directo) =====
            if (tab == "lan") {
                if (!lanWaiting && !lanConnecting && lanMode == null && !lanConnected) {
                    // ---- Elegir rol ----
                    Button(
                        onClick = { lanMode = "host" },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Abrir sala", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            Text("El PC se une a esta sala por IP:puerto", fontSize = 12.sp, color = Color(0xFF3A2E14))
                        }
                    }
                    OutlinedButton(
                        onClick = { lanMode = "join" },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text("Unirme a PC", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Ingresa la IP y el puerto del PC", fontSize = 12.sp, color = ScreenMuted)
                        }
                    }
                }

                // ---- Vista de anfitrión ----
                if (lanMode == "host" || lanWaiting) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceColor,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!lanWaiting) {
                                Text("ABRIR SALA", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                                Text(
                                    "Abre la sala y comparte tu IP y puerto con el PC. En la app de PC elige «Unirme a una sala» con esos datos.",
                                    color = ScreenMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 17.sp
                                )
                                OutlinedTextField(
                                    value = lanPort,
                                    onValueChange = { v -> lanPort = v.filter { it.isDigit() }.take(5) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    label = { Text("Puerto", color = ScreenMuted, fontSize = 12.sp) },
                                    placeholder = { Text("${TcpBridgeNetwork.DEFAULT_PORT}", color = ScreenMuted.copy(alpha = 0.6f), fontSize = 13.sp) },
                                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ScreenAccent,
                                        unfocusedBorderColor = ScreenLine,
                                        focusedTextColor = ScreenText,
                                        unfocusedTextColor = ScreenText
                                    )
                                )
                                Button(
                                    onClick = { onCreateTcp(lanPort) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    enabled = (lanPort.toIntOrNull() ?: 0) in 1..65535,
                                    colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A))
                                ) {
                                    Text("Abrir sala", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                }
                                TextButton(onClick = { lanMode = null; lanPort = TcpBridgeNetwork.DEFAULT_PORT.toString() }) {
                                    Text("Cancelar", color = ScreenMuted, fontSize = 13.sp)
                                }
                            } else {
                                Text("SALA ABIERTA", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                                Text(
                                    tcpMatchId ?: "?",
                                    color = ScreenGold,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    "Escribe esta IP y puerto en el PC («Unirme a una sala»):",
                                    color = ScreenMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                if (localIps.isEmpty()) {
                                    Text(
                                        "No se detectó red local. Conecta ambos dispositivos al mismo WiFi o usa la IP del equipo.",
                                        color = ScreenError,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    for (ip in localIps) {
                                        val addr = "$ip:${tcpMatchId ?: ""}"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(SurfaceMuted, RoundedCornerShape(10.dp))
                                                .border(1.dp, ScreenLine, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    clipboard.setText(AnnotatedString(addr))
                                                    copiedLan = addr
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(addr, color = ScreenText, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            Text(
                                                if (copiedLan == addr) "¡Copiada!" else "Copiar",
                                                color = ScreenAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = ScreenAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text("Esperando al PC…", color = ScreenMuted, fontSize = 13.sp)
                                }
                                if (localIps.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            qrPayload = QrPayload(
                                                transport = QrTransport.LAN,
                                                ipAddress = localIps.first(),
                                                port = tcpMatchId?.toIntOrNull() ?: TcpBridgeNetwork.DEFAULT_PORT
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                                    ) {
                                        Text("Mostrar QR de la sala", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- Vista de invitado ----
                if (lanMode == "join" || lanConnecting) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceColor,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("UNIRSE A PC", color = ScreenMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                            Text("Ingresa la IP del PC y el puerto de la sala que abrió", color = ScreenMuted, fontSize = 12.sp)
                            OutlinedTextField(
                                value = lanIp,
                                onValueChange = { lanIp = it.trim().take(40) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                label = { Text("IP del PC (p.ej. 192.168.1.10)", color = ScreenMuted, fontSize = 12.sp) },
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ScreenAccent,
                                    unfocusedBorderColor = ScreenLine,
                                    focusedTextColor = ScreenText,
                                    unfocusedTextColor = ScreenText
                                )
                            )
                            OutlinedTextField(
                                value = lanPort,
                                onValueChange = { v -> lanPort = v.filter { it.isDigit() }.take(5) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                label = { Text("Puerto", color = ScreenMuted, fontSize = 12.sp) },
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ScreenAccent,
                                    unfocusedBorderColor = ScreenLine,
                                    focusedTextColor = ScreenText,
                                    unfocusedTextColor = ScreenText
                                )
                            )
                            Button(
                                onClick = { onJoinTcp(lanIp, lanPort) },
                                enabled = lanIp.isNotBlank() && (lanPort.toIntOrNull() ?: 0) in 1..65535 && !lanConnecting,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScreenGold, contentColor = Color(0xFF17130A)),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (lanConnecting) {
                                        CircularProgressIndicator(color = Color(0xFF17130A), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Conectando…", fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("Conectar", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { scanningQr = true },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
                            ) {
                                Text("Escanear QR de la sala", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            TextButton(onClick = { lanMode = null }) {
                                Text("Cancelar", color = ScreenMuted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            }

            activeError?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceColor,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ScreenError.copy(alpha = 0.4f))
                ) {
                    Text(it, color = ScreenError, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(14.dp))
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceMuted
            ) {
                Text(
                    if (tab == "lan") {
                        "Conexión directa por TCP en la misma red WiFi (o entre instancias de la misma PC en 127.0.0.1). Compatible con la app de PC: juega con el mismo protocolo."
                    } else {
                        "Los movimientos viajan directamente de un teléfono a otro por una conexión entre pares (P2P), sin intermediarios ni servidores centrales durante la partida. Solo el código inicial se comparte mediante la red de emparejamiento."
                    },
                    color = ScreenMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    lineHeight = 17.sp
                )
            }

            // ==== MENSAJE DE ÉXITO DE CONEXIÓN ====
            if ((connected || lanConnected) && showConnectionSuccess) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF14241D),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E7D32).copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0xFF4CAF50).copy(alpha = 0.2f), CircleShape)
                                .border(2.dp, Color(0xFF4CAF50), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✓", color = Color(0xFF4CAF50), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(
                            "¡Conexión exitosa!",
                            color = ScreenText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            if (lanConnected && !connected)
                                "Conectado con el PC. Los movimientos viajarán por la red local."
                            else
                                "Estás conectado con tu rival. Los movimientos viajarán directamente de dispositivo a dispositivo.",
                            color = ScreenMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = { showConnectionSuccess = false },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ScreenAccent, contentColor = Color.White)
                        ) {
                            Text("Entendido", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // ==== BOTÓN DE FINALIZAR CONEXIÓN ====
            if (connected || lanConnected) {
                Button(
                    onClick = onFinishConnection,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Box(Modifier.size(16.dp).background(Color(0xFFFFA726), CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text("Finalizar conexión", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // ===== EMPAREJAMIENTO POR QR =====
    qrPayload?.let { payload ->
        QrShowDialog(
            title = if (payload.transport == QrTransport.LAN)
                "Escanea para unirte a la sala" else "Escanea para unirte a la partida",
            payload = payload,
            hint = if (payload.transport == QrTransport.LAN)
                "En el otro dispositivo: Conexiones → Red local / PC → «Escanear QR de la sala»."
            else
                "En el otro móvil: Conexiones → Peer-to-Peer → «Escanear QR del anfitrión».",
            onClose = { qrPayload = null }
        )
    }
    if (scanningQr) {
        QrScanDialog(
            onPayload = { payload ->
                scanningQr = false
                when (val target = payload.pairingTarget()) {
                    is QrPairingTarget.P2P -> {
                        tab = "web"
                        mode = "join"
                        joinCode = target.code
                        // Vinculación completa: no solo rellenar el campo,
                        // entrar a la sala inmediatamente.
                        onJoinMatch(target.code)
                    }
                    is QrPairingTarget.Lan -> {
                        tab = "lan"
                        lanMode = "join"
                        lanIp = target.ip
                        lanPort = target.port.toString()
                        // Vinculación completa: conectar por TCP al instante.
                        onJoinTcp(target.ip, target.port.toString())
                    }
                    else -> { /* QR de Bluetooth: se usa en la pantalla de BT */ }
                }
            },
            onClose = { scanningQr = false }
        )
    }
}
