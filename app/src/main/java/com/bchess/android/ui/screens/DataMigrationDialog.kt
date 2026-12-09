package com.bchess.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.bchess.android.data.AppPreferences
import com.bchess.android.data.BackupManager
import com.bchess.android.ui.qr.QrCode
import com.bchess.android.ui.qr.QrScanDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * Migración de datos entre dos móviles usando un QR de emparejamiento y la
 * red Wi-Fi local (sin internet ni nube):
 *
 *  1. El móvil viejo (Enviar) abre un servidor local y muestra un QR con
 *     IP, puerto y código de un solo uso.
 *  2. El móvil nuevo (Recibir) escanea el QR, se conecta y recibe el JSON de
 *     BackupManager (perfil + ajustes + historial completo).
 *  3. Al terminar, la transferencia se cierra sola y los datos quedan
 *     importados en el dispositivo nuevo.
 *
 * Ideas tomadas de Lichess/Chess.com para el emparejamiento por QR y de los
 * ejemplos de sockets TCP de la documentación de Android.
 */
@Composable
fun DataMigrationDialog(prefs: AppPreferences, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf("send") } // "send" | "receive"
    var status by remember { mutableStateOf("") }
    var qrText by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF161C1F),
            border = BorderStroke(1.dp, Color(0xFF263134))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Migrar datos entre móviles",
                    color = Color(0xFFF1F4F2),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Transferencia directa por Wi-Fi local con QR. Incluye perfil, ajustes e historial completo.",
                    color = Color(0xFF95A29D),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                // Selector de modo
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("send" to "Enviar", "receive" to "Recibir").forEach { (id, label) ->
                        val sel = mode == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (sel) Color(0xFF26200F) else Color(0xFF10151C), RoundedCornerShape(12.dp))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(onClick = { mode = id; status = ""; qrText = null }) {
                                Text(
                                    label,
                                    color = if (sel) Color(0xFFCFA64F) else Color(0xFFE6E6E6),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (mode == "send") {
                    Text(
                        "1) En el móvil nuevo elige «Recibir».\n2) Aquí pulsa «Generar QR» y escanéalo con el otro móvil.\n\nLos dos móviles deben estar en la MISMA red Wi-Fi.",
                        color = Color(0xFF95A29D),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            if (busy) return@Button
                            busy = true
                            status = "Preparando envío…"
                            qrText = null
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val server = ServerSocket(0)
                                        try {
                                            server.soTimeout = 120_000
                                            val ip = localIpv4Address()
                                                ?: throw IOException("Conéctate a una red Wi-Fi para migrar")
                                            val token = randomToken()
                                            val port = server.localPort
                                            val text = "bchess://pair?v=1&t=lan&h=$ip&p=$port&n=$token"
                                            withContext(Dispatchers.Main) {
                                                qrText = text
                                                status = "Esperando al móvil nuevo… (2 min máx.)"
                                            }
                                            val socket = server.accept()
                                            socket.use { s ->
                                                s.soTimeout = 30_000
                                                val tokenReceived = s.getInputStream()
                                                    .bufferedReader().readLine().orEmpty()
                                                if (tokenReceived != token) {
                                                    throw IOException("Código de emparejamiento incorrecto")
                                                }
                                                withContext(Dispatchers.Main) { status = "Conectado · enviando datos…" }
                                                val json = BackupManager.exportJson(context, prefs)
                                                s.getOutputStream().bufferedWriter().use { out ->
                                                    out.write(json)
                                                    out.flush()
                                                }
                                            }
                                            withContext(Dispatchers.Main) { status = "Datos enviados. Migración completada." }
                                        } finally {
                                            try { server.close() } catch (_: Exception) {}
                                        }
                                    }
                                } catch (e: Exception) {
                                    status = "Error al enviar: ${e.message ?: "conexión perdida"}"
                                } finally {
                                    busy = false
                                    qrText = null
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFCFA64F),
                            contentColor = Color(0xFF17130A)
                        )
                    ) {
                        Text("Generar QR", fontWeight = FontWeight.ExtraBold)
                    }
                    qrText?.let { text ->
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .background(Color.White, RoundedCornerShape(16.dp))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = QrCode.fromText(text, 200).asImageBitmap(),
                                contentDescription = "QR de migración de datos",
                                modifier = Modifier.size(200.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        "Escanea el QR que muestra el móvil viejo.\n\nAl terminar, el historial y los ajustes se importan automáticamente y la conexión se cierra sola.",
                        color = Color(0xFF95A29D),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { scanning = true },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFCFA64F),
                            contentColor = Color(0xFF17130A)
                        )
                    ) {
                        Text("Escanear QR", fontWeight = FontWeight.ExtraBold)
                    }
                }

                if (status.isNotBlank()) {
                    Text(
                        status,
                        color = if (status.contains("Error")) Color(0xFFE0705F) else Color(0xFF2FD36F),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                TextButton(onClick = onClose) {
                    Text("Cerrar", color = Color(0xFF5FD3A0), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (scanning) {
        QrScanDialog(
            onPayload = { payload ->
                scanning = false
                if (payload.ipAddress.isBlank() || payload.port <= 0) {
                    status = "Error: el QR no es de migración de datos"
                    return@QrScanDialog
                }
                val token = payload.name
                busy = true
                status = "Conectando con el móvil viejo…"
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(payload.ipAddress, payload.port), 10_000)
                                s.soTimeout = 120_000
                                s.getOutputStream().bufferedWriter().use { out ->
                                    out.write(token + "\n")
                                    out.flush()
                                    val json = s.getInputStream().bufferedReader().readText()
                                    val result = BackupManager.importJson(context, prefs, json)
                                    withContext(Dispatchers.Main) {
                                        status = result.message + ". Migración completada."
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        status = "Error al recibir: ${e.message ?: "conexión perdida"}"
                    } finally {
                        busy = false
                    }
                }
            },
            onClose = { scanning = false }
        )
    }
}

/** Token corto de un solo uso para emparejar los dos móviles. */
private fun randomToken(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..8).map { alphabet.random() }.joinToString("")
}

/** IPv4 local (Wi-Fi/LAN) del dispositivo, o null si no hay red. */
private fun localIpv4Address(): String? {
    return try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            if (!nif.isUp || nif.isLoopback) continue
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val a = addrs.nextElement()
                if (a is Inet4Address && a.isSiteLocalAddress) return a.hostAddress
            }
        }
        null
    } catch (_: Exception) {
        null
    }
}
