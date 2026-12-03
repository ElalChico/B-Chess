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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.Glicko2
import com.bchess.android.data.RatingInfo

private val RatingCardBg = Color(0xFF141A22)
private val RatingLine = Color(0xFF252E39)
private val RatingGold = Color(0xFFC9B15A)
private val RatingGreen = Color(0xFF3DDC97)
private val RatingAmber = Color(0xFFE3B341)
private val RatingMuted = Color(0xFF8B96A5)

/** Escala visual del slider: de 600 a 2400 ELO (como el rango de B-Chess Desktop). */
private const val RATING_SCALE_MIN = 600
private const val RATING_SCALE_MAX = 2400

/**
 * Panel de rating del jugador en el Perfil, con la misma matemática Glicko-2
 * que B-Chess Desktop (js/rating/rating-engine.js) y una barra tipo slider que
 * sitúa el rating en la escala.
 */
@Composable
internal fun ProfileRatingPanel(info: RatingInfo, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(RatingCardBg, RoundedCornerShape(14.dp))
            .border(1.dp, RatingLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cabecera: valor grande + estado provisional/estable
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "RATING Glicko-2",
                    color = RatingMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        info.displayRating.toString(),
                        color = RatingGold,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.padding(bottom = 3.dp)) {
                        Text(
                            ratingTitle(info.rating),
                            color = Color(0xFFB9C4D1),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (info.isProvisional) "(provisional ±${info.rd})" else "(estable ±${info.rd})",
                            color = if (info.isProvisional) RatingAmber else RatingGreen,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            if (info.games > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${info.games}", color = Color(0xFFEEF1F5), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("partidas", color = RatingMuted, fontSize = 10.sp)
                }
            }
        }

        // Barra tipo slider con la posición del rating y su margen de incertidumbre
        RatingSlider(
            rating = info.rating,
            rd = info.rd,
            modifier = Modifier.fillMaxWidth()
        )

        // Desglose de resultados
        if (info.games > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                RatingMiniStat("Ganadas", info.wins, RatingGreen, Modifier.weight(1f))
                RatingMiniStat("Empates", info.draws, RatingGold, Modifier.weight(1f))
                RatingMiniStat("Perdidas", info.losses, Color(0xFFFF6B6B), Modifier.weight(1f))
                RatingMiniStat("Posición", info.rating, Color(0xFF58A6FF), Modifier.weight(1f))
            }
            Text(
                "El rating se calcula con el mismo motor Glicko-2 que B-Chess Desktop. " +
                    "Empieza en ${Glicko2.DEFAULT_RATING.toInt()} y se estabiliza con las partidas jugadas.",
                color = RatingMuted,
                fontSize = 10.sp
            )
        } else {
            Text(
                "Aún no tienes rating: juega tu primera partida y se calculará automáticamente.",
                color = RatingMuted,
                fontSize = 11.sp
            )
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val trackY = size.height * 0.55f
            val trackH = 7.dp.toPx()
            val left = 4.dp.toPx()
            val right = size.width - 4.dp.toPx()
            val trackW = right - left

            // Pista
            drawRoundRect(
                color = Color(0xFF202833),
                topLeft = Offset(left, trackY - trackH / 2f),
                size = androidx.compose.ui.geometry.Size(trackW, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Zona de la banda de incertidumbre (RD)
            val bandCenter = left + trackW * pos
            val bandHalf = trackW * rdFrac
            drawRoundRect(
                color = RatingGold.copy(alpha = 0.18f),
                topLeft = Offset((bandCenter - bandHalf).coerceAtLeast(left), trackY - trackH / 2f),
                size = androidx.compose.ui.geometry.Size(
                    (bandHalf * 2f).coerceAtMost(right - left).coerceAtLeast(0f),
                    trackH
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Tramo recorrido hasta la marca
            drawRoundRect(
                color = RatingGold.copy(alpha = 0.55f),
                topLeft = Offset(left, trackY - trackH / 2f),
                size = androidx.compose.ui.geometry.Size((bandCenter - left).coerceAtLeast(0f), trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
            )

            // Marca del jugador
            drawCircle(color = RatingGold, radius = 8.dp.toPx(), center = Offset(bandCenter, trackY))
            drawCircle(
                color = Color(0xFF141A22),
                radius = 4.dp.toPx(),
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
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun RatingMiniStat(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFF1A212B), RoundedCornerShape(9.dp))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Text(value.toString(), color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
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
