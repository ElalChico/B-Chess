package com.bchess.android.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.Glicko2
import com.bchess.android.data.RatingInfo

private val RatingGold = Color(0xFFC9B15A)
private val RatingGreen = Color(0xFF3DDC97)
private val RatingAmber = Color(0xFFE3B341)
private val RatingMuted = Color(0xFF8B96A5)

/** Escala visual del slider: de 600 a 2400 ELO. */
private const val RATING_SCALE_MIN = 600
private const val RATING_SCALE_MAX = 2400

/**
 * Rating del jugador en formato compacto (el mismo que en B-Chess Desktop):
 * valor grande, nivel, estado provisional/estable y una barra tipo slider que
 * sitúa el rating en la escala.
 *
 * Se usa tanto en la cabecera del Perfil como en la pestaña Historial, sin
 * tapar ni desplazar el resto de la información.
 */
@Composable
internal fun RatingCompact(info: RatingInfo, modifier: Modifier = Modifier, showSlider: Boolean = true) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                info.displayRating.toString(),
                color = RatingGold,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ratingTitle(info.rating),
                    color = Color(0xFFB9C4D1),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    if (info.isProvisional) "(provisional ±${info.rd})" else "(estable ±${info.rd})",
                    color = if (info.isProvisional) RatingAmber else RatingGreen,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Text(
                "${info.games} partidas",
                color = RatingMuted,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
        if (showSlider) {
            RatingSlider(rating = info.rating, rd = info.rd, modifier = Modifier.fillMaxWidth())
        }
        if (info.games > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                RatingMiniStat("Ganadas", info.wins, RatingGreen, Modifier.weight(1f))
                RatingMiniStat("Empates", info.draws, RatingGold, Modifier.weight(1f))
                RatingMiniStat("Perdidas", info.losses, Color(0xFFFF6B6B), Modifier.weight(1f))
            }
        }
    }
}

/**
 * Barra tipo slider: muestra la escala 600-2400 con la marca del rating y la
 * banda de incertidumbre (±RD) centrada en esa marca.
 */
@Composable
private fun RatingSlider(rating: Int, rd: Int, modifier: Modifier = Modifier) {
    val span = (RATING_SCALE_MAX - RATING_SCALE_MIN).toFloat()
    val pos = ((rating - RATING_SCALE_MIN) / span).coerceIn(0f, 1f)
    val rdFrac = (rd / span).coerceIn(0f, 0.25f)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val trackY = size.height * 0.5f
            val trackH = 6.dp.toPx()
            val left = 4.dp.toPx()
            val right = size.width - 4.dp.toPx()
            val trackW = right - left

            // Pista
            drawRoundRect(
                color = Color(0xFF202833),
                topLeft = Offset(left, trackY - trackH / 2f),
                size = Size(trackW, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Zona de la banda de incertidumbre (RD)
            val bandCenter = left + trackW * pos
            val bandHalf = trackW * rdFrac
            drawRoundRect(
                color = RatingGold.copy(alpha = 0.18f),
                topLeft = Offset((bandCenter - bandHalf).coerceAtLeast(left), trackY - trackH / 2f),
                size = Size(
                    (bandHalf * 2f).coerceAtMost(right - left).coerceAtLeast(0f),
                    trackH
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Tramo recorrido hasta la marca
            drawRoundRect(
                color = RatingGold.copy(alpha = 0.55f),
                topLeft = Offset(left, trackY - trackH / 2f),
                size = Size((bandCenter - left).coerceAtLeast(0f), trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Marca del jugador
            drawCircle(color = RatingGold, radius = 7.dp.toPx(), center = Offset(bandCenter, trackY))
            drawCircle(
                color = Color(0xFF141A22),
                radius = 3.5.dp.toPx(),
                center = Offset(bandCenter, trackY),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // Escala
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(RATING_SCALE_MIN, 1200, 1500, 1800, RATING_SCALE_MAX).forEach { tick ->
                Text(
                    tick.toString(),
                    color = RatingMuted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun RatingMiniStat(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color(0xFF1A212B), RoundedCornerShape(8.dp))
            .padding(vertical = 4.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text("$value", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(3.dp))
        Text(label, color = RatingMuted, fontSize = 9.sp, maxLines = 1)
    }
}

/** Convierte el rating en una etiqueta de nivel legible (tipo "Maestro"). */
internal fun ratingTitle(rating: Int): String = when {
    rating >= 2200 -> "Gran maestro"
    rating >= 2000 -> "Maestro"
    rating >= 1800 -> "Maestro nacional"
    rating >= 1600 -> "Maestro FIDE"
    rating >= 1400 -> "Experto"
    rating >= 1200 -> "Avanzado"
    rating >= 1000 -> "Intermedio"
    rating >= 800 -> "Principiante"
    else -> "Novato"
}

/** Texto explicativo del rating (se usa en el Historial). */
internal fun ratingHint(info: RatingInfo): String =
    if (info.games == 0) {
        "Juega tu primera partida para obtener tu rating Glicko-2 (empieza en ${Glicko2.DEFAULT_RATING.toInt()})."
    } else {
        "Rating Glicko-2 · ${info.wins}V ${info.draws}E ${info.losses}D en ${info.games} partidas"
    }
