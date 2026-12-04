package com.bchess.android.ui.qr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hoja de emparejamiento QR: muestra el QR grande y opciones de compartir/escanear. */
@Composable
fun QrPairingSheet(
    payload: QrPayload,
    onShareClicked: () -> Unit = {},
    onScanClicked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val qrBitmap = remember(payload) { QrCode.toBitmap(payload, 200) }
    val infoText = remember(payload) { describePayload(payload) }

    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "QR de emparejamiento B-Chess",
                modifier = Modifier.size(200.dp)
            )
        }

        Text(
            text = infoText,
            color = Color(0xFFB9C4D1),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(onClick = onShareClicked) {
                Text("Copiar código")
            }
            Button(onClick = onScanClicked) {
                Text("Escanear QR")
            }
        }

        Text(
            text = "El anfitrión muestra el QR. El invitado lo escanea para unirse.",
            color = Color(0xFF8B96A5),
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** Versión compacta para mostrar solo el QR. */
@Composable
fun QrCodeDisplay(payload: QrPayload, size: Int = 200, modifier: Modifier = Modifier) {
    val bitmap = remember(payload) { QrCode.toBitmap(payload, size) }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "QR de emparejamiento B-Chess",
        modifier = modifier.size(size.dp)
    )
}

private fun describePayload(p: QrPayload): String = when (p.transport) {
    QrTransport.BT -> if (p.macAddress.isNotEmpty()) "Bluetooth · ${p.macAddress}" else "Bluetooth"
    QrTransport.LAN -> if (p.ipAddress.isNotEmpty()) "LAN · ${p.ipAddress}:${p.port}" else "LAN"
    QrTransport.P2P -> when {
        p.codeComplete.isNotEmpty() -> "P2P · ${p.codeComplete}"
        p.codeShort.isNotEmpty() -> "P2P · ${p.codeShort}"
        else -> "P2P"
    }
}
