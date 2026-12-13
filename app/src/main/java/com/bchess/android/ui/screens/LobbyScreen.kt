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
import androidx.compose.material.icons.filled.Person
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

/** Avatares incluidos en la app: imágenes de B-Chess Desktop (recortadas sin fondo blanco). */
private val BUILT_IN_AVATAR_IMAGES = listOf(
    com.bchess.android.R.drawable.avatar_anime,
    com.bchess.android.R.drawable.avatar_sheet1_1,
    com.bchess.android.R.drawable.avatar_sheet1_2,
    com.bchess.android.R.drawable.avatar_sheet1_3,
    com.bchess.android.R.drawable.avatar_sheet1_5,
    com.bchess.android.R.drawable.avatar_sheet1_6,
    com.bchess.android.R.drawable.avatar_sheet1_7,
    com.bchess.android.R.drawable.avatar_sheet1_8,
    com.bchess.android.R.drawable.avatar_sheet2_1,
    com.bchess.android.R.drawable.avatar_sheet2_2,
    com.bchess.android.R.drawable.avatar_sheet2_3,
    com.bchess.android.R.drawable.avatar_sheet2_4,
    com.bchess.android.R.drawable.avatar_sheet2_5,
    com.bchess.android.R.drawable.avatar_sheet2_6
)

/** Avatares propios incluidos en la app (dibujo vectorial, sin emojis, sin internet). */
private val BUILT_IN_AVATARS = listOf(
    AvatarDesign.KING, AvatarDesign.KNIGHT, AvatarDesign.ROOK, AvatarDesign.BISHOP,
    AvatarDesign.PAWN, AvatarDesign.QUEEN, AvatarDesign.SHIELD, AvatarDesign.CROWN,
    AvatarDesign.TOWER, AvatarDesign.STAR, AvatarDesign.DIAMOND, AvatarDesign.BOLT,
    AvatarDesign.FLAME, AvatarDesign.WAVE, AvatarDesign.MOUNTAIN, AvatarDesign.FALCON
)

private enum class AvatarDesign { KING, KNIGHT, ROOK, BISHOP, PAWN, QUEEN, SHIELD, CROWN, TOWER, STAR, DIAMOND, BOLT, FLAME, WAVE, MOUNTAIN, FALCON }

private fun avatarPalette(design: AvatarDesign): Pair<Int, Int> = when (design) {
    AvatarDesign.KING -> 0xFF1E3A2F.toInt() to 0xFFE2C36A.toInt()
    AvatarDesign.KNIGHT -> 0xFF1A2E3D.toInt() to 0xFF8FC7E8.toInt()
    AvatarDesign.ROOK -> 0xFF2A2238.toInt() to 0xFFC9A7F0.toInt()
    AvatarDesign.BISHOP -> 0xFF1F2E24.toInt() to 0xFF9AD1A3.toInt()
    AvatarDesign.PAWN -> 0xFF2D2A1E.toInt() to 0xFFE6C98A.toInt()
    AvatarDesign.QUEEN -> 0xFF351F2A.toInt() to 0xFFF0A8C0.toInt()
    AvatarDesign.SHIELD -> 0xFF1C2C36.toInt() to 0xFF8FD3C8.toInt()
    AvatarDesign.CROWN -> 0xFF332912.toInt() to 0xFFF2D06B.toInt()
    AvatarDesign.TOWER -> 0xFF202833.toInt() to 0xFFB8C7D9.toInt()
    AvatarDesign.STAR -> 0xFF1E2740.toInt() to 0xFFF3D27A.toInt()
    AvatarDesign.DIAMOND -> 0xFF182C35.toInt() to 0xFF7FD7E6.toInt()
    AvatarDesign.BOLT -> 0xFF2E2418.toInt() to 0xFFFFC86A.toInt()
    AvatarDesign.FLAME -> 0xFF331E18.toInt() to 0xFFFF9A6A.toInt()
    AvatarDesign.WAVE -> 0xFF152A36.toInt() to 0xFF7FCBFF.toInt()
    AvatarDesign.MOUNTAIN -> 0xFF1E2B22.toInt() to 0xFFB7D7A8.toInt()
    AvatarDesign.FALCON -> 0xFF2A1F2F.toInt() to 0xFFD3B0F2.toInt()
}

