package com.bchess.android.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.RatingInfo
import com.bchess.android.data.rating.entity.ProfileEntity

private val RatingGold = Color(0xFFC9B15A)
private val RatingGreen = Color(0xFF3DDC97)
private val RatingAmber = Color(0xFFE3B341)
private val RatingMuted = Color(0xFF8B96A5)

internal enum class RatingStatus { uncalibrated, provisional, official, stable, elite }

private const val RATING_SCALE_MIN = 400
private const val RATING_SCALE_MAX = 3500

/** Rating del jugador a partir de ProfileEntity (Room). */
@Composable
fun RatingFromProfile(
    profile: ProfileEntity?,
    showSlider: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (profile == null) {
        RatingFromProfileNull(showSlider, modifier)
        return
    }

    val rating = profile.currentElo
    val sigma = profile.currentSigma
    val status = try { RatingStatus.valueOf(profile.status.lowercase()) } catch (_: Exception) { RatingStatus.provisional }
    val globalScore = profile.globalScore
    val ceiling = RATING_SCALE_MAX

    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(rating.toString(), color = RatingGold, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(8.dp))
            Text(levelTitle(rating), color = Color(0xFFB9C4D1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val label = when (status) {
                RatingStatus.uncalibrated -> "Sin calibrar"
                RatingStatus.provisional -> "Provisional"
                RatingStatus.official -> "Oficial"
                RatingStatus.stable -> "Estable"
                RatingStatus.elite -> "Elite"
            }
            Text(label, color = if (status == RatingStatus.provisional || status == RatingStatus.uncalibrated) RatingAmber else RatingGreen,
                fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("σ: ${sigma.toInt()}", color = RatingMuted, fontSize = 10.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Puntaje Global: ${globalScore.toInt()}", color = RatingAmber, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Text("Techo: $ceiling", color = RatingMuted,
                fontSize = 10.sp,
                fontStyle = if (rating >= ceiling - 200) FontStyle.Italic else FontStyle.Normal)
        }

        if (showSlider) RatingSlider(rating = rating, rd = sigma.toInt(), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun RatingFromProfileNull(showSlider: Boolean, modifier: Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("—", color = RatingMuted, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        Text("Sin rating", color = RatingMuted, fontSize = 12.sp, fontStyle = FontStyle.Italic)
        Text("Juega tu primera partida", color = RatingMuted, fontSize = 10.sp)
        if (showSlider) RatingSlider(1500, 400, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RatingSlider(rating: Int, rd: Int, modifier: Modifier) {
    val span = (RATING_SCALE_MAX - RATING_SCALE_MIN).toFloat()
    val pos = ((rating - RATING_SCALE_MIN) / span).coerceIn(0f, 1f)
    val rdFrac = (rd / span).coerceIn(0f, 0.25f)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val trackY = size.height * 0.5f
            val trackH = 6.dp.toPx()
            val left = 4.dp.toPx()
            val right = size.width - 4.dp.toPx()
            val trackW = right - left
            drawRoundRect(Color(0xFF202833), Offset(left, trackY - trackH / 2f), Size(trackW, trackH), androidx.compose.ui.geometry.CornerRadius(trackH / 2f))
            val bandCenter = left + trackW * pos
            val bandHalf = trackW * rdFrac
            drawRoundRect(RatingGold.copy(alpha = 0.18f), Offset((bandCenter - bandHalf).coerceAtLeast(left), trackY - trackH / 2f),
                Size((bandHalf * 2f).coerceAtMost(right - left).coerceAtLeast(0f), trackH), androidx.compose.ui.geometry.CornerRadius(trackH / 2f))
            drawCircle(RatingGold, 7.dp.toPx(), Offset(bandCenter, trackY))
            drawCircle(Color(0xFF141A22), 3.5.dp.toPx(), Offset(bandCenter, trackY), style = Stroke(2.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(RATING_SCALE_MIN, 800, 1200, 1500, 2000, RATING_SCALE_MAX).forEach {
                Text(it.toString(), color = RatingMuted, fontSize = 8.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private fun levelTitle(rating: Int): String = when {
    rating >= 2500 -> "Elite"
    rating >= 2000 -> "Maestro"
    rating >= 1500 -> "Avanzado"
    rating >= 1200 -> "Intermedio"
    rating >= 800 -> "Principiante"
    else -> "Novato"
}

internal fun statusText(status: RatingStatus): String = when (status) {
    RatingStatus.uncalibrated -> "Sin calibrar"
    RatingStatus.provisional -> "Provisional"
    RatingStatus.official -> "Oficial"
    RatingStatus.stable -> "Estable"
    RatingStatus.elite -> "Elite"
}

internal fun ratingHint(info: ProfileEntity?): String =
    if (info == null) "Juega tu primera partida para obtener tu rating." else "Rating ${info.currentElo} · σ ${info.currentSigma.toInt()}"

/** Versión compacta usada por LobbyScreen (rating calculado al vuelo). */
@Composable
internal fun RatingCompact(info: RatingInfo, modifier: Modifier = Modifier, showSlider: Boolean = true) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(info.displayRating.toString(), color = RatingGold, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(levelTitle(info.rating), color = Color(0xFFB9C4D1), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    if (info.isProvisional) "(provisional ±${info.rd})" else "(estable ±${info.rd})",
                    color = if (info.isProvisional) RatingAmber else RatingGreen, fontSize = 10.sp, maxLines = 1
                )
            }
            Text("${info.games} partidas", color = RatingMuted, fontSize = 10.sp, maxLines = 1)
        }
        if (showSlider) RatingSlider(info.rating, info.rd, Modifier.fillMaxWidth())
    }
}
