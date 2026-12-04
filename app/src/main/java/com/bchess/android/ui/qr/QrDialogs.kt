package com.bchess.android.ui.qr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Diálogo que muestra un QR de emparejamiento con un texto de ayuda.
 * Se usa en las pantallas de conexión (BT, P2P y red local).
 */
@Composable
fun QrShowDialog(
    title: String,
    payload: QrPayload,
    hint: String = "",
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF161C1F),
            border = BorderStroke(1.dp, Color(0xFF263134))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    title,
                    color = Color(0xFFF1F4F2),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .size(232.dp)
                        .background(Color.White, RoundedCornerShape(16.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    QrCodeDisplay(payload, size = 216)
                }
                if (hint.isNotEmpty()) {
                    Text(
                        hint,
                        color = Color(0xFF95A29D),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                TextButton(onClick = onClose) {
                    Text("Cerrar", color = Color(0xFF5FD3A0), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Diálogo a pantalla completa con el escáner de QR en vivo. */
@Composable
fun QrScanDialog(
    onPayload: (QrPayload) -> Unit,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = Color(0xFF101416), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                QrScannerScreen(
                    onQrDetected = onPayload,
                    modifier = Modifier.fillMaxSize()
                )
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                ) {
                    Text("Cerrar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
