package com.bchess.android.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.FlowLink
import com.bchess.android.data.FlowNode
import com.bchess.android.data.OpeningNode
import com.bchess.android.data.StatsColorForm
import com.bchess.android.data.StatsColors
import com.bchess.android.data.StatsFlow
import com.bchess.android.data.StatsOpenings
import com.bchess.android.data.StatsProgress
import com.bchess.android.data.StatsSummary
import kotlin.math.max
import kotlin.math.min

/**
 * Gráficos de estadísticas: replican los de B-Chess Desktop (ECharts) pero
 * dibujados con Compose Canvas, sin JavaScript ni librerías externas.
 *
 * En el Desktop los 5 cuadros van en un grid de 2 columnas; aquí van en
 * cascada (uno encima del otro) porque el ancho del móvil no da para dos.
 */
private val ChartText = Color(0xFFEEF1F5)
private val ChartMuted = Color(0xFF8B96A5)
private val ChartGold = Color(0xFFC9B15A)
private val ChartGreen = Color(0xFF3DDC97)
private val ChartCard = Color(0xFF171D25)
private val ChartLine = Color(0xFF252E39)
private val ChartLoss = Color(0xFFFF6B6B)

private fun hexColor(hex: String): Color = Color(AndroidColor.parseColor(hex))

