package com.bchess.android.ui.screens

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource

import android.graphics.Color as AndroidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.ui.platform.LocalClipboardManager
import com.bchess.android.data.GameRecord
import com.bchess.android.data.GameHistoryStore
import com.bchess.android.data.LobbyState
import com.bchess.android.data.PgnArchive
import com.bchess.android.data.StatsCalculator
import com.bchess.android.data.ProfileStats
import com.bchess.android.data.StatsSummary
import com.bchess.android.data.StatsFlow
import com.bchess.android.data.StatsOpenings
import com.bchess.android.data.StatsProgress
import com.bchess.android.data.StatsColorForm
import com.bchess.android.data.FlowNode
import com.bchess.android.data.FlowLink
import com.bchess.android.data.OpeningNode
import com.bchess.android.data.ProgressPoint
import com.bchess.android.data.ColorFormSeries
import com.bchess.android.data.StatsColors
import com.bchess.android.data.GameRecordExtended
import com.bchess.android.data.RatingEngine
import com.bchess.android.data.RatingInfo
import com.bchess.android.data.rating.RatingService
import com.bchess.android.data.rating.entity.ProfileEntity
import com.bchess.android.ui.screens.RatingFromProfile
import com.bchess.android.ui.components.PhotoCropDialog
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

private val Bg = Color(0xFF0B0D10)
private val Card = Color(0xFF171D25)
private val Card2 = Color(0xFF1C232D)
private val Line = Color(0xFF252E39)
private val Line2 = Color(0xFF2F3947)
private val Text1 = Color(0xFFEEF1F5)
private val Muted = Color(0xFF8B96A5)
private val Gold = Color(0xFFC9B15A)
private val Green = Color(0xFF3DDC97)

private fun decodeOrientedImage(resolver: ContentResolver, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val maxDimension = maxOf(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (maxDimension / sampleSize > 2048) sampleSize *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val orientation = resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    val transform = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                setRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                setRotate(270f)
                postScale(-1f, 1f)
            }
        }
    }
    if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
}

private fun encodeProfilePhoto(cropped: Bitmap): String {
    val side = minOf(cropped.width, cropped.height)
    var scaled = Bitmap.createScaledBitmap(cropped, minOf(side, 384), minOf(side, 384), true)
    for (quality in listOf(82, 72, 62, 52)) {
        val output = ByteArrayOutputStream()
        if (!scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)) continue
        if (output.size() <= 42_000) return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
    scaled = Bitmap.createScaledBitmap(scaled, 256, 256, true)
    val output = ByteArrayOutputStream()
    if (!scaled.compress(Bitmap.CompressFormat.JPEG, 60, output) || output.size() > 42_000) return ""
    return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}

/** Avatares propios incluidos en la app (galería interna, sin internet). */
private val BUILT_IN_AVATARS = listOf(
    "🐱", "🐶", "🦊", "🐼", "🦁", "🐸", "🐙", "🦄",
    "🐯", "🐨", "🐷", "🐵", "🐺", "🐻", "🦉", "🐢"
)

/**
 * Dibuja un avatar de animal sobre un fondo oscuro circular y lo devuelve
 * como Bitmap. Se usa el mismo pipeline de foto (base64) que la cámara o la
 * galería, así el rival lo ve igual sin cambiar el protocolo.
 */
private fun emojiAvatarBitmap(emoji: String): Bitmap {
    val size = 384
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF101012.toInt()
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, bg)
    val ring = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2B2C31.toInt()
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 10f
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 5f, ring)
    val text = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 250f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    val metrics = text.fontMetrics
    val y = size / 2f - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(emoji, size / 2f, y, text)
    return bmp
}

// Enum para las pestañas del perfil (fuera del @Composable)
enum class ProfileTab { HISTORY, TOURNAMENTS, ANALYSIS }