/**
 * Dibuja un avatar vectorial propio sobre fondo circular. Sin emojis.
 * El resultado pasa por el mismo pipeline base64 que la foto/cámara.
 */

/** Mini icono vectorial para la lista de avatares (Compose Canvas). */
@Composable
private fun AvatarMiniIcon(design: AvatarDesign, sizeDp: Int = 28) {
    val (_, fg) = avatarPalette(design)
    val color = Color(fg)
    androidx.compose.foundation.Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.32f
        val sw = minOf(w, h) * 0.07f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, androidx.compose.ui.geometry.Offset(x1, y1), androidx.compose.ui.geometry.Offset(x2, y2), strokeWidth = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        when (design) {
            AvatarDesign.KING -> {
                ln(cx, cy - r - r * 0.3f, cx, cy - r + r * 0.2f)
                ln(cx - r * 0.2f, cy - r - r * 0.05f, cx + r * 0.2f, cy - r - r * 0.05f)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * 0.7f, cy + r); lineTo(cx - r, cy - r * 0.1f)
                    lineTo(cx - r * 0.35f, cy + r * 0.1f); lineTo(cx, cy - r * 0.6f)
                    lineTo(cx + r * 0.35f, cy + r * 0.1f); lineTo(cx + r, cy - r * 0.1f)
                    lineTo(cx + r * 0.7f, cy + r); close()
                }
                drawPath(path, color, style = stroke)
                ln(cx - r * 0.7f, cy + r + r * 0.18f, cx + r * 0.7f, cy + r + r * 0.18f)
            }
            AvatarDesign.QUEEN -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * 0.75f, cy + r); lineTo(cx - r, cy - r * 0.1f)
                    lineTo(cx - r * 0.4f, cy + r * 0.2f); lineTo(cx, cy - r * 0.7f)
                    lineTo(cx + r * 0.4f, cy + r * 0.2f); lineTo(cx + r, cy - r * 0.1f)
                    lineTo(cx + r * 0.75f, cy + r); close()
                }
                drawPath(path, color, style = stroke)
                drawCircle(color, r * 0.08f, androidx.compose.ui.geometry.Offset(cx, cy - r * 0.82f))
                drawCircle(color, r * 0.07f, androidx.compose.ui.geometry.Offset(cx - r, cy - r * 0.22f))
                drawCircle(color, r * 0.07f, androidx.compose.ui.geometry.Offset(cx + r, cy - r * 0.22f))
            }
            AvatarDesign.ROOK -> {
                drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(cx - r * 0.7f, cy - r * 0.5f), size = androidx.compose.ui.geometry.Size(r * 1.4f, r * 1.3f), style = stroke)
                ln(cx - r * 0.7f, cy - r * 0.5f, cx - r * 0.7f, cy - r)
                ln(cx - r * 0.2f, cy - r * 0.5f, cx - r * 0.2f, cy - r * 0.85f)
                ln(cx + r * 0.2f, cy - r * 0.5f, cx + r * 0.2f, cy - r * 0.85f)
                ln(cx + r * 0.7f, cy - r * 0.5f, cx + r * 0.7f, cy - r)
                ln(cx - r * 0.7f, cy - r, cx - r * 0.2f, cy - r)
                ln(cx - r * 0.2f, cy - r * 0.85f, cx + r * 0.2f, cy - r * 0.85f)
                ln(cx + r * 0.2f, cy - r, cx + r * 0.7f, cy - r)
            }
            AvatarDesign.BISHOP -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r)
                    quadraticBezierTo(cx + r * 0.8f, cy - r * 0.2f, cx + r * 0.55f, cy + r * 0.6f)
                    lineTo(cx - r * 0.55f, cy + r * 0.6f)
                    quadraticBezierTo(cx - r * 0.8f, cy - r * 0.2f, cx, cy - r)
                    close()
                }
                drawPath(path, color, style = stroke)
                ln(cx - r * 0.2f, cy - r * 0.15f, cx + r * 0.2f, cy - r * 0.15f)
                drawCircle(color, r * 0.08f, androidx.compose.ui.geometry.Offset(cx, cy - r - r * 0.18f))
            }
            AvatarDesign.KNIGHT -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * 0.6f, cy + r); lineTo(cx - r * 0.6f, cy + r * 0.1f)
                    lineTo(cx - r * 0.2f, cy - r * 0.2f); lineTo(cx - r * 0.5f, cy - r * 0.6f)
                    lineTo(cx - r * 0.1f, cy - r); lineTo(cx + r * 0.7f, cy - r * 0.4f)
                    lineTo(cx + r * 0.6f, cy + r * 0.1f); lineTo(cx + r * 0.5f, cy + r); close()
                }
                drawPath(path, color, style = stroke)
                drawCircle(color, r * 0.08f, androidx.compose.ui.geometry.Offset(cx + r * 0.15f, cy - r * 0.45f))
            }
            AvatarDesign.PAWN -> {
                drawCircle(color, r * 0.38f, androidx.compose.ui.geometry.Offset(cx, cy - r * 0.45f), style = stroke)
                ln(cx - r * 0.55f, cy + r * 0.05f, cx + r * 0.55f, cy + r * 0.05f)
                val base = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * 0.35f, cy + r * 0.05f); lineTo(cx - r * 0.7f, cy + r)
                    lineTo(cx + r * 0.7f, cy + r); lineTo(cx + r * 0.35f, cy + r * 0.05f); close()
                }
                drawPath(base, color, style = stroke)
            }
            AvatarDesign.SHIELD -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r); lineTo(cx + r * 0.85f, cy - r * 0.55f)
                    lineTo(cx + r * 0.85f, cy + r * 0.1f)
                    quadraticBezierTo(cx + r * 0.6f, cy + r * 0.75f, cx, cy + r + r * 0.1f)
                    quadraticBezierTo(cx - r * 0.6f, cy + r * 0.75f, cx - r * 0.85f, cy + r * 0.1f)
                    lineTo(cx - r * 0.85f, cy - r * 0.55f); close()
                }
                drawPath(path, color, style = stroke)
                ln(cx, cy - r * 0.35f, cx, cy + r * 0.35f)
                ln(cx - r * 0.35f, cy, cx + r * 0.35f, cy)
            }
            AvatarDesign.CROWN -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r, cy + r * 0.6f); lineTo(cx - r, cy - r * 0.2f)
                    lineTo(cx - r * 0.45f, cy + r * 0.2f); lineTo(cx, cy - r * 0.8f)
                    lineTo(cx + r * 0.45f, cy + r * 0.2f); lineTo(cx + r, cy - r * 0.2f)
                    lineTo(cx + r, cy + r * 0.6f); close()
                }
                drawPath(path, color, style = stroke)
                ln(cx - r, cy + r * 0.85f, cx + r, cy + r * 0.85f)
            }
            AvatarDesign.TOWER -> {
                drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(cx - r * 0.65f, cy - r * 0.2f), size = androidx.compose.ui.geometry.Size(r * 1.3f, r * 1.1f), style = stroke)
                drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(cx - r * 0.85f, cy - r * 0.85f), size = androidx.compose.ui.geometry.Size(r * 1.7f, r * 0.7f), style = stroke)
                ln(cx - r * 0.45f, cy - r * 0.85f, cx - r * 0.45f, cy - r * 1.1f)
                ln(cx, cy - r * 0.85f, cx, cy - r * 1.1f)
                ln(cx + r * 0.45f, cy - r * 0.85f, cx + r * 0.45f, cy - r * 1.1f)
            }
            AvatarDesign.STAR -> {
                val path = androidx.compose.ui.graphics.Path()
                for (i in 0 until 10) {
                    val angle = Math.toRadians((i * 36 - 90).toDouble())
                    val rad = if (i % 2 == 0) r else r * 0.45
                    val px = cx + (rad.toDouble() * Math.cos(angle)).toFloat()
                    val py = cy + (rad.toDouble() * Math.sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color, style = stroke)
            }
            AvatarDesign.DIAMOND -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r); lineTo(cx + r * 0.75f, cy)
                    lineTo(cx, cy + r); lineTo(cx - r * 0.75f, cy); close()
                }
                drawPath(path, color, style = stroke)
                ln(cx - r * 0.75f, cy, cx + r * 0.75f, cy)
            }
            AvatarDesign.BOLT -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx + r * 0.2f, cy - r); lineTo(cx - r * 0.45f, cy + r * 0.05f)
                    lineTo(cx + r * 0.05f, cy + r * 0.05f); lineTo(cx - r * 0.2f, cy + r)
                    lineTo(cx + r * 0.45f, cy - r * 0.05f); lineTo(cx - r * 0.05f, cy - r * 0.05f); close()
                }
                drawPath(path, color, style = stroke)
            }
            AvatarDesign.FLAME -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r)
                    cubicTo(cx + r * 0.8f, cy - r * 0.2f, cx + r * 0.9f, cy + r * 0.4f, cx, cy + r)
                    cubicTo(cx - r * 0.9f, cy + r * 0.4f, cx - r * 0.8f, cy - r * 0.2f, cx, cy - r)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            AvatarDesign.WAVE -> {
                for (i in -1..1) {
                    val yy = cy + i * r * 0.45f
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx - r, yy)
                        cubicTo(cx - r * 0.3f, yy - r * 0.35f, cx + r * 0.3f, yy + r * 0.35f, cx + r, yy)
                    }
                    drawPath(path, color, style = stroke)
                }
            }
            AvatarDesign.MOUNTAIN -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r, cy + r * 0.7f); lineTo(cx - r * 0.2f, cy - r * 0.7f)
                    lineTo(cx + r * 0.2f, cy - r * 0.1f); lineTo(cx + r * 0.45f, cy - r * 0.45f)
                    lineTo(cx + r, cy + r * 0.7f); close()
                }
                drawPath(path, color, style = stroke)
                ln(cx - r * 1.1f, cy + r * 0.7f, cx + r * 1.1f, cy + r * 0.7f)
            }
            AvatarDesign.FALCON -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r, cy - r * 0.2f)
                    quadraticBezierTo(cx - r * 0.2f, cy - r * 0.9f, cx + r, cy - r * 0.6f)
                    lineTo(cx + r * 0.45f, cy - r * 0.25f)
                    lineTo(cx + r * 0.8f, cy + r * 0.1f)
                    lineTo(cx + r * 0.2f, cy + r * 0.1f)
                    lineTo(cx - r * 0.1f, cy + r); lineTo(cx - r * 0.2f, cy + r * 0.2f); close()
                }
                drawPath(path, color, style = stroke)
                drawCircle(color, r * 0.07f, androidx.compose.ui.geometry.Offset(cx + r * 0.45f, cy - r * 0.45f))
            }
        }
    }
}