// ===========================================================================
// 1. RESUMEN GENERAL: donut (igual que optionSummary del Desktop)
// ===========================================================================
@Composable
internal fun StatsSummaryView(summary: StatsSummary) {
    val total = summary.total
    val segments = listOf(
        Triple("Ganadas", summary.wins, hexColor(StatsColors.WIN)),
        Triple("Perdidas", summary.losses, hexColor(StatsColors.LOSS)),
        Triple("Empates", summary.draws, hexColor(StatsColors.DRAW))
    ).filter { it.second > 0 }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(210.dp)) {
                val stroke = 26.dp.toPx()
                val maxDiameter = min(size.width - 24.dp.toPx(), size.height) - stroke
                if (maxDiameter <= 0f || total <= 0) return@Canvas
                val topLeft = Offset((size.width - maxDiameter) / 2f, (size.height - maxDiameter) / 2f)
                val arcSize = Size(maxDiameter, maxDiameter)
                var start = -90f
                segments.forEach { (_, value, color) ->
                    val sweep = 360f * value / total
                    // Separación entre arcos (como el borde de ECharts)
                    val gap = min(4f, sweep * 0.25f)
                    drawArc(
                        color = color,
                        startAngle = start + gap / 2f,
                        sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    total.toString(),
                    color = ChartText,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "partidas\n${summary.winRate}% victorias",
                    color = ChartMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        // Leyenda con el valor de cada segmento
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEach { (name, value, color) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(10.dp).background(color, CircleShape))
                    Text(name, color = ChartText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("$value", color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Chips de categoría (Blancas / Negras / vs IA / En línea)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryChip("Blancas", summary.whites, hexColor(StatsColors.WHITE), Modifier.weight(1f))
            SummaryChip("Negras", summary.blacks, hexColor(StatsColors.BLACK), Modifier.weight(1f))
            SummaryChip("vs IA", summary.aiGames, hexColor(StatsColors.AI), Modifier.weight(1f))
            SummaryChip("En línea", summary.onlineGames, hexColor(StatsColors.ONLINE), Modifier.weight(1f))
        }

        // Pills de datos
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            StatPill("Partidas", total.toString(), ChartText, Modifier.weight(1f))
            StatPill("Ganadas", summary.wins.toString(), ChartGreen, Modifier.weight(1f))
            StatPill("Empates", summary.draws.toString(), ChartGold, Modifier.weight(1f))
            StatPill("Perdidas", summary.losses.toString(), ChartLoss, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            StatPill("Mejor racha", summary.bestStreakDisplay(), ChartGold, Modifier.weight(1f))
            StatPill("Racha actual", summary.streakDisplay(), hexColor(StatsColors.WHITE), Modifier.weight(1f))
            StatPill("Mov. totales", summary.totalMoves.toString(), hexColor(StatsColors.ONLINE), Modifier.weight(1f))
            StatPill("Media/partida", summary.avgMovesPerGame.toString(), hexColor(StatsColors.AI), Modifier.weight(1f))
        }
    }
}

/**
 * Tabla resumen inicial del panel de análisis (replica stats-summary-table
 * del Desktop: % victorias, vs IA, en línea, rachas y movimientos).
 */
@Composable
internal fun StatsSummaryTable(summary: StatsSummary) {
    val rows = listOf(
        "% Victoria" to "${summary.winRate}%",
        "vs IA" to "${summary.aiGames} partidas",
        "En línea" to "${summary.onlineGames} partidas",
        "Mejor racha" to summary.bestStreakDisplay(),
        "Racha actual" to summary.streakDisplay(),
        "Movimientos totales" to summary.totalMoves.toString(),
        "Media por partida" to summary.avgMovesPerGame.toString()
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChartCard, RoundedCornerShape(12.dp))
            .border(1.dp, ChartLine, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, color = ChartMuted, fontSize = 12.sp)
                Text(value, color = ChartText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ===========================================================================
// 2. FLUJO DE PARTIDAS: Sankey (color -> resultado -> motivo)
// ===========================================================================
private data class SankeyColumn(val nodes: List<SankeyBox>)

private data class SankeyBox(
    val name: String,
    val color: Color,
    var value: Int,
    var y: Float = 0f,
    var height: Float = 0f,
    var used: Float = 0f
)

@Composable
internal fun StatsFlowView(flow: StatsFlow) {
    val links = flow.links.filter { it.value > 0 }
    if (links.isEmpty()) {
        Text("Sin datos de flujo", color = ChartMuted, fontSize = 13.sp)
        return
    }

    // Nodos del diagrama: color -> resultado -> motivo (+ primera jugada)
    val nodeMap = LinkedHashMap<String, SankeyBox>()
    fun node(name: String): SankeyBox = nodeMap.getOrPut(name) {
        val color = flow.nodes.firstOrNull { it.name == name }?.color
        SankeyBox(name, hexColor(color ?: StatsColors.OTHER), 0)
    }
    flow.nodes.forEach { nodeMap.getOrPut(it.name) { SankeyBox(it.name, hexColor(it.color), 0) } }
    links.forEach {
        node(it.source)
        node(it.target)
    }

    val firstMoves = links.map { it.source }.filter { it !in setOf("Blancas", "Negras") }.distinct()
    val colors = links.map { it.source }.filter { it in setOf("Blancas", "Negras") }.distinct()
    val results = links.map { it.target }.filter { it in setOf("Ganadas", "Perdidas", "Empates") }.distinct()
    val reasons = links.map { it.target }.filter { it !in setOf("Blancas", "Negras", "Ganadas", "Perdidas", "Empates") }.distinct()

    val columns = mutableListOf<List<SankeyBox>>()
    if (firstMoves.isNotEmpty()) columns.add(firstMoves.map { node(it) })
    columns.add(colors.map { node(it) })
    columns.add(results.map { node(it) })
    if (reasons.isNotEmpty()) columns.add(reasons.map { node(it) })

    // Valor de cada nodo = suma de los enlaces que lo tocan
    links.forEach { link ->
        val src = nodeMap[link.source]
        val dst = nodeMap[link.target]
        if (src != null) src.value += link.value
        if (dst != null) dst.value += link.value
    }

    // Dibujo: ancho fijo (scroll horizontal) para que el Sankey respire
    val canvasWidth = 560.dp
    val canvasHeight = 320.dp
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.width(canvasWidth).height(canvasHeight)) {
            val nodeWidth = 12.dp.toPx()
            val labelGap = 16.dp.toPx()
            // Margenes para que las etiquetas de la 1ª y la última columna no se corten
            val topPad = 24.dp.toPx()
            val sidePad = 34.dp.toPx()
            val bottomPad = 20.dp.toPx()
            val usableW = (size.width - sidePad * 2 - columns.size * nodeWidth)
                .coerceAtLeast(1f)
            val colGap = usableW / (columns.size - 1).coerceAtLeast(1)

            fun colX(colIndex: Int): Float = sidePad + colIndex * (colGap + nodeWidth)

            // 1) Colocar los nodos y calcular el alto de cada uno
            columns.forEachIndexed { colIndex, boxes ->
                val columnValue = boxes.sumOf { it.value }.coerceAtLeast(1)
                val gaps = labelGap * (boxes.size - 1).coerceAtLeast(0)
                val usable = size.height - topPad - bottomPad - gaps
                var y = topPad
                boxes.forEach { box ->
                    val h = (usable * box.value / columnValue).coerceAtLeast(6f)
                    box.y = y
                    box.height = h
                    box.used = 0f
                    y += h + labelGap
                }
            }

            // 2) Cintas (links) de un nodo a otro
            links.forEach { link ->
                val src = nodeMap[link.source] ?: return@forEach
                val dst = nodeMap[link.target] ?: return@forEach
                val srcCol = columns.indexOfFirst { col -> col.any { it.name == src.name } }
                val dstCol = columns.indexOfFirst { col -> col.any { it.name == dst.name } }
                if (srcCol < 0 || dstCol < 0 || srcCol >= dstCol) return@forEach

                val srcTotal = columns[srcCol].sumOf { it.value }.coerceAtLeast(1)
                val dstTotal = columns[dstCol].sumOf { it.value }.coerceAtLeast(1)
                val srcH = (src.height * link.value / srcTotal).coerceAtLeast(1.5f)
                val dstH = (dst.height * link.value / dstTotal).coerceAtLeast(1.5f)

                val x0 = colX(srcCol) + nodeWidth
                val x1 = colX(dstCol)
                val y0 = src.y + src.used
                val y1 = dst.y + dst.used
                src.used += srcH
                dst.used += dstH

                val path = Path().apply {
                    moveTo(x0, y0)
                    cubicTo(x0 + (x1 - x0) / 2f, y0, x0 + (x1 - x0) / 2f, y1, x1, y1)
                    lineTo(x1, y1 + dstH)
                    cubicTo(x0 + (x1 - x0) / 2f, y1 + dstH, x0 + (x1 - x0) / 2f, y0 + srcH, x0, y0 + srcH)
                    close()
                }
                drawPath(path, color = src.color.copy(alpha = 0.42f))
            }

            // 3) Nodos + etiquetas
            columns.forEachIndexed { colIndex, boxes ->
                boxes.forEach { box ->
                    val x = colX(colIndex)
                    drawRoundRect(
                        color = box.color,
                        topLeft = Offset(x, box.y),
                        size = Size(nodeWidth, box.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    )
                    // Etiqueta del nodo (encima) y valor (debajo)
                    drawIntoCanvas { canvas ->
                        val paint = android.graphics.Paint().apply {
                            color = ChartText.toArgb()
                            textSize = 10.dp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                            isFakeBoldText = true
                        }
                        val valuePaint = android.graphics.Paint().apply {
                            color = ChartMuted.toArgb()
                            textSize = 9.dp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                        canvas.nativeCanvas.drawText(
                            box.name,
                            x + nodeWidth / 2f,
                            (box.y - 4.dp.toPx()).coerceAtLeast(10.dp.toPx()),
                            paint
                        )
                        canvas.nativeCanvas.drawText(
                            box.value.toString(),
                            x + nodeWidth / 2f,
                            box.y + box.height + 11.dp.toPx(),
                            valuePaint
                        )
                    }
                }
            }
        }
    }
}

// ===========================================================================
// 3. APERTURAS: árbol (w1 -> b1 -> w2 -> b2) con color heat
// ===========================================================================
private class TreeItem(val node: OpeningNode, val depth: Int, val parent: TreeItem?)

@Composable
internal fun StatsOpeningsView(openings: StatsOpenings) {
    if (openings.roots.isEmpty()) {
        Text(
            "Sin aperturas registradas (necesitas partidas con al menos 2 jugadas)",
            color = ChartMuted,
            fontSize = 13.sp
        )
        return
    }

    val items = mutableListOf<TreeItem>()
    fun walk(nodes: List<OpeningNode>, depth: Int, parent: TreeItem?) {
        nodes.forEach { n ->
            val item = TreeItem(n, depth, parent)
            items.add(item)
            walk(n.children, depth + 1, item)
        }
    }
    // Solo los 6 primeros movimientos (los más usados) para que quepa en pantalla
    walk(openings.roots.sortedByDescending { it.value }.take(6), 0, null)

    val levels = items.groupBy { it.depth }.toSortedMap()
    val levelHeight = 58.dp
    val canvasHeight = levelHeight * levels.size + 16.dp

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Leyenda del mapa de calor (azul = poco usada, rojo = la más usada)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("#58a6ff" to "poco", "#eac54f" to "media", "#f85149" to "mucho").forEach { (hex, label) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(10.dp).background(hexColor(hex), RoundedCornerShape(2.dp)))
                    Text(label, color = ChartMuted, fontSize = 10.sp)
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(canvasHeight)) {
            val radius = 7.dp.toPx()
            val levelYs = levels.keys.associateWith { depth ->
                14.dp.toPx() + depth * levelHeight.toPx()
            }
            val positions = HashMap<TreeItem, Pair<Float, Float>>()
            // Ancho disponible por nodo en cada nivel (para recortar etiquetas)
            val slotWidths = HashMap<Int, Float>()
            levels.forEach { (depth, levelItems) ->
                val slot = size.width / levelItems.size.coerceAtLeast(1)
                slotWidths[depth] = slot
                levelItems.forEachIndexed { i, item ->
                    val x = slot * i + slot / 2f
                    val y = levelYs[depth] ?: 0f
                    positions[item] = x to y
                }
            }

            // Enlaces padre -> hijo
            items.forEach { item ->
                val parent = item.parent ?: return@forEach
                val from = positions[parent] ?: return@forEach
                val to = positions[item] ?: return@forEach
                val path = Path().apply {
                    moveTo(from.first, from.second + radius)
                    cubicTo(
                        from.first, from.second + (to.second - from.second) / 2f,
                        to.first, from.second + (to.second - from.second) / 2f,
                        to.first, to.second - radius
                    )
                }
                drawPath(path, color = hexColor(item.node.color).copy(alpha = 0.55f), style = Stroke(width = 2.dp.toPx()))
            }

            // Nodos
            items.forEach { item ->
                val pos = positions[item] ?: return@forEach
                drawCircle(color = hexColor(item.node.color), radius = radius, center = Offset(pos.first, pos.second))
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        color = ChartText.toArgb()
                        textSize = 10.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                    }
                    val valuePaint = android.graphics.Paint().apply {
                        color = ChartMuted.toArgb()
                        textSize = 9.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                    // Recorte según el hueco disponible en su nivel
                    val slot = slotWidths[item.depth] ?: size.width
                    val maxChars = max(3, (slot / (5.6.dp.toPx())).toInt())
                    val name = if (item.node.name.length > maxChars) item.node.name.take(maxChars - 1) + "…" else item.node.name
                    canvas.nativeCanvas.drawText(name, pos.first, pos.second + radius + 13.dp.toPx(), paint)
                    canvas.nativeCanvas.drawText(
                        item.node.value.toString(),
                        pos.first,
                        pos.second + radius + 25.dp.toPx(),
                        valuePaint
                    )
                }
            }
        }
    }
}

// ===========================================================================
// 4. PROGRESO: % de victorias acumulado (3 series)
// ===========================================================================
@Composable
internal fun StatsProgressView(progress: StatsProgress) {
    if (progress.points.isEmpty()) {
        Text("Sin datos de progreso", color = ChartMuted, fontSize = 13.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem("Todas", StatsColors.WHITE)
            LegendItem("vs IA", StatsColors.AI)
            LegendItem("En línea", StatsColors.ONLINE)
        }
        Canvas(
            modifier = Modifier.fillMaxWidth().height(200.dp).background(ChartCard, RoundedCornerShape(8.dp)).padding(8.dp)
        ) {
            val width = size.width
            val height = size.height
            val padding = 32f
            val plotW = width - padding * 2
            val plotH = height - padding * 2
            val n = progress.points.size
            if (n < 2) return@Canvas

            drawLine(ChartLine, Offset(padding, padding), Offset(padding, padding + plotH), strokeWidth = 1f)
            drawLine(ChartLine, Offset(padding, padding + plotH), Offset(padding + plotW, padding + plotH), strokeWidth = 1f)
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    color = ChartMuted.toArgb()
                    textSize = 10.dp.toPx()
                }
                canvas.nativeCanvas.drawText("0%", 2f, padding + plotH + 8f, paint)
                canvas.nativeCanvas.drawText("50%", 2f, padding + plotH / 2 + 4f, paint)
                canvas.nativeCanvas.drawText("100%", 2f, padding + 4f, paint)
            }

            // Las series conservan los null (partidas que no pertenecen a esa
            // categoría) para no desalinear el eje X: se dibujan por tramos.
            val series = listOf(
                progress.points.map { it.totalWinRate },
                progress.points.map { it.aiWinRate },
                progress.points.map { it.onlineWinRate }
            )
            val colors = listOf(
                hexColor(StatsColors.WHITE),
                hexColor(StatsColors.AI),
                hexColor(StatsColors.ONLINE)
            )

            series.forEachIndexed { si, pts ->
                // Un tramo continuo por cada racha de valores no nulos
                var segment = Path()
                var hasSegment = false
                pts.forEachIndexed { i, y ->
                    if (y == null) {
                        if (hasSegment) drawPath(segment, color = colors[si], style = Stroke(width = 3f))
                        segment = Path()
                        hasSegment = false
                        return@forEachIndexed
                    }
                    val x = padding + (i.toFloat() / (n - 1)) * plotW
                    val py = padding + plotH - (y.toFloat() / 100f) * plotH
                    if (!hasSegment) {
                        segment.moveTo(x, py)
                        hasSegment = true
                    } else {
                        segment.lineTo(x, py)
                    }
                }
                if (hasSegment) drawPath(segment, color = colors[si], style = Stroke(width = 3f))
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, colorHex: String) {
    Row(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(12.dp).background(hexColor(colorHex), RoundedCornerShape(2.dp)))
        Text(label, color = ChartText, fontSize = 11.sp)
    }
}

// ===========================================================================
// 5. RESULTADOS POR COLOR: 6 series acumuladas (4 sólidas + 2 discontinuas)
// ===========================================================================
@Composable
internal fun StatsColorFormView(colorForm: StatsColorForm) {
    if (colorForm.series.isEmpty()) {
        Text("Sin datos", color = ChartMuted, fontSize = 13.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            colorForm.series.forEach { s ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(12.dp).background(hexColor(s.color), RoundedCornerShape(2.dp)))
                    Text(s.name, color = ChartText, fontSize = 10.sp)
                }
            }
        }
        Canvas(
            modifier = Modifier.fillMaxWidth().height(220.dp).background(ChartCard, RoundedCornerShape(8.dp)).padding(8.dp)
        ) {
            val width = size.width
            val height = size.height
            val padding = 32f
            val plotW = width - padding * 2
            val plotH = height - padding * 2
            val n = colorForm.series.maxOf { it.data.size }
            if (n < 2) return@Canvas

            val maxVal = colorForm.series.flatMap { it.data }.maxOrNull() ?: 1

            drawLine(ChartLine, Offset(padding, padding), Offset(padding, padding + plotH), strokeWidth = 1f)
            drawLine(ChartLine, Offset(padding, padding + plotH), Offset(padding + plotW, padding + plotH), strokeWidth = 1f)
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    color = ChartMuted.toArgb()
                    textSize = 10.dp.toPx()
                }
                canvas.nativeCanvas.drawText("0", 4f, padding + plotH + 8f, paint)
                canvas.nativeCanvas.drawText((maxVal / 2).toString(), 4f, padding + plotH / 2 + 8f, paint)
                canvas.nativeCanvas.drawText(maxVal.toString(), 4f, padding + 8f, paint)
            }

            colorForm.series.forEach { s ->
                if (s.data.size < 2) return@forEach
                val path = Path()
                s.data.forEachIndexed { i, y ->
                    val x = padding + (i.toFloat() / (s.data.size - 1)) * plotW
                    val py = padding + plotH - (y.toFloat() / maxVal) * plotH
                    if (i == 0) path.moveTo(x, py) else path.lineTo(x, py)
                }
                val dashEffect = if (s.dash) PathEffect.dashPathEffect(floatArrayOf(10f, 5f), 0f) else null
                drawPath(
                    path,
                    color = hexColor(s.color),
                    style = Stroke(width = 2f, pathEffect = dashEffect)
                )
            }
        }
    }
}
