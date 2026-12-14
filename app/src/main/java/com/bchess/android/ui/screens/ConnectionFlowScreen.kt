package com.bchess.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.BtState
import com.bchess.android.data.DeviceRole
import com.bchess.android.data.DiscoveredDevice
import com.bchess.android.data.RemoteProfile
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

@Composable
fun ConnectionFlowScreen(
    isHost: Boolean,
    state: BtState,
    devices: List<DiscoveredDevice>,
    playerName: String,
    remoteName: String,
    error: String?,
    onListen: () -> Unit,
    onSearch: () -> Unit,
    onConnect: (String) -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit = {},  // Nuevo: cancelar conexión/escaneo
    remoteProfile: RemoteProfile? = null,
    onViewRivalProfile: () -> Unit = {},
    // Nombre Bluetooth que anuncia este móvil ahora mismo. El QR lo lleva
    // para que el invitado encuentre exactamente lo que ve en la búsqueda.
    btVisibleName: () -> String = { "" }
) {
    val appDevices = devices.filter { it.isChessX }.sortedByDescending { it.rssi }
    val otherDevices = devices.filterNot { it.isChessX }.sortedByDescending { it.rssi }
    // Emparejamiento por QR: el anfitrión muestra su código y el invitado lo
    // escanea. El QR de BT lleva el nombre del anfitrión (Android ya no
    // permite leer la MAC propia), así que al escanear se filtra la lista.
    var qrPayload by remember { mutableStateOf<QrPayload?>(null) }
    var scanningQr by remember { mutableStateOf(false) }
    var qrNameFilter by remember { mutableStateOf<String?>(null) }
    // Nombre del anfitrión leído del QR: mientras no aparezca en la lista se
    // sigue buscando y, en cuanto aparece, se conecta solo.
    var pendingQrName by remember { mutableStateOf<String?>(null) }
    val visibleAppDevices = qrNameFilter?.let { filter ->
        appDevices.filter { it.matchesQrName(filter) }
    } ?: appDevices
    val busy = state == BtState.CONNECTING
    val active = if (isHost) state == BtState.WAITING_HOST else state == BtState.SCANNING

    // Vinculación completa por QR de Bluetooth: Android ya no permite leer la
    // MAC propia, así que el QR lleva el nombre visible del anfitrión. Al
    // escanearlo se busca ese móvil y se conecta automáticamente.
    LaunchedEffect(pendingQrName, devices, state) {
        val target = pendingQrName ?: return@LaunchedEffect
        if (state == BtState.CONNECTING || state == BtState.CONNECTED) return@LaunchedEffect
        val match = devices.firstOrNull { it.matchesQrName(target) }
        if (match != null) {
            pendingQrName = null
            onConnect(match.address)
        }
    }
    // Si la descubierta clásica termina (~12 s) sin encontrarlo, reintentar.
    LaunchedEffect(pendingQrName, state) {
        val target = pendingQrName ?: return@LaunchedEffect
        if (state == BtState.IDLE || state == BtState.ERROR) {
            kotlinx.coroutines.delay(800)
            if (pendingQrName == target) onSearch()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ScreenBg).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.height(52.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ScreenText)
            ) {
                Text("‹ Volver", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Text("PASO 2 DE 3", color = ScreenMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Conectar por Bluetooth", color = ScreenText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                if (isHost) "Anfitrión · $playerName" else "Invitado · $playerName",
                color = ScreenMuted,
                fontSize = 13.sp
            )
        }

        Surface(
            shape = RoundedCornerShape(2.dp),
            color = SurfaceColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                if (active || busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ScreenAccent)
                } else {
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(10.dp).background(
                            if (state == BtState.CONNECTED) ScreenAccent else ScreenMuted,
                            CircleShape
                        )
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        when (state) {
                            BtState.CONNECTED -> "Conectado con ${remoteName.ifBlank { "el rival" }}"
                            BtState.WAITING_HOST -> "Esperando al invitado"
                            BtState.SCANNING -> "Buscando anfitriones"
                            BtState.CONNECTING -> "Conectando…"
                            BtState.ERROR -> "No se pudo conectar"
                            BtState.DISCONNECTED -> "Conexión interrumpida"
                            else -> if (isHost) "Listo para recibir una conexión" else "Listo para buscar móviles"
                        },
                        color = ScreenText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        when {
                            state == BtState.CONNECTED -> "La configuración de partida abrirá enseguida."
                            isHost -> "El otro jugador debe elegir «Unirse» y seleccionar este móvil."
                            else -> "El anfitrión debe elegir «Crear partida» y mantener esta pantalla abierta."
                        },
                        color = ScreenMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (state == BtState.CONNECTED && remoteProfile != null) {
            // Ver perfil del rival: acceso desde Conexiones
            Surface(
                shape = RoundedCornerShape(2.dp),
                color = Color(0xFF151C25),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3A3524))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewRivalProfile() }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RemoteAvatarMini(remoteProfile.photoBase64, remoteProfile.name.ifBlank { remoteName.ifBlank { "R" } })
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Ver perfil de ${remoteProfile.name.ifBlank { remoteName.ifBlank { "Rival" } }}",
                            color = ScreenAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        Text(
                            "${remoteProfile.total} jugadas · ${remoteProfile.wins}V · ${remoteProfile.losses}D · ${remoteProfile.draws}E",
                            color = ScreenMuted,
                            fontSize = 11.sp
                        )
                    }
                    Text("→", color = ScreenAccent, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Button(
            onClick = if (isHost) onListen else onSearch,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(68.dp),
            shape = RoundedCornerShape(2.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ScreenAccent,
                contentColor = Color.White,
                disabledContainerColor = SurfaceMuted,
                disabledContentColor = ScreenMuted
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
        ) {
            Text(
                when {
                    busy -> "Conectando…"
                    active && isHost -> "Escuchando conexiones"
                    active -> "Buscando móviles…"
                    isHost -> "Activar modo anfitrión"
                    else -> "Buscar anfitriones"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Emparejamiento rápido por QR
        if (isHost) {
            OutlinedButton(
                onClick = {
                    onListen()
                    // Se usa el nombre realmente anunciado por el adaptador
                    // (puede ser distinto del perfil si Android no permite
                    // renombrarlo). Así el invitado siempre lo encuentra.
                    qrPayload = QrPayload(
                        transport = QrTransport.BT,
                        name = btVisibleName().ifBlank { playerName.ifBlank { "B-Chess" } }
                    )
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF60A5FA).copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF60A5FA).copy(alpha = 0.14f), contentColor = Color(0xFF93C5FD))
            ) {
                Text("Mostrar QR para unirse", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedButton(
                onClick = { scanningQr = true },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFA78BFA).copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFA78BFA).copy(alpha = 0.14f), contentColor = Color(0xFFC4B5FD))
            ) {
                Text("Escanear QR del anfitrión", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Estado de la vinculación automática tras escanear el QR
        pendingQrName?.let { target ->
            Surface(
                shape = RoundedCornerShape(2.dp),
                color = SurfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ScreenAccent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Conectando con «$target»…",
                            color = ScreenText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Buscando el móvil del anfitrión. No cierres esta pantalla.",
                            color = ScreenMuted,
                            fontSize = 11.sp
                        )
                    }
                    androidx.compose.material3.TextButton(onClick = { pendingQrName = null }) {
                        Text("Cancelar", color = ScreenError, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Aviso del filtro aplicado al escanear un QR
        qrNameFilter?.let { filter ->
            Surface(
                shape = RoundedCornerShape(2.dp),
                color = SurfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, ScreenLine)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Mostrando «$filter»",
                        color = ScreenMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.TextButton(onClick = { qrNameFilter = null }) {
                        Text("Ver todos", color = ScreenAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Botón CANCELAR cuando hay conexión/escaneo en progreso
        if (busy) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(2.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, ScreenError),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = ScreenError,
                    disabledContentColor = ScreenMuted
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Close,
                        contentDescription = "Cancelar",
                        tint = ScreenError,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Cancelar ${if (isHost) "escucha" else "búsqueda"}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScreenError
                    )
                }
            }
        }

        if (error != null) {
            Text(error, color = ScreenError, fontSize = 12.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Móviles cercanos", color = ScreenText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${devices.size}", color = ScreenMuted, fontSize = 12.sp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            if (visibleAppDevices.isEmpty() && otherDevices.isEmpty()) {
                item {
                    Text(
                        if (isHost) "Cuando el invitado busque, su móvil aparecerá aquí."
                        else "Activa la búsqueda para ver móviles cercanos.",
                        color = ScreenMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                    )
                }
            }
            if (visibleAppDevices.isNotEmpty()) {
                item { Text("B-CHESS", color = ScreenAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                items(visibleAppDevices, key = { it.address }) { device ->
                    NearbyDeviceRow(device, isHost, onConnect)
                }
            }
            if (otherDevices.isNotEmpty()) {
                item { Text("OTROS DISPOSITIVOS", color = ScreenMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                items(otherDevices, key = { it.address }) { device ->
                    NearbyDeviceRow(device, isHost, onConnect)
                }
            }
        }
    }

    // ===== EMPAREJAMIENTO POR QR =====
    qrPayload?.let { payload ->
        QrShowDialog(
            title = "Escanea para unirte",
            payload = payload,
            hint = "En el otro móvil: Conexiones → Bluetooth → «Escanear QR del anfitrión».",
            onClose = { qrPayload = null }
        )
    }
    if (scanningQr) {
        QrScanDialog(
            onPayload = { payload ->
                scanningQr = false
                when (val target = payload.pairingTarget()) {
                    is QrPairingTarget.BtMac -> {
                        // MAC completa: conexión directa.
                        onConnect(target.mac)
                    }
                    is QrPairingTarget.BtName -> {
                        // Android no permite leer la MAC propia: se busca por
                        // el nombre del anfitrión y se conecta solo.
                        qrNameFilter = target.name
                        pendingQrName = target.name
                        onSearch()
                    }
                    else -> { /* QR de otro transporte: se usa en su pantalla */ }
                }
            },
            onClose = { scanningQr = false }
        )
    }
}

/** ¿Este dispositivo corresponde al nombre que venía en el QR? */
private fun DiscoveredDevice.matchesQrName(target: String): Boolean =
    name.contains(target, ignoreCase = true) ||
        username?.contains(target, ignoreCase = true) == true

@Composable
private fun NearbyDeviceRow(device: DiscoveredDevice, isHost: Boolean, onConnect: (String) -> Unit) {
    val appName = if (device.isChessX) "B-Chess" else null
    val name = when {
        appName != null && device.username?.isNotBlank() == true -> "$appName · ${device.username}"
        appName != null -> appName
        else -> device.name
    }
    val role = when (device.role) {
        DeviceRole.HOST -> "Anfitrión"
        DeviceRole.GUEST -> "Invitado"
        DeviceRole.UNKNOWN -> "Bluetooth"
    }
    val highlighted = device.isChessX
    Surface(
        shape = RoundedCornerShape(2.dp),
        color = if (highlighted) Color(0xFF24312C) else SurfaceColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (highlighted) Color(0xFF52685C) else ScreenLine)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, color = ScreenText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (highlighted) "CHESS-X · $role" else "Dispositivo Bluetooth",
                    color = if (highlighted) Color(0xFFB8D0C2) else ScreenMuted,
                    fontSize = 11.sp
                )
            }
            if (!isHost) {
                Button(
                    onClick = { onConnect(device.address) },
                    shape = RoundedCornerShape(2.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ScreenAccent, contentColor = Color.White),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                ) {
                    Text("Conectar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
