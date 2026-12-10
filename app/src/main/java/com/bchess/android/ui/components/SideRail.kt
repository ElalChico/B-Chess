package com.bchess.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Rail lateral estilo B-Chess Desktop (.side-rail): 60dp fijo a la izquierda,
 * botones de 46dp, activo en verde (#00ca02, --ok de Desktop) y punto verde
 * en "Partida" cuando hay una partida en curso fuera de esta pantalla.
 * En Desktop se oculta solo en pantalla completa + tablero completo (que
 * Android ya reproduce con el layout de relojes a la izquierda) y en
 * pantallas estrechas (<=760px en partida).
 */
data class RailItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val live: Boolean = false,
    val spacerBefore: Boolean = false,
    val onClick: () -> Unit
)

private val RailBg = Color(0xFF0D0F12)
private val RailLine = Color(0xFF23282F)
private val RailMuted = Color(0xFF8B96A5)
private val RailOk = Color(0xFF00CA02)

@Composable
fun SideRail(items: List<RailItem>, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(60.dp)
                .fillMaxHeight()
                .background(RailBg)
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                if (item.spacerBefore) Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (item.active) RailOk.copy(alpha = 0.14f) else Color.Transparent)
                        .border(
                            1.dp,
                            if (item.active) RailOk else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(onClick = item.onClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (item.active) RailOk else RailMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    if (item.live) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(RailOk)
                                .border(1.dp, RailBg, CircleShape)
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(RailLine)
        )
    }
}