private fun avatarBitmap(design: AvatarDesign): Bitmap {
    val size = 384
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val (bg, fg) = avatarPalette(design)
    val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = bg }
    c.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint)
    val ring = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = fg; alpha = 70; style = android.graphics.Paint.Style.STROKE; strokeWidth = 10f
    }
    c.drawCircle(size / 2f, size / 2f, size / 2f - 8f, ring)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = fg; style = android.graphics.Paint.Style.STROKE; strokeWidth = 14f
        strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
    }
    val pf = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = fg; style = android.graphics.Paint.Style.FILL }
    val cx = size / 2f; val cy = size / 2f; val r = size * 0.28f
    fun rr(l: Float, t: Float, rw: Float, rh: Float, rad: Float) =
        android.graphics.RectF(l, t, l + rw, t + rh)
    when (design) {
        AvatarDesign.KING -> {
            c.drawLine(cx, cy - r - 30f, cx, cy - r + 10f, p)
            c.drawLine(cx - 18f, cy - r - 10f, cx + 18f, cy - r - 10f, p)
            val path = android.graphics.Path().apply {
                moveTo(cx - r * 0.7f, cy + r); lineTo(cx - r, cy - r * 0.2f)
                lineTo(cx - r * 0.35f, cy + r * 0.1f); lineTo(cx, cy - r * 0.6f)
                lineTo(cx + r * 0.35f, cy + r * 0.1f); lineTo(cx + r, cy - r * 0.2f)
                lineTo(cx + r * 0.7f, cy + r); close()
            }
            c.drawPath(path, p); c.drawLine(cx - r * 0.7f, cy + r + 18f, cx + r * 0.7f, cy + r + 18f, p)
        }
        AvatarDesign.QUEEN -> {
            val path = android.graphics.Path().apply {
                moveTo(cx - r * 0.75f, cy + r); lineTo(cx - r, cy - r * 0.1f)
                lineTo(cx - r * 0.4f, cy + r * 0.2f); lineTo(cx, cy - r * 0.7f)
                lineTo(cx + r * 0.4f, cy + r * 0.2f); lineTo(cx + r, cy - r * 0.1f)
                lineTo(cx + r * 0.75f, cy + r); close()
            }
            c.drawPath(path, p); c.drawCircle(cx, cy - r * 0.82f, 8f, pf)
            c.drawCircle(cx - r, cy - r * 0.22f, 7f, pf); c.drawCircle(cx + r, cy - r * 0.22f, 7f, pf)
            c.drawLine(cx - r * 0.75f, cy + r + 18f, cx + r * 0.75f, cy + r + 18f, p)
        }
        AvatarDesign.ROOK -> {
            c.drawRect(rr(cx - r * 0.7f, cy - r * 0.5f, r * 1.4f, r * 1.3f, 0f), p)
            c.drawLine(cx - r * 0.7f, cy - r * 0.5f, cx - r * 0.7f, cy - r, p)
            c.drawLine(cx - r * 0.2f, cy - r * 0.5f, cx - r * 0.2f, cy - r * 0.85f, p)
            c.drawLine(cx + r * 0.2f, cy - r * 0.5f, cx + r * 0.2f, cy - r * 0.85f, p)
            c.drawLine(cx + r * 0.7f, cy - r * 0.5f, cx + r * 0.7f, cy - r, p)
            c.drawLine(cx - r * 0.7f, cy - r, cx - r * 0.2f, cy - r, p)
            c.drawLine(cx - r * 0.2f, cy - r * 0.85f, cx + r * 0.2f, cy - r * 0.85f, p)
            c.drawLine(cx + r * 0.2f, cy - r, cx + r * 0.7f, cy - r, p)
            c.drawLine(cx - r * 0.9f, cy + r + 18f, cx + r * 0.9f, cy + r + 18f, p)
        }
        AvatarDesign.BISHOP -> {
            val body = android.graphics.Path().apply {
                moveTo(cx, cy - r); quadTo(cx + r * 0.8f, cy - r * 0.2f, cx + r * 0.55f, cy + r * 0.6f)
                lineTo(cx - r * 0.55f, cy + r * 0.6f); quadTo(cx - r * 0.8f, cy - r * 0.2f, cx, cy - r); close()
            }
            c.drawPath(body, p); c.drawLine(cx - r * 0.2f, cy - r * 0.15f, cx + r * 0.2f, cy - r * 0.15f, p)
            c.drawCircle(cx, cy - r - 16f, 8f, pf)
            c.drawLine(cx - r * 0.75f, cy + r * 0.85f, cx + r * 0.75f, cy + r * 0.85f, p)
        }
        AvatarDesign.KNIGHT -> {
            val path = android.graphics.Path().apply {
                moveTo(cx - r * 0.6f, cy + r); lineTo(cx - r * 0.6f, cy + r * 0.1f)
                lineTo(cx - r * 0.2f, cy - r * 0.2f); lineTo(cx - r * 0.5f, cy - r * 0.6f)
                lineTo(cx - r * 0.1f, cy - r); lineTo(cx + r * 0.7f, cy - r * 0.4f)
                lineTo(cx + r * 0.6f, cy + r * 0.1f); lineTo(cx + r * 0.5f, cy + r); close()
            }
            c.drawPath(path, p); c.drawCircle(cx + r * 0.15f, cy - r * 0.45f, 8f, pf)
            c.drawLine(cx - r * 0.8f, cy + r + 18f, cx + r * 0.8f, cy + r + 18f, p)
        }
        AvatarDesign.PAWN -> {
            c.drawCircle(cx, cy - r * 0.45f, r * 0.38f, p)
            c.drawLine(cx - r * 0.55f, cy + r * 0.05f, cx + r * 0.55f, cy + r * 0.05f, p)
            val base = android.graphics.Path().apply {
                moveTo(cx - r * 0.35f, cy + r * 0.05f); lineTo(cx - r * 0.7f, cy + r)
                lineTo(cx + r * 0.7f, cy + r); lineTo(cx + r * 0.35f, cy + r * 0.05f); close()
            }
            c.drawPath(base, p)
        }
        AvatarDesign.SHIELD -> {
            val path = android.graphics.Path().apply {
                moveTo(cx, cy - r); lineTo(cx + r * 0.85f, cy - r * 0.55f)
                lineTo(cx + r * 0.85f, cy + r * 0.1f)
                quadTo(cx + r * 0.6f, cy + r * 0.75f, cx, cy + r + 10f)
                quadTo(cx - r * 0.6f, cy + r * 0.75f, cx - r * 0.85f, cy + r * 0.1f)
                lineTo(cx - r * 0.85f, cy - r * 0.55f); close()
            }
            c.drawPath(path, p); c.drawLine(cx, cy - r * 0.35f, cx, cy + r * 0.35f, p)
            c.drawLine(cx - r * 0.35f, cy, cx + r * 0.35f, cy, p)
        }
        AvatarDesign.CROWN -> {
            val path = android.graphics.Path().apply {
                moveTo(cx - r, cy + r * 0.6f); lineTo(cx - r, cy - r * 0.2f)
                lineTo(cx - r * 0.45f, cy + r * 0.2f); lineTo(cx, cy - r * 0.8f)
                lineTo(cx + r * 0.45f, cy + r * 0.2f); lineTo(cx + r, cy - r * 0.2f)
                lineTo(cx + r, cy + r * 0.6f); close()
            }
            c.drawPath(path, p); c.drawLine(cx - r, cy + r * 0.85f, cx + r, cy + r * 0.85f, p)
        }
        AvatarDesign.TOWER -> {
            c.drawRect(rr(cx - r * 0.65f, cy - r * 0.2f, r * 1.3f, r * 1.1f, 0f), p)
            c.drawRect(rr(cx - r * 0.85f, cy - r * 0.85f, r * 1.7f, r * 0.7f, 0f), p)
            c.drawLine(cx - r * 0.45f, cy - r * 0.85f, cx - r * 0.45f, cy - r * 1.1f, p)
            c.drawLine(cx, cy - r * 0.85f, cx, cy - r * 1.1f, p)
            c.drawLine(cx + r * 0.45f, cy - r * 0.85f, cx + r * 0.45f, cy - r * 1.1f, p)
            c.drawRect(rr(cx - r * 0.18f, cy + r * 0.25f, r * 0.36f, r * 0.65f, 6f), p)
        }
        AvatarDesign.STAR -> {
            val path = android.graphics.Path()
            for (i in 0 until 10) {
                val angle = Math.toRadians((i * 36 - 90).toDouble())
                val rad = if (i % 2 == 0) r else r * 0.45
                val x = cx + (rad.toDouble() * Math.cos(angle)).toFloat()
                val y = cy + (rad.toDouble() * Math.sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close(); c.drawPath(path, p)
        }
        AvatarDesign.DIAMOND -> {
            val path = android.graphics.Path().apply {
                moveTo(cx, cy - r); lineTo(cx + r * 0.75f, cy); lineTo(cx, cy + r)
                lineTo(cx - r * 0.75f, cy); close()
            }
            c.drawPath(path, p)
            c.drawLine(cx - r * 0.75f, cy, cx + r * 0.75f, cy, p)
            c.drawLine(cx, cy - r, cx - r * 0.2f, cy, p)
            c.drawLine(cx - r * 0.2f, cy, cx, cy + r, p)
        }
        AvatarDesign.BOLT -> {
            val path = android.graphics.Path().apply {
                moveTo(cx + r * 0.2f, cy - r); lineTo(cx - r * 0.45f, cy + r * 0.05f)
                lineTo(cx + r * 0.05f, cy + r * 0.05f); lineTo(cx - r * 0.2f, cy + r)
                lineTo(cx + r * 0.45f, cy - r * 0.05f); lineTo(cx - r * 0.05f, cy - r * 0.05f); close()
            }
            c.drawPath(path, p)
        }
        AvatarDesign.FLAME -> {
            val path = android.graphics.Path().apply {
                moveTo(cx, cy - r)
                cubicTo(cx + r * 0.8f, cy - r * 0.2f, cx + r * 0.9f, cy + r * 0.4f, cx, cy + r)
                cubicTo(cx - r * 0.9f, cy + r * 0.4f, cx - r * 0.8f, cy - r * 0.2f, cx, cy - r)
                close()
            }
            c.drawPath(path, p)
            val inner = android.graphics.Path().apply {
                moveTo(cx, cy - r * 0.1f)
                cubicTo(cx + r * 0.35f, cy + r * 0.2f, cx + r * 0.3f, cy + r * 0.6f, cx, cy + r * 0.75f)
                cubicTo(cx - r * 0.3f, cy + r * 0.6f, cx - r * 0.35f, cy + r * 0.2f, cx, cy - r * 0.1f)
                close()
            }
            c.drawPath(inner, p)
        }
        AvatarDesign.WAVE -> {
            for (i in -1..1) {
                val yy = cy + i * r * 0.45f
                val path = android.graphics.Path().apply {
                    moveTo(cx - r, yy)
                    cubicTo(cx - r * 0.3f, yy - r * 0.35f, cx + r * 0.3f, yy + r * 0.35f, cx + r, yy)
                }
                c.drawPath(path, p)
            }
        }
        AvatarDesign.MOUNTAIN -> {
            val path = android.graphics.Path().apply {
                moveTo(cx - r, cy + r * 0.7f); lineTo(cx - r * 0.2f, cy - r * 0.7f)
                lineTo(cx + r * 0.2f, cy - r * 0.1f); lineTo(cx + r * 0.45f, cy - r * 0.45f)
                lineTo(cx + r, cy + r * 0.7f); close()
            }
            c.drawPath(path, p)
            c.drawLine(cx - r * 1.1f, cy + r * 0.7f, cx + r * 1.1f, cy + r * 0.7f, p)
        }
        AvatarDesign.FALCON -> {
            val path = android.graphics.Path().apply {
                moveTo(cx - r, cy - r * 0.2f)
                quadTo(cx - r * 0.2f, cy - r * 0.9f, cx + r, cy - r * 0.6f)
                lineTo(cx + r * 0.45f, cy - r * 0.25f)
                lineTo(cx + r * 0.8f, cy + r * 0.1f)
                lineTo(cx + r * 0.2f, cy + r * 0.1f)
                lineTo(cx - r * 0.1f, cy + r)
                lineTo(cx - r * 0.2f, cy + r * 0.2f); close()
            }
            c.drawPath(path, p)
            c.drawCircle(cx + r * 0.45f, cy - r * 0.45f, 6f, pf)
        }
    }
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
            // Vista de perfil: foto izquierda (grande), nombre + bio a la derecha. Estilo simple/ligero.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Card2, RoundedCornerShape(10.dp))
                    .border(1.dp, Line, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Avatar grande (marco redondo, sin cambios)
                val bmp = remember(photoBase64) { decodePhoto(photoBase64) }
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10161D))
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
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Avatar",
                            tint = Green.copy(alpha = 0.75f),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                // Nombre y bio
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = localName.ifBlank { "Jugador" },
                        color = Text1,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (profileBio.isNotBlank()) profileBio else "Sin biografia",
                        color = if (profileBio.isNotBlank()) Color(0xFFB9C4D1) else Muted,
                        fontSize = 13.sp,
                        maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                }
            }
            
            // Rating ELO debajo del perfil
            Spacer(Modifier.height(8.dp))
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
                    ConsoleButton(
                        label = if (profileSetupRequired && photoBase64.isBlank()) "Agregar foto" else "Galería"
                    ) { picker.launch("image/*") }
                    ConsoleButton(label = "Cámara") {
                        val uri = newCameraUri()
                        if (uri != null) {
                            cameraUri = uri
                            takePhoto.launch(uri)
                        } else {
                            photoError = "No se pudo abrir la cámara"
                        }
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
        // Galería interna de avatares: imágenes de Desktop recortadas (sin fondo blanco), sin internet.
        Spacer(Modifier.height(6.dp))
        Text("AVATARES", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        val avatarContext = LocalContext.current
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BUILT_IN_AVATAR_IMAGES.forEach { resId ->
                val bmp = remember(resId) {
                    BitmapFactory.decodeResource(avatarContext.resources, resId)
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF101012))
                        .border(1.dp, Line2, CircleShape)
                        .clickable {
                            val b64 = if (bmp != null) encodeProfilePhoto(bmp) else ""
                            if (b64.isBlank()) {
                                photoError = "No se pudo crear el avatar"
                            } else {
                                onPhotoCropped(b64)
                                photoError = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Avatar",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    }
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
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2E4A3E),
                contentColor = Color(0xFFCFEBDD),
                disabledContainerColor = Color(0xFF1A211E),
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
                ConsoleOutlineButton("Cargar PGN", Modifier.weight(1f)) {
                    importPgn.launch(arrayOf("application/x-chess-pgn", "text/plain", "application/octet-stream"))
                }
                ConsoleOutlineButton("Guardar PGN", Modifier.weight(1f), enabled = visibleHistory.isNotEmpty()) {
                    pendingExportGames = visibleHistory
                    exportPgn.launch(if (isTournamentTab) "b-chess-torneos.pgn" else "chess-x-partidas.pgn")
                }
                ConsoleOutlineButton("Copiar PGN", Modifier.weight(1f), enabled = visibleHistory.isNotEmpty()) {
                    val pgn = GameHistoryStore.exportPgn(visibleHistory)
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(pgn))
                    pgnMessage = "PGN copiado al portapapeles (${visibleHistory.size} partidas)"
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

/** Botón principal estilo consola retro (sin neones ni brillos) */
@Composable
private fun ConsoleButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) Color(0xFF2A342F) else Color(0xFF252E39),
            contentColor = if (enabled) Color(0xFFB8D0C2) else Muted
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Botón secundario estilo consola retro */
@Composable
private fun ConsoleTextButton(
    label: String,
    color: Color = Gold,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (enabled) color else Muted
        ),
        modifier = Modifier
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Botón tipo consola con borde: rectangular, sólido, sin brillos. */
@Composable
private fun ConsoleOutlineButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = Text1,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .background(Color(0xFF10151B), RoundedCornerShape(6.dp))
            .border(
                1.dp,
                if (enabled) Color(0xFF2F3947) else Color(0xFF232B35),
                RoundedCornerShape(6.dp)
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) accent else Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun HistoryTab(label: String, selected: Boolean, modifier: Modifier = Modifier, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(
                if (selected) (if (accent) Color(0xFF3A2F12) else Color(0xFF1E2A36)) else Color(0xFF10151B),
                RoundedCornerShape(6.dp)
            )
            .border(
                1.dp,
                if (selected) (if (accent) Gold else Color(0xFF3A4A5E)) else Color(0xFF232B35),
                RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 8.dp),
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
            .background(Color(0xFF10151B), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF28313D), RoundedCornerShape(6.dp))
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
            .background(Color(0xFF10151B), RoundedCornerShape(5.dp))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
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
            .background(Color(0xFF12171E), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF28313D), RoundedCornerShape(6.dp))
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
                        scoreText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Text1,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(Color(0xFF0B0F14), RoundedCornerShape(4.dp))
                            .border(1.dp, Color(0xFF2A3440), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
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
            .background(Color(0xFF0B0F14), RoundedCornerShape(3.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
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
            // Silueta profesional de persona (sin letra)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2A3A2A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Avatar por defecto",
                    tint = Green.copy(alpha = 0.75f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
