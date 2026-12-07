/*
 * B-Chess · © S4møth
 * Panel de transmisión/espectador en vivo (Android).
 *
 * El canal de transmisión es INDEPENDIENTE del juego: si el relay falla,
 * la partida en curso no se ve afectada.
 */
package com.bchess.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bchess.android.ui.UiGameState
import com.bchess.core.broadcast.BroadcastState

private val BgPanel = Color(0xFF0F1219)
private val LinePanel = Color(0xFF1F2430)
private val TextPanel = Color(0xFFEEF1F5)
private val MutedPanel = Color(0xFF8B96A5)
private val GoldPanel = Color(0xFFC9B15A)
private val GreenPanel = Color(0xFF3DDC97)
private val RedPanel = Color(0xFFFF6B6B)

/** Genera un código de transmisión corto y compatible con escritorio y web. */
fun generateBroadcastCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val sb = StringBuilder("B3")
    repeat(6) { sb.append(chars.random()) }
    return sb.toString()
}

@Composable
fun BroadcastPanelDialog(
    ui: UiGameState,
    onDismiss: () -> Unit,
    onStart: (relayUrl: String, streamId: String, password: String, token: String) -> Unit,
    onStop: () -> Unit,
    onJoin: (relayUrl: String, streamId: String, password: String, token: String) -> Unit,
    onOpenScreenCutRelay: () -> Unit = {}
) {
    var relayUrl by rememberSaveable { mutableStateOf(ui.broadcastConfig.relayUrl ?: "ws://192.168.1.50:5892") }
    var streamId by rememberSaveable { mutableStateOf(ui.broadcastStreamId ?: generateBroadcastCode()) }
    var password by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf(ui.broadcastConfig.relayToken ?: "") }

    val state = ui.broadcastState
    val isLive = state is BroadcastState.Live
    val isSpectating = state is BroadcastState.Spectating

    val statusText: String
    val statusColor: Color
    when (state) {
        is BroadcastState.Live -> {
            statusText = "EN VIVO · ${ui.broadcastSpectators} espectador(es) · código ${state.info.streamId}"
            statusColor = GreenPanel
        }
        is BroadcastState.Spectating -> {
            statusText = "Viendo la transmisión ${state.info.streamId}" +
                if (state.connected) "" else " · conectando…"
            statusColor = Color(0xFF8AB4FF)
        }
        is BroadcastState.Preparing -> {
            statusText = "Conectando con el relay…"
            statusColor = MutedPanel
        }
        is BroadcastState.Error -> {
            statusText = ui.broadcastLastError ?: state.message
            statusColor = RedPanel
        }
        else -> {
            statusText = "La transmisión va por un canal aparte: la partida nunca se interrumpe."
            statusColor = MutedPanel
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgPanel.copy(alpha = 0.98f), RoundedCornerShape(22.dp))
                .border(2.dp, LinePanel, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Transmisión en vivo",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPanel
                )

                Text(
                    "Emite tu partida por un relay WebSocket para que la vean otros APK, la web o el escritorio. " +
                        "Nadie puede tocar tu partida desde la transmisión.",
                    fontSize = 11.5.sp,
                    color = MutedPanel
                )

                OutlinedTextField(
                    value = relayUrl,
                    onValueChange = { relayUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Relay (URL)", fontSize = 12.sp) },
                    placeholder = { Text("ws://192.168.1.50:5892", fontSize = 12.sp, color = MutedPanel) }
                )

                OutlinedTextField(
                    value = streamId,
                    onValueChange = { if (it.length <= 32) streamId = it.uppercase() },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Código de transmisión", fontSize = 12.sp) },
                    placeholder = { Text("B3ABC123", fontSize = 12.sp, color = MutedPanel) }
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { if (it.length <= 64) password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Contraseña (opcional)", fontSize = 12.sp) }
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = { if (it.length <= 128) token = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Token del relay (opcional)", fontSize = 12.sp) }
                )

                Text(statusText, fontSize = 12.sp, color = statusColor, fontWeight = FontWeight.Medium)

                Button(
                    onClick = { onStart(relayUrl.trim(), streamId.trim(), password, token.trim()) },
                    enabled = !isLive && !isSpectating,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPanel,
                        contentColor = Color(0xFF17130A),
                        disabledContainerColor = Color(0xFF2A3440),
                        disabledContentColor = MutedPanel
                    )
                ) {
                    Text("Transmitir partida", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }

                if (isLive) {
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2A3440))
                    ) {
                        Text("Detener transmisión", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = RedPanel)
                    }
                }

                OutlinedButton(
                    onClick = { onJoin(relayUrl.trim(), streamId.trim(), password, token.trim()) },
                    enabled = !isLive,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2A3440))
                ) {
                    Text(
                        if (isSpectating) "Salir de la transmisión" else "Ver una transmisión",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF8AB4FF)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onOpenScreenCutRelay,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2A3440))
                    ) {
                        Text(
                            "Ver ScreenCutRelay",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8AB4FF)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.width(120.dp).height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2A3440))
                    ) {
                        Text("Cerrar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPanel)
                    }
                }
            }
        }
    }
}