@Composable
fun LobbyScreen(
    lobby: LobbyState,
    localName: String,
    remoteName: String,
    photoBase64: String = "",
    history: List<GameRecord> = emptyList(),
    strengthPercent: Int = 25,
    remoteProfile: com.bchess.android.data.RemoteProfile? = null,
    connected: Boolean = false,
    profileSetupRequired: Boolean = false,
    profileBio: String = "",
    onViewRivalProfile: () -> Unit = {},
    continueLabel: String = "Continuar",
    onContinue: () -> Unit = {},
    onNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit = {},
    onProfileSaved: () -> Unit = {},
    onReplay: (GameRecord) -> Unit = {},
    onDeleteGame: (GameRecord) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onImportGames: (List<GameRecord>) -> Int = { 0 },
    onPhotoCropped: (String) -> Unit = {},
    onBack: () -> Unit
) {
    var nameText by remember { mutableStateOf("") }
    var bioText by remember(profileBio) { mutableStateOf(profileBio) }
    var pendingCrop by remember { mutableStateOf<Bitmap?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var pgnMessage by remember { mutableStateOf<String?>(null) }
    // Edición del perfil: solo abierta por defecto la primera vez (profileSetupRequired);
    // el resto de veces se abre desde el botón de engranaje
    var editMode by remember(profileSetupRequired) { mutableStateOf(profileSetupRequired) }
    val context = LocalContext.current
    // Rating Glicko-2 del jugador local (mismo motor que B-Chess Desktop).
    val ratingInfo = remember(history, strengthPercent) {
        val extended = history.map { GameRecordExtended.fromGameRecord(it) }
        RatingEngine.compute(extended, strengthPercent)
    }
    // Perfil ELO v2.0 desde Room (para RatingFromProfile).
    // Room prohíbe consultas en el hilo principal, así que cargamos en IO.
    var eloProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var eloProfileKey by remember { mutableStateOf(0) }
    LaunchedEffect(eloProfileKey) {
        eloProfile = withContext(Dispatchers.IO) {
            try {
                RatingService.getOrCreate(context).getCurrentProfile()
            } catch (e: Exception) {
                android.util.Log.w("LobbyScreen", "RatingService no disponible", e)
                null
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        photoError = null
        if (uri != null) {
            try {
                pendingCrop = decodeOrientedImage(context.contentResolver, uri)
                    ?.let { downscale(it, 2048) }
                if (pendingCrop == null && photoError == null) photoError = "No se pudo abrir la imagen"
            } catch (e: Exception) {
                pendingCrop = null
                photoError = "No se pudo abrir la imagen"
            }
        }
    }
    // Selector de archivos explícito (documentos, descargas, nube…).
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        photoError = null
        if (uri != null) {
            try {
                pendingCrop = decodeOrientedImage(context.contentResolver, uri)
                    ?.let { downscale(it, 2048) }
                if (pendingCrop == null && photoError == null) photoError = "No se pudo abrir el archivo"
            } catch (e: Exception) {
                pendingCrop = null
                photoError = "No se pudo abrir el archivo"
            }
        }
    }
    // Cámara: se abre la app de cámara del sistema y el usuario elige
    // frontal o trasera allí. La foto se guarda en caché vía FileProvider.
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        photoError = null
        if (ok) {
            cameraUri?.let { uri ->
                try {
                    pendingCrop = decodeOrientedImage(context.contentResolver, uri)
                        ?.let { downscale(it, 2048) }
                    if (pendingCrop == null) photoError = "No se pudo abrir la foto"
                } catch (e: Exception) {
                    pendingCrop = null
                    photoError = "No se pudo abrir la foto"
                }
            }
        }
    }
    fun newCameraUri(): Uri? = try {
        val dir = File(context.cacheDir, "profile").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
    val clipboard = LocalClipboardManager.current
    // Export launcher genérico: recibe la lista de partidas a exportar
    var pendingExportGames by remember { mutableStateOf<List<GameRecord>>(emptyList()) }
    val exportPgn = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-chess-pgn")) { uri ->
        pgnMessage = null
        if (uri != null) {
            try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("No se pudo crear el archivo PGN.")
                output.bufferedWriter(StandardCharsets.UTF_8).use {
                    it.write(GameHistoryStore.exportPgn(pendingExportGames))
                }
                pgnMessage = "Partidas guardadas en el documento seleccionado."
            } catch (e: IOException) {
                pgnMessage = "Error: ${e.message ?: "No se pudo guardar el archivo PGN."}"
            } catch (e: SecurityException) {
                pgnMessage = "Error: no se concedió permiso para guardar el archivo PGN."
            }
        }
        pendingExportGames = emptyList()
    }
    val importPgn = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pgnMessage = null
        if (uri != null) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("No se pudo abrir el archivo PGN.")
                val text = input.use(::readPgnArchive)
                val imported = PgnArchive.parse(text, localName)
                val added = onImportGames(imported)
                pgnMessage = if (added == 0) {
                    "No hay partidas nuevas para importar."
                } else {
                    "Partidas importadas: $added. El historial conserva un máximo de ${GameHistoryStore.MAX_RECORDS}."
                }
            } catch (e: IOException) {
                pgnMessage = "Error: ${e.message ?: "No se pudo leer el archivo PGN."}"
            } catch (e: SecurityException) {
                pgnMessage = "Error: no se concedió permiso para leer el archivo PGN."
            } catch (e: IllegalArgumentException) {
                pgnMessage = "Error: ${e.message ?: "El archivo no contiene un PGN compatible."}"
            } catch (e: java.text.ParseException) {
                pgnMessage = "Error: la fecha de una partida PGN no es válida."
            }
        }
    }

    // Helper para descargar una partida individual
    fun downloadSingleGame(rec: GameRecord) {
        pendingExportGames = listOf(rec)
        val fileName = "B-Chess_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(java.util.Date(rec.dateMs))}_vs_${rec.opponent.replace(" ", "_")}.pgn"
        exportPgn.launch(fileName)
    }

    // Helper para copiar una partida individual al portapapeles
    fun copySingleGame(rec: GameRecord) {
        val pgn = GameHistoryStore.exportPgn(listOf(rec))
        clipboard.setText(androidx.compose.ui.text.AnnotatedString(pgn))
        pgnMessage = "PGN copiado al portapapeles"
    }

    // Helper para descargar todas las partidas de un torneo
    fun downloadTournamentGames(games: List<GameRecord>) {
        pendingExportGames = games
        val first = games.firstOrNull()
        val fileName = "B-Chess_Torneo_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(java.util.Date(first?.dateMs ?: System.currentTimeMillis()))}_vs_${first?.opponent?.replace(" ", "_") ?: "Rival"}_${games.size}.pgn"
        exportPgn.launch(fileName)
    }

    // Helper para copiar todas las partidas de un torneo al portapapeles
    fun copyTournamentGames(games: List<GameRecord>) {
        val pgn = GameHistoryStore.exportPgn(games)
        clipboard.setText(androidx.compose.ui.text.AnnotatedString(pgn))
        pgnMessage = "PGN del torneo copiado al portapapeles (${games.size} partidas)"
    }

    pendingCrop?.let { bmp ->
        PhotoCropDialog(
            bitmap = bmp,
            onConfirm = { cropped ->
                try {
                    val b64 = encodeProfilePhoto(cropped)
                    if (b64.isBlank()) {
                        photoError = "No se pudo preparar la foto. Prueba con otra imagen."
                    } else {
                        onPhotoCropped(b64)
                        photoError = null
                        pendingCrop = null
                    }
                } catch (e: Exception) {
                    photoError = "No se pudo guardar la foto. Prueba con otra imagen."
                }
            },
            onDismiss = { pendingCrop = null }
        )
    }

    // Inicializar nombre: vacío si primera vez, o nombre guardado para editar
    LaunchedEffect(localName, profileSetupRequired) {
        nameText = if (profileSetupRequired && localName == "Jugador") "" else localName
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        photoError?.let {
            Text(it, color = Color(0xFFFF6B6B), fontSize = 12.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (profileSetupRequired) "Crea tu perfil" else "Perfil", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Text1)
            if (!profileSetupRequired && remoteName.isNotBlank()) {
                Spacer(Modifier.width(12.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF12241B),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1E3B2B))
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(7.dp).background(Green, RoundedCornerShape(50)))
                        Text("Conectado", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9BE3BD))
                    }
                }
            }
            if (!profileSetupRequired) {
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(if (editMode) Color(0xFF2A2412) else Color(0xFF161C24), RoundedCornerShape(11.dp))
                        .border(1.dp, if (editMode) Color(0xFF3A3120) else Line2, RoundedCornerShape(11.dp))
                        .clickable { editMode = !editMode },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = if (editMode) "Ocultar edición del perfil" else "Editar perfil",
                        tint = if (editMode) Gold else Color(0xFFC9D2DE),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        if (!profileSetupRequired && connected && remoteProfile != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F0F0F), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF3A3524), RoundedCornerShape(14.dp))
                    .clickable { onViewRivalProfile() }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RemoteAvatarMini(remoteProfile.photoBase64, remoteProfile.name.ifBlank { "R" })
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Ver perfil de ${remoteProfile.name.ifBlank { remoteName.ifBlank { "Rival" } }}",
                            color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1
                        )
                        Text(
                            "${remoteProfile.total} jugadas · ${remoteProfile.wins}V · ${remoteProfile.losses}D · ${remoteProfile.draws}E",
                            color = Muted, fontSize = 11.sp
                        )
                        if (remoteProfile.bio.isNotBlank()) {
                            Text(
                                remoteProfile.bio,
                                color = Color(0xFFB9C4D1),
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                    Text("→", color = Gold, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (!editMode) {
            // Vista de solo lectura del perfil: la edición se abre desde el engranaje
            SectionLabel("TU PERFIL")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141A22), RoundedCornerShape(14.dp))
                    .border(1.dp, Line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(photoBase64, localName.ifBlank { "T" })
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        localName.ifBlank { "Jugador" },
                        color = Text1,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    if (profileBio.isNotBlank()) {
                        Text(
                            profileBio,
                            color = Color(0xFFB9C4D1),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Text(
                            "Toca el engranaje para editar tu foto, nombre y descripción",
                            color = Muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            // ==== RATING (panel completo desde Room, como B-Chess Desktop) ====
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.HorizontalDivider(color = Line)
            Spacer(Modifier.height(9.dp))
            RatingFromProfile(
                profile = eloProfile,
                showSlider = true
            )
        } else {
        // Profile photo (round avatar + crop)
        SectionLabel("FOTO DE PERFIL")
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(photoBase64, localName.ifBlank { "T" })
            Spacer(Modifier.width(14.dp))
            Column {
                // Tres formas de elegir foto: galería, archivos o cámara.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { picker.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27342F), contentColor = Color(0xFFB8D0C2)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                    ) {
                        Text(
                            when {
                                profileSetupRequired && photoBase64.isBlank() -> "Agregar foto"
                                else -> "Galería"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = { filePicker.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27342F), contentColor = Color(0xFFB8D0C2)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                    ) {
                        Text("Archivos", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val uri = newCameraUri()
                            if (uri != null) {
                                cameraUri = uri
                                takePhoto.launch(uri)
                            } else {
                                photoError = "No se pudo abrir la cámara"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27342F), contentColor = Color(0xFFB8D0C2)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                    ) {
                        Text("Cámara", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (profileSetupRequired) "Elige una foto o un avatar para completar tu perfil."
                    else "Pellizca para acercar · arrastra para posicionar",
                    color = Muted,
                    fontSize = 11.sp
                )
                photoError?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        // Galería interna de avatares (animales), sin internet.
        Spacer(Modifier.height(6.dp))
        Text("AVATARES", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BUILT_IN_AVATARS.forEach { emoji ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF101012))
                        .border(1.dp, Line2, CircleShape)
                        .clickable {
                            val b64 = encodeProfilePhoto(emojiAvatarBitmap(emoji))
                            if (b64.isBlank()) {
                                photoError = "No se pudo crear el avatar"
                            } else {
                                onPhotoCropped(b64)
                                photoError = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 22.sp)
                }
            }
        }

        // Name field (moved before bio)
        SectionLabel("NOMBRE DEL PERFIL")
        var hasChanges by remember { mutableStateOf(false) }
        OutlinedTextField(
            value = nameText,
            onValueChange = {
                if (it.length <= 18) {
                    nameText = it
                    if (it.isNotBlank()) onNameChange(it)
                    hasChanges = true
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            label = { Text("Tu nombre", color = Muted) },
            placeholder = { Text("Escribe el nombre que usarás", color = Muted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Text1, unfocusedTextColor = Text1,
                cursorColor = Gold, focusedBorderColor = Gold, unfocusedBorderColor = Line2,
                focusedContainerColor = Color(0xFF0F141B), unfocusedContainerColor = Color(0xFF0F141B)
            )
        )
        Text(
            if (profileSetupRequired) "Este es el nombre que verán tus rivales."
            else "El nombre actual está cargado; puedes editarlo o reemplazarlo.",
            color = Muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        if (hasChanges && nameText.isNotBlank()) {
            Text("Nombre guardado automáticamente", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
        }

        // Bio / Descripción (moved after name)
        SectionLabel("DESCRIPCIÓN / BIO")
        OutlinedTextField(
            value = bioText,
            onValueChange = {
                if (it.length <= 160) {
                    bioText = it
                    onBioChange(it)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            label = { Text("Tu descripción", color = Muted) },
            placeholder = { Text("Ej.: Maestro de ritmos rápidos, me gusta el juego posicional…", color = Muted) },
            supportingText = { Text("${bioText.length}/160", color = Muted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Text1, unfocusedTextColor = Text1,
                cursorColor = Gold, focusedBorderColor = Gold, unfocusedBorderColor = Line2,
                focusedContainerColor = Color(0xFF0F141B), unfocusedContainerColor = Color(0xFF0F141B)
            )
        )
        Text(
            "Añade una frase sobre ti; la verán tus rivales en tu perfil compartido.",
            color = Muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 4.dp)
        )

        // Botón principal: solo dentro del engranaje (edición)
        val canContinue = nameText.isNotBlank() && (!profileSetupRequired || photoBase64.isNotBlank())
        Button(
            onClick = {
                // Editando desde el engranaje: guardar y permanecer en el perfil.
                if (profileSetupRequired) {
                    onProfileSaved()
                    onContinue()
                } else {
                    onProfileSaved()
                    editMode = false
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = canContinue,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF789889),
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF29312E),
                disabledContentColor = Muted
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
        ) {
            Text(if (profileSetupRequired) continueLabel else "Guardar cambios", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        } // fin edición del perfil


        // History (PGN) — each entry replays with its captured data
        if (!profileSetupRequired) Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("HISTORIAL (PGN)")
            Spacer(Modifier.weight(1f))
            if (history.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text("Borrar todo", color = Color(0xFFFF9B9B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (!profileSetupRequired) {
            // Pestañas: Historial, Torneos, Análisis
            var currentTab by remember { mutableStateOf(ProfileTab.HISTORY) }
            val tournamentGames = history.filter { it.gameType == "tournament" }
            val tournamentGroups = tournamentGames.groupBy { it.tournamentId ?: "legacy" }
            // Contar torneos (grupos), no partidas
            val tournamentCount = tournamentGroups.size
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryTab(
                    label = "Historial",
                    selected = currentTab == ProfileTab.HISTORY,
                    modifier = Modifier.weight(1f)
                ) { currentTab = ProfileTab.HISTORY }
                HistoryTab(
                    label = "Torneos${if (tournamentCount > 0) " ($tournamentCount)" else ""}",
                    selected = currentTab == ProfileTab.TOURNAMENTS,
                    modifier = Modifier.weight(1f),
                    accent = true
                ) { currentTab = ProfileTab.TOURNAMENTS }
                HistoryTab(
                    label = "Análisis",
                    selected = currentTab == ProfileTab.ANALYSIS,
                    modifier = Modifier.weight(1f)
                ) { currentTab = ProfileTab.ANALYSIS }
            }

            // Contenido según pestaña
            // Ordenar grupos por fecha descendente (más reciente primero)
            val sortedGroups = tournamentGroups.toList().sortedByDescending { (_, games) -> games.firstOrNull()?.dateMs ?: 0L }
            // Por defecto seleccionar el torneo más reciente, no "todos"
            var selectedTournament by remember { mutableStateOf<String?>(sortedGroups.firstOrNull()?.first) }
            val tournamentVisible = if (selectedTournament == null) tournamentGames
                else tournamentGames.filter { (it.tournamentId ?: "legacy") == selectedTournament }
            val visibleHistory = when (currentTab) {
                ProfileTab.HISTORY -> history.filter { it.gameType != "tournament" }
                ProfileTab.TOURNAMENTS -> tournamentVisible
                ProfileTab.ANALYSIS -> history // para el análisis usamos todo el historial
            }
            val isTournamentTab = currentTab == ProfileTab.TOURNAMENTS

            when (currentTab) {
                ProfileTab.HISTORY, ProfileTab.TOURNAMENTS -> {
                    StatsHud(visibleHistory, isTournamentTab)
                }
                ProfileTab.ANALYSIS -> {
                    // Análisis completo con StatsCalculator (replica Desktop)
                    StatsAnalysisPanel(history)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { importPgn.launch(arrayOf("application/x-chess-pgn", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Text1),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text("Cargar PGN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        pendingExportGames = visibleHistory
                        exportPgn.launch(if (isTournamentTab) "b-chess-torneos.pgn" else "chess-x-partidas.pgn")
                    },
                    modifier = Modifier.weight(1f),
                    enabled = visibleHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Text1),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text("Guardar PGN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        val pgn = GameHistoryStore.exportPgn(visibleHistory)
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(pgn))
                        pgnMessage = "PGN copiado al portapapeles (${visibleHistory.size} partidas)"
                    },
                    modifier = Modifier.weight(1f),
                    enabled = visibleHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line2),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Text1),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar", tint = Text1, modifier = Modifier.size(16.dp))
                        Text("Copiar PGN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text("${visibleHistory.size}/${GameHistoryStore.MAX_RECORDS} partidas mostradas. Se reemplazan automáticamente las más antiguas.", color = Muted, fontSize = 11.sp)
            pgnMessage?.let { Text(it, color = if (it.startsWith("Error:")) Color(0xFFFF9B9B) else Green, fontSize = 11.sp) }
            if (visibleHistory.isEmpty()) {
                Text(
                    if (isTournamentTab) "Sin partidas de torneo guardadas. En un torneo por Bluetooth o Internet aparecerán aquí."
                    else "Sin partidas guardadas. Al terminar una por Bluetooth, Internet o contra Stockfish aparecerá aquí.",
                    color = Muted,
                    fontSize = 12.sp
                )
            } else if (isTournamentTab) {
                // Selector de torneo: permite ver todos los torneos o uno concreto.
                if (tournamentGroups.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Chip "Ver todos"
                        TournamentChip(
                            label = "Ver todos (${tournamentGames.size})",
                            selected = selectedTournament == null
                        ) { selectedTournament = null }
                        // Torneos ordenados por fecha (más reciente primero)
                        sortedGroups.forEach { (gid, games) ->
                            val firstGame = games.firstOrNull()
                            val dateStr = firstGame?.dateLabel()?.take(5) ?: ""
                            val opponent = firstGame?.opponent?.ifBlank { "Rival" } ?: "Rival"
                            TournamentChip(
                                label = "$dateStr · $opponent · ${games.size}",
                                selected = selectedTournament == gid
                            ) { selectedTournament = gid }
                        }
                    }
                }
                // Partidas agrupadas por torneo (con cabecera resumen por grupo).
                if (selectedTournament == null) {
                    tournamentGroups.forEach { (gid, games) ->
                        TournamentGroupHeader(
                            games = games,
                            onDownload = { downloadTournamentGames(games) },
                            onCopy = { copyTournamentGames(games) }
                        )
                        games.forEach { rec ->
                            HistoryItem(
                                rec = rec,
                                onReplay = { onReplay(rec) },
                                onDelete = { onDeleteGame(rec) },
                                onDownload = { downloadSingleGame(rec) },
                                onCopy = { copySingleGame(rec) }
                            )
                        }
                    }
                } else {
                    tournamentVisible.forEach { rec ->
                        HistoryItem(
                            rec = rec,
                            onReplay = { onReplay(rec) },
                            onDelete = { onDeleteGame(rec) },
                            onDownload = { downloadSingleGame(rec) },
                            onCopy = { copySingleGame(rec) }
                        )
                    }
                }
            } else {
                visibleHistory.forEach { rec ->
                    HistoryItem(
                        rec = rec,
                        onReplay = { onReplay(rec) },
                        onDelete = { onDeleteGame(rec) },
                        onDownload = { downloadSingleGame(rec) },
                        onCopy = { copySingleGame(rec) }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun HistoryTab(label: String, selected: Boolean, modifier: Modifier = Modifier, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(
                if (selected) (if (accent) Color(0x26E2B94E) else Color(0xFF1F2820)) else Card2,
                RoundedCornerShape(12.dp)
            )
            .border(1.dp, if (selected) (if (accent) Gold else Line2) else Line2, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) (if (accent) Gold else Text1) else Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun StatPill(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Card, RoundedCornerShape(10.dp))
            .border(1.dp, Line, RoundedCornerShape(10.dp))
            .padding(vertical = 9.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

/**
 * Chip de resumen estilo B-Chess Desktop: punto de color, etiqueta y conteo.
 * Categorías: Blancas, Negras, vs IA, En línea.
 */
@Composable
internal fun SummaryChip(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(9.dp))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Text(value.toString(), color = color, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun StatsHud(records: List<GameRecord>, tournamentTab: Boolean) {
    if (records.isEmpty()) return
    val total = records.size
    val wins = records.count { it.localWon == true }
    val draws = records.count { it.localWon == null }
    val losses = total - wins - draws
    val winRate = if (total > 0) (wins * 100) / total else 0
    val streak = records.takeWhile { it.localWon == true }.count()
    val accent = if (tournamentTab) Gold else Green
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card2, RoundedCornerShape(14.dp))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // El rating NO se repite aquí: ya se muestra en la tarjeta "TU PERFIL".
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill("Partidas", total.toString(), Text1, Modifier.weight(1f))
            StatPill("Ganadas", wins.toString(), Green, Modifier.weight(1f))
            StatPill("Empates", draws.toString(), Gold, Modifier.weight(1f))
            StatPill("Perdidas", losses.toString(), Color(0xFFFF9B9B), Modifier.weight(1f))
        }
        // ==== CHIPS DE RESUMEN (estilo B-Chess Desktop) ====
        // Blancas / Negras / vs IA / En línea con el color de cada categoría
        val whites = records.count { it.localColorWhite }
        val blacks = total - whites
        val aiGames = records.count { it.gameType == "practice" }
        val onlineGames = total - aiGames
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryChip("Blancas", whites, Color(0xFF58A6FF), Modifier.weight(1f))
            SummaryChip("Negras", blacks, Color(0xFFA371F7), Modifier.weight(1f))
            SummaryChip("vs IA", aiGames, Color(0xFFF0883E), Modifier.weight(1f))
            SummaryChip("En línea", onlineGames, Color(0xFF39D2C0), Modifier.weight(1f))
        }
        // Balance W/D/L en una sola barra proporcional (gráfico visual)
        Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(8.dp)).background(Card)) {
            if (wins > 0) Box(Modifier.weight(wins.toFloat()).fillMaxHeight().background(Green))
            if (draws > 0) Box(Modifier.weight(draws.toFloat()).fillMaxHeight().background(Gold))
            if (losses > 0) Box(Modifier.weight(losses.toFloat()).fillMaxHeight().background(Color(0xFFFF6B6B)))
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Win rate $winRate% · Racha $streak", color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text("Última: ${records.firstOrNull()?.dateLabel().orEmpty()}", color = Muted, fontSize = 10.sp)
        }
        // ==== GRÁFICO LINEAL DE DOS EJES - RESULTADOS DE ÚLTIMAS PARTIDAS ====
        Text("Historial de resultados", color = Muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        LineChart(
            points = records.takeLast(20).reversed().mapIndexed { i, r ->
                ChartPoint(
                    x = i.toFloat(),
                    y = when (r.localWon) {
                        true -> 2f   // Victoria
                        null -> 1f   // Empate
                        false -> 0f  // Derrota
                    },
                    color = when (r.localWon) {
                        true -> Green
                        null -> Gold
                        false -> Color(0xFFFF6B6B)
                    },
                    label = r.dateLabel().take(5)
                )
            },
            modifier = Modifier.fillMaxWidth().height(120.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
            Box(modifier = Modifier.size(10.dp).background(Green, RoundedCornerShape(2.dp)))
            Text("Victoria", color = Green, fontSize = 10.sp)
            Box(modifier = Modifier.size(10.dp).background(Gold, RoundedCornerShape(2.dp)))
            Text("Empate", color = Gold, fontSize = 10.sp)
            Box(modifier = Modifier.size(10.dp).background(Color(0xFFFF6B6B), RoundedCornerShape(2.dp)))
            Text("Derrota", color = Color(0xFFFF6B6B), fontSize = 10.sp)
        }
    }
}

@Composable
private fun StatsAnalysisPanel(records: List<GameRecord>) {
    if (records.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sin datos para analizar", color = Text1, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Juega partidas para ver estadísticas detalladas.", color = Muted, fontSize = 13.sp)
        }
        return
    }

    // Calcular estadísticas con manejo de errores (evita crash si computeAll falla)
    val statsState = remember(records) { mutableStateOf<ProfileStats?>(null) }
    val errorState = remember { mutableStateOf<String?>(null) }

    LaunchedEffect(records) {
        try {
            // Cálculo en background para no bloquear UI
            val result = withContext(Dispatchers.Default) {
                StatsCalculator.computeAll(records)
            }
            statsState.value = result
        } catch (e: Exception) {
            errorState.value = "Error al calcular estadísticas: ${e.message}"
        }
    }

    val error = errorState.value
    if (error != null) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(error, color = Color(0xFFFF9B9B), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Intenta recargar la app o contacta al desarrollador.", color = Muted, fontSize = 12.sp)
        }
        return
    }

    val s = statsState.value
    if (s == null) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Calculando estadísticas...", color = Muted, fontSize = 14.sp)
            CircularProgressIndicator(color = Gold, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        }
        return
    }
    // Sin scroll interno: el padre (LobbyScreen) ya tiene verticalScroll
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Tabla de resumen (misma que stats-summary-table del Desktop)
        StatsSummaryTable(s.summary)

        // Los 5 cuadros del Desktop, aquí en cascada (uno encima del otro)
        // porque en el móvil no caben dos columnas.
        StatsChartCard(
            title = "Resumen general",
            subtitle = "Cuántas partidas has ganado, empatado o perdido, cuántas jugaste con blancas o negras, y cuántas fueron vs IA o en línea."
        ) {
            StatsSummaryView(s.summary)
        }

        StatsChartCard(
            title = "Flujo de partidas",
            subtitle = "Cómo se reparte cada partida: tu color → tu resultado → cómo terminó (mate, tiempo, abandono…)."
        ) {
            StatsFlowView(s.flow)
        }

        StatsChartCard(
            title = "Aperturas más usadas",
            subtitle = "Primera y segunda jugada de tus partidas. El color indica frecuencia: azul = poco usada, rojo = muy usada."
        ) {
            StatsOpeningsView(s.openings)
        }

        StatsChartCard(
            title = "Progreso de resultados",
            subtitle = "% de victorias acumulado a medida que juegas más partidas (P1, P2, P3…). Compara tu rendimiento total, vs IA y en línea."
        ) {
            StatsProgressView(s.progress)
        }

        StatsChartCard(
            title = "Resultados por color",
            subtitle = "Acumulado de ganadas / empatadas / perdidas jugando con blancas (líneas sólidas) y con negras (discontinuas)."
        ) {
            StatsColorFormView(s.colorForm)
        }
    }
}

@Composable
private fun StatsChartCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card2, RoundedCornerShape(14.dp))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, color = Text1, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        content()
    }
}

private fun readPgnArchive(input: InputStream): String {
    val text = StringBuilder()
    input.bufferedReader(StandardCharsets.UTF_8).use { reader ->
        val buffer = CharArray(8192)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            if (text.length + read > PgnArchive.MAX_ARCHIVE_CHARS) {
                throw IOException("El archivo PGN supera el tamaño máximo permitido.")
            }
            text.append(buffer, 0, read)
        }
    }
    return text.toString()
}

private fun downscale(src: Bitmap?, maxDim: Int): Bitmap? {
    if (src == null) return null
    val longest = maxOf(src.width, src.height)
    if (longest <= maxDim) return src
    val ratio = maxDim.toFloat() / longest.toFloat()
    val out = Bitmap.createScaledBitmap(src, (src.width * ratio).toInt(), (src.height * ratio).toInt(), true)
    if (out !== src) src.recycle()
    return out
}

/** Punto de datos para el gráfico lineal de resultados. */
data class ChartPoint(val x: Float, val y: Float, val color: Color, val label: String = "")

/** Gráfico lineal de dos ejes para mostrar historial de resultados de partidas. */
@Composable
private fun LineChart(points: List<ChartPoint>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    Canvas(modifier = modifier) {
        val size = size
        val width = size.width
        val height = size.height
        val padding = 16f
        val plotWidth = width - padding * 2
        val plotHeight = height - padding * 2

        if (points.size < 2) return@Canvas

        val minX = points.firstOrNull()?.x ?: 0f
        val maxX = points.lastOrNull()?.x ?: 0f
        val rangeX = if (maxX > minX) maxX - minX else 1f

        // Ejes
        drawLine(
            color = Line,
            start = Offset(padding, padding),
            end = Offset(padding, padding + plotHeight),
            strokeWidth = 1f
        )
        drawLine(
            color = Line,
            start = Offset(padding, padding + plotHeight),
            end = Offset(padding + plotWidth, padding + plotHeight),
            strokeWidth = 1f
        )

        // Dibujar puntos y línea
        for (i in points.indices) {
            val p = points[i]
            val px = padding + ((p.x - minX) / rangeX) * plotWidth
            val py = padding + plotHeight - (p.y / 2f) * plotHeight

            // Línea entre puntos
            if (i > 0) {
                val prev = points[i - 1]
                val prevX = padding + ((prev.x - minX) / rangeX) * plotWidth
                val prevY = padding + plotHeight - (prev.y / 2f) * plotHeight
                drawLine(
                    color = p.color.copy(alpha = 0.7f),
                    start = Offset(prevX, prevY),
                    end = Offset(px, py),
                    strokeWidth = 2f
                )
            }

            // Punto
            drawCircle(
                color = p.color,
                center = Offset(px, py),
                radius = 4f
            )
            drawCircle(
                color = Color.White,
                center = Offset(px, py),
                radius = 2f
            )

            // Etiqueta del eje X (fecha)
            if (i % 5 == 0 || i == points.lastIndex) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = Muted.toArgb()
                        textSize = 8f
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                    native.drawText(p.label, px - 15f, padding + plotHeight + 4f, paint)
                }
            }
        }

        // Etiquetas del eje Y
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val paintG = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Green.toArgb(); textSize = 10f }
            val paintE = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Gold.toArgb(); textSize = 10f }
            val paintP = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color(0xFFFF6B6B).toArgb(); textSize = 10f }
            native.drawText("G", 4f, padding - 6f, paintG)
            native.drawText("E", 4f, padding + plotHeight / 2 - 6f, paintE)
            native.drawText("P", 4f, padding + plotHeight - 4f, paintP)
        }
    }
}

fun decodePhoto(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    val raw = base64.substringAfter("base64,", base64)
    return runCatching {
        val bytes = Base64.decode(raw, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
}

@Composable
private fun TournamentChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0x26E2B94E) else Card2)
            .border(1.dp, if (selected) Gold else Line2, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Gold else Muted,
            maxLines = 1
        )
    }
}

/** Cabecera resumen de un torneo en el historial (marcador agregado del grupo). */
@Composable
private fun TournamentGroupHeader(
    games: List<GameRecord>,
    onDownload: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null
) {
    if (games.isEmpty()) return
    val localWins = games.count { it.localWon == true }
    val remoteWins = games.count { it.localWon == false }
    val draws = games.count { it.localWon == null }
    val total = games.size
    val opponent = games.firstOrNull()?.opponent?.ifBlank { "Rival" } ?: "Rival"
    val dateLabel = games.firstOrNull()?.dateLabel() ?: ""
    val won = localWins > remoteWins
    val lost = remoteWins > localWins
    val accent = when {
        won -> Green
        lost -> Color(0xFFFF6B6B)
        else -> Gold
    }
    val scoreText = when {
        won -> "GANASTE EL TORNEO"
        lost -> "PERDISTE EL TORNEO"
        else -> "TORNEO EMPATADO"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF161C24), RoundedCornerShape(12.dp))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TORNEO vs $opponent", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Text1, modifier = Modifier.weight(1f))
            Text("$total ${if (total == 1) "partida" else "partidas"}", fontSize = 10.5.sp, color = Muted)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$localWins - $draws - $remoteWins",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Spacer(Modifier.width(8.dp))
            Text(scoreText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = accent)
            Spacer(Modifier.weight(1f))
            if (dateLabel.isNotBlank()) Text(dateLabel, fontSize = 10.sp, color = Muted)
            // Botones de descarga/copia para el torneo completo
            onDownload?.let {
                IconButton(onClick = it, modifier = Modifier.size(30.dp).padding(start = 8.dp)) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = "Descargar torneo", tint = Color(0xFF58A6FF), modifier = Modifier.size(18.dp))
                }
            }
            onCopy?.let {
                IconButton(onClick = it, modifier = Modifier.size(30.dp).padding(start = 4.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar torneo", tint = Color(0xFF58A6FF), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
/**
 * Avatar compacto de un participante del historial.
 * - Stockfish (partidas de práctica): se muestra su icono oficial.
 * - Persona: su foto de perfil si la tenía al jugar la partida.
 * - Si no hay foto se muestra la inicial.
 * El borde indica el color con el que jugó: azul = blancas, morado = negras.
 */
private fun HistoryPlayerAvatar(
    photo: String?,
    name: String,
    isWhite: Boolean,
    isStockfish: Boolean
) {
    val border = if (isWhite) Color(0xFF58A6FF) else Color(0xFFA371F7)
    val bmp = remember(photo, isStockfish) {
        if (isStockfish) null else decodePhoto(photo)
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (isStockfish) Color(0xFF2A2412) else Color(0xFF1A212B))
            .border(1.5.dp, border.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            isStockfish -> Image(
                painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
                contentDescription = "Stockfish",
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Foto de $name",
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            else -> Text(
                (name.firstOrNull() ?: '?').uppercaseChar().toString(),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = border
            )
        }
    }
}

@Composable
private fun HistoryItem(
    rec: GameRecord,
    onReplay: () -> Unit,
    onDelete: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null
) {
    // Quién es quién: la foto de cada lado corresponde SIEMPRE al color con el
    // que jugó esa persona (blancas a la izquierda, negras a la derecha).
    val localIsWhite = rec.localColorWhite
    val localName = rec.playerName.ifBlank { "Tú" }
    val rivalName = rec.opponent.ifBlank { "Rival" }
    val whiteName = if (localIsWhite) localName else rivalName
    val blackName = if (localIsWhite) rivalName else localName
    val whitePhoto = if (localIsWhite) rec.localPhotoBase64 else rec.opponentPhotoBase64
    val blackPhoto = if (localIsWhite) rec.opponentPhotoBase64 else rec.localPhotoBase64
    val rivalIsStockfish = rec.gameType == com.bchess.android.data.GAME_TYPE_PRACTICE ||
        rec.opponent.equals("Stockfish", ignoreCase = true)
    val whiteIsStockfish = rivalIsStockfish && !localIsWhite
    val blackIsStockfish = rivalIsStockfish && localIsWhite

    // Resultado LOCAL (colorea y etiqueta solo al jugador local)
    val localResultLabel = when (rec.localWon) {
        true -> "HAS GANADO"
        false -> "HAS PERDIDO"
        null -> "TABLAS"
    }
    val localResultColor = when (rec.localWon) {
        true -> Green
        false -> Color(0xFFFF6B6B)
        null -> Gold
    }
    val resultLabel = when (rec.localWon) {
        true -> "Victoria"
        false -> "Derrota"
        null -> "Tablas"
    }
    val resultColor = localResultColor

    // Motivo de fin
    val endReasonLabel = rec.endReason?.let { reason ->
        when (reason) {
            "CHECKMATE" -> "Jaque mate"
            "TIMEOUT" -> "Tiempo"
            "RESIGNATION" -> "Abandono"
            "DRAW_AGREED" -> "Tablas acordadas"
            "STALEMATE" -> "Rey ahogado"
            "DRAW_INSUFFICIENT" -> "Material insuficiente"
            "DRAW_FIFTY" -> "Regla 50 mov."
            "DRAW_REPETITION" -> "Repetición"
            else -> reason
        }
    }

    // Color con el que se jugó (chips con color, como en Desktop)
    val sideLabel = if (localIsWhite) "Blancas" else "Negras"
    val sideColor = if (localIsWhite) Color(0xFF58A6FF) else Color(0xFFA371F7)

    val modeLabel = when (rec.gameType) {
        "practice" -> "vs IA"
        "tournament" -> "Torneo"
        "internet" -> "En línea"
        else -> "Bluetooth"
    }

    // Marcador estilo lichess: ganador resaltado, perdedor atenuado
    val whiteWon = rec.result == "1-0"
    val blackWon = rec.result == "0-1"
    val isDraw = !whiteWon && !blackWon
    val scoreText = when { whiteWon -> "1 - 0"; blackWon -> "0 - 1"; else -> "½ - ½" }
    val whiteColor = when { whiteWon -> Green; isDraw -> Gold; else -> Muted }
    val blackColor = when { blackWon -> Green; isDraw -> Gold; else -> Muted }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Card, RoundedCornerShape(10.dp))
            .border(1.dp, Line, RoundedCornerShape(10.dp))
            .clickable { onReplay() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Blancas: siempre a la izquierda.
            HistoryPlayerAvatar(
                photo = whitePhoto,
                name = whiteName,
                isWhite = true,
                isStockfish = whiteIsStockfish
            )
            Spacer(Modifier.width(9.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        whiteName,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        fontWeight = if (whiteWon) FontWeight.ExtraBold else FontWeight.Medium,
                        color = whiteColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        " $scoreText ",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Text1,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        blackName,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        fontWeight = if (blackWon) FontWeight.ExtraBold else FontWeight.Medium,
                        color = blackColor,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                }
                // Resultado, color con el que se jugó y tipo de partida
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HistoryChip(resultLabel, resultColor)
                    HistoryChip(sideLabel, sideColor)
                    HistoryChip(modeLabel, Muted)
                }
                // Resultado LOCAL, con etiqueta explícita "TÚ" para que no se
                // confunda con el del rival.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "TÚ",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Muted,
                        modifier = Modifier
                            .background(Color(0xFF1A212B), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                    Text(
                        localResultLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = localResultColor
                    )
                    if (rec.localWon == true) {
                        Icon(
                            imageVector = Icons.Outlined.EmojiEvents,
                            contentDescription = "Victoria",
                            tint = Green,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                // Motivo de fin (si existe)
                endReasonLabel?.let { reason ->
                    Text(
                        "Fin: $reason",
                        fontSize = 9.sp,
                        color = Muted.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium
                    )
                }
                // Comentario/anotación que el jugador escribió al terminar.
                if (rec.annotation.isNotBlank()) {
                    Text(
                        "📝 ${rec.annotation}",
                        fontSize = 10.sp,
                        color = Gold,
                        lineHeight = 14.sp,
                        maxLines = 4,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1A1710), RoundedCornerShape(6.dp))
                            .border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }
                Text(
                    "${rec.dateLabel()} · ${rec.movesSan.size} jugadas",
                    fontSize = 9.5.sp,
                    color = Muted,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(9.dp))
            // Negras: siempre a la derecha.
            HistoryPlayerAvatar(
                photo = blackPhoto,
                name = blackName,
                isWhite = false,
                isStockfish = blackIsStockfish
            )
        }

        // Botones en su propia fila, bien separados y con area tactil normal.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onReplay, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Reproducir partida",
                    tint = Gold,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            onDownload?.let {
                IconButton(onClick = it, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = "Descargar PGN",
                        tint = Color(0xFF58A6FF),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            onCopy?.let {
                IconButton(onClick = it, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copiar PGN",
                        tint = Color(0xFF58A6FF),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar partida",
                    tint = Color(0xFFFF9B9B),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Chip pequeño con borde y fondo teñidos del color del resultado/rol/color. */
@Composable
private fun HistoryChip(text: String, color: Color) {
    Text(
        text,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

@Composable
internal fun RemoteAvatarMini(photo: String?, name: String) {
    val bmp = remember(photo) { decodePhoto(photo) }
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(Color(0xFF1A2433))
            .border(1.dp, Color(0xFF24324A), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(bitmap = bmp.asImageBitmap(), contentDescription = name, modifier = Modifier.fillMaxSize().clip(CircleShape))
        } else {
            Text((name.firstOrNull() ?: 'R').uppercaseChar().toString(), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Text1)
        }
    }
}

@Composable
fun ProfileAvatar(photoBase64: String, name: String) {
    val bmp = remember(photoBase64) { decodePhoto(photoBase64) }
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color(0xFF15251D))
            .border(2.dp, Green.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Foto de perfil",
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                (name.firstOrNull() ?: 'T').uppercaseChar().toString(),
                fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Green
            )
        }
    }
}
