/*
 * B-Chess · © S4møth
 * Visor de ScreenCutRelay para Android.
 *
 * ScreenCutRelay es un TRANSMISOR: captura la pantalla de otro dispositivo y
 * la sirve por HTTP. B-Chess aquí solo MIRA esa transmisión (WebView aislada).
 * El visor no envía jugadas ni toca la partida en curso: va en un diálogo
 * aparte y se puede cerrar en cualquier momento.
 */
package com.bchess.android.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebSettings
import android.webkit.WebView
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val BgViewer = Color(0xFF0F1219)
private val LineViewer = Color(0xFF1F2430)
private val TextViewer = Color(0xFFEEF1F5)
private val MutedViewer = Color(0xFF8B96A5)
private val BlueViewer = Color(0xFF8AB4FF)

/** Normaliza "192.168.1.5:5000" o "http://x" a una URL completa. */
fun screenCutRelayUrl(rawHost: String): String {
    val host = rawHost.trim().removeSuffix("/")
    if (host.isEmpty()) return "http://127.0.0.1:5000/"
    return if (host.startsWith("http://", true) || host.startsWith("https://", true)) {
        host + "/"
    } else {
        "http://" + host + "/"
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ScreenCutRelayViewerDialog(
    initialHost: String = "127.0.0.1:5000",
    onDismiss: () -> Unit
) {
    var host by rememberSaveable { mutableStateOf(initialHost) }
    var loadedUrl by rememberSaveable { mutableStateOf(screenCutRelayUrl(initialHost)) }
    var webViewRef by rememberSaveable { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .background(BgViewer.copy(alpha = 0.98f), RoundedCornerShape(22.dp))
                .border(2.dp, LineViewer, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "ScreenCutRelay en vivo",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextViewer
                )
                Text(
                    "Estás viendo la transmisión de otro dispositivo (captura de pantalla). " +
                        "B-Chess no controla esa partida.",
                    fontSize = 11.5.sp,
                    color = MutedViewer
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("Host del ScreenCutRelay", fontSize = 12.sp) },
                        placeholder = { Text("127.0.0.1:5000", fontSize = 12.sp, color = MutedViewer) }
                    )
                    Button(
                        onClick = { loadedUrl = screenCutRelayUrl(host) },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlueViewer,
                            contentColor = Color(0xFF07121F)
                        )
                    ) {
                        Text("Conectar", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .background(Color(AndroidColor.BLACK), RoundedCornerShape(14.dp))
                        .border(1.dp, LineViewer, RoundedCornerShape(14.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { context ->
                            WebView(context).apply {
                                setBackgroundColor(AndroidColor.BLACK)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                webViewRef = this
                                loadUrl(loadedUrl)
                            }
                        },
                        update = { view ->
                            if (view.url != loadedUrl && loadedUrl.isNotEmpty()) {
                                view.loadUrl(loadedUrl)
                            }
                        },
                        onRelease = { view ->
                            view.stopLoading()
                            view.destroy()
                            webViewRef = null
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val view = webViewRef
                            if (view != null && view.canGoBack()) view.goBack() else onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LineViewer)
                    ) {
                        Text("Atrás", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextViewer)
                    }
                    OutlinedButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LineViewer)
                    ) {
                        Text("Recargar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextViewer)
                    }
                    Spacer(Modifier.weight(0.2f))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.width(110.dp).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LineViewer)
                    ) {
                        Text("Cerrar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextViewer)
                    }
                }
            }
        }
    }
}
