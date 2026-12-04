package com.bchess.android.ui.qr

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Pantalla de escaneo de QR en vivo con CameraX + ZXing (offline, sin ML Kit).
 * Analiza frames YUV_420_888 buscando un QR. Cuando lo detecta, llama a
 * onQrDetected con el QrPayload parseado.
 */
@Composable
fun QrScannerScreen(
    onQrDetected: (QrPayload) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var lastError by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!hasPermission) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp).align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Se necesita acceso a la cámara para escanear el QR.",
                    color = Color(0xFFB9C4D1), fontSize = 14.sp, textAlign = TextAlign.Center
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Permitir cámara")
                }
            }
            return@Box
        }

        val previewView = remember { PreviewView(context) }
        val executor = remember { Executors.newSingleThreadExecutor() }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val reader = remember {
            MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true
                    )
                )
            }
        }
        // AtomicBoolean: el analizador corre en otro hilo y no debe avisar dos veces.
        val scanned = remember { AtomicBoolean(false) }
        val cameraProviderRef = remember { AtomicReference<ProcessCameraProvider?>(null) }

        // Al cerrar el diálogo, liberar la cámara y el hilo de análisis.
        DisposableEffect(Unit) {
            onDispose {
                try { cameraProviderRef.get()?.unbindAll() } catch (_: Exception) {}
                try { executor.shutdown() } catch (_: Exception) {}
            }
        }

        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        LaunchedEffect(Unit) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    cameraProviderRef.set(cameraProvider)
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(executor) { image: ImageProxy ->
                                if (!scanned.get()) {
                                    val result = decodeQr(image, reader)
                                    if (result != null && scanned.compareAndSet(false, true)) {
                                        val payload = QrPayload.parse(result)
                                        image.close()
                                        // Entregar en el hilo principal: el
                                        // callback cambia estado de Compose y
                                        // dispara la conexión real.
                                        mainExecutor.execute { onQrDetected(payload) }
                                        return@setAnalyzer
                                    }
                                }
                                image.close()
                            }
                        }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analyzer
                    )
                } catch (e: Exception) {
                    Log.e("QrScanner", "Error al iniciar cámara", e)
                    lastError = "No se pudo abrir la cámara: ${e.message}"
                }
            }, mainExecutor)
        }

        if (lastError.isNotEmpty()) {
            Text(
                text = lastError,
                color = Color(0xFFFF6B6B),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
            )
        }
    }
}

/** Decodifica un frame YUV_420_888 con ZXing. */
private fun decodeQr(image: ImageProxy, reader: MultiFormatReader): String? {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    val source = PlanarYUVLuminanceSource(
        data,
        plane.rowStride,
        image.height,
        0, 0,
        image.width, image.height,
        false
    )
    return try {
        reader.decode(BinaryBitmap(HybridBinarizer(source)))?.text
    } catch (_: Exception) {
        null
    }
}
