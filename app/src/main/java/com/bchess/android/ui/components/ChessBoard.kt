/*
 * CHESS-X · © S4moth
 * Tablero de ajedrez con estilos vectoriales, coordenadas y resaltados de juego.
 */

package com.bchess.android.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.bchess.android.R
import com.bchess.android.core.BoardSnapshot
import com.bchess.android.core.Color as ChessColor
import com.bchess.android.core.Piece
import com.bchess.android.core.PieceType
import com.bchess.android.data.BoardTheme
import com.bchess.android.data.PieceSet

private val LightClassic = Color(0xFFF0D9B5)
private val DarkClassic = Color(0xFFB58863)
private val LightDark = Color(0xFFB6BEC9)
private val DarkDark = Color(0xFF5D6775)

private val GoldHl = Color(0xFFC9B15A)
private val GreenDot = Color(0xFF3DDC97)
private val RedKing = Color(0xFFFF6B6B)

/**
 * Fracción de casilla que se "levanta" el fantasma de la pieza arrastrada por
 * encima del dedo. 0 = la pieza sigue EXACTAMENTE al dedo: la casilla destino
 * es la que queda debajo de la pieza, sin saltos ni desplazamientos raros.
 */
private const val DRAG_LIFT_FRACTION = 0f

/** Cache de IDs de drawables para los conjuntos ps_*: getIdentifier es muy caro
 *  y se ejecuta en cada recomposición de cada casilla (jank/"glitch" en pantalla). */
private val identifierCache = HashMap<String, Int>()

/** Recurso drawable para cada pieza del conjunto dado. */
internal fun pieceResource(context: Context, piece: Piece, pieceSet: PieceSet = PieceSet.DEFAULT): Int = when (pieceSet) {
    PieceSet.LICHESS, PieceSet.CHESS_COM, PieceSet.OPEN_SOURCE -> when (piece.color) {
        ChessColor.WHITE -> when (piece.type) {
            PieceType.PAWN -> R.drawable.piece_wp
            PieceType.KNIGHT -> R.drawable.piece_wn
            PieceType.BISHOP -> R.drawable.piece_wb
            PieceType.ROOK -> R.drawable.piece_wr
            PieceType.QUEEN -> R.drawable.piece_wq
            PieceType.KING -> R.drawable.piece_wk
        }
        ChessColor.BLACK -> when (piece.type) {
            PieceType.PAWN -> R.drawable.piece_bp
            PieceType.KNIGHT -> R.drawable.piece_bn
            PieceType.BISHOP -> R.drawable.piece_bb
            PieceType.ROOK -> R.drawable.piece_br
            PieceType.QUEEN -> R.drawable.piece_bq
            PieceType.KING -> R.drawable.piece_bk
        }
    }
    else -> {
        val resKey = pieceSet.resKey ?: return 0
        val suffix = when (piece.color) {
            ChessColor.WHITE -> when (piece.type) {
                PieceType.PAWN -> "wp"; PieceType.KNIGHT -> "wn"; PieceType.BISHOP -> "wb"
                PieceType.ROOK -> "wr"; PieceType.QUEEN -> "wq"; PieceType.KING -> "wk"
            }
            ChessColor.BLACK -> when (piece.type) {
                PieceType.PAWN -> "bp"; PieceType.KNIGHT -> "bn"; PieceType.BISHOP -> "bb"
                PieceType.ROOK -> "br"; PieceType.QUEEN -> "bq"; PieceType.KING -> "bk"
            }
        }
        val name = "ps_${resKey}_$suffix"
        identifierCache.getOrPut(name) {
            val id = context.resources.getIdentifier(name, "drawable", context.packageName)
            // Si el recurso no existe (puede ocurrir con piezas promocionadas en algunos sets de piezas),
            // devolvemos el recurso de dama blanca por defecto para que siempre se muestre una pieza
            return if (id == 0) context.resources.getIdentifier("ps_${resKey}_wq", "drawable", context.packageName) else id
        }
    }
}

/** Convierte coordenadas de pantalla (fila/columna mostradas) a índice de casilla 0..63. */
internal fun displayToSquare(row: Int, col: Int, perspective: ChessColor): Int = when (perspective) {
    ChessColor.WHITE -> (7 - row) * 8 + col
    ChessColor.BLACK -> row * 8 + (7 - col)
}

/**
 * Tablero cuadrado: las piezas se dibujan con los SVG oficiales; al pulsar una
 * casilla se invoca [onSquareTap] con el índice 0..63 (0 = a1).
 *
 * GESTOS:
 * - Toque simple (tocar pieza -> tocar casilla): lo gestiona el `clickable` de
 *   cada `BoardSquare` (uno por casilla).
 * - Arrastre libre de piezas: lo gestiona un `awaitEachGesture` en el
 *   `pointerInput` del `Layout` (el contenedor padre), que dibuja el fantasma
 *   de la pieza (ligeramente levantado sobre el dedo), resalta la casilla de
 *   destino y emite la jugada al soltar usando la posición EXACTA del dedo
 *   levantado.
 *
 * IMPORTANTE: el arrastre y el toque NO pueden vivir en el mismo `pointerInput`
 * porque `detectTapGestures` usa `awaitEachGesture` (bucle infinito) y nunca
 * deja pasar el control al detector de arrastre. Por eso viven en nodos
 * distintos: el `clickable` en la casilla y el arrastre en el Layout.
 *
 * También IMPORTANTE: el `pointerInput` del arrastre NO se reinicia con cada
 * jugada del motor. Si se usara `snapshot` como clave, la cancelación de la
 * corrutina no llamaría a `onDragCancel` y la casilla de origen quedaría sin
 * dibujar (la pieza "desaparece" mientras piensa Stockfish). Por eso se usa
 * `rememberUpdatedState` para leer el estado actual dentro de los callbacks.
 */
@Composable
fun ChessBoard(
    snapshot: BoardSnapshot,
    perspective: ChessColor,
    selection: BoardSelection,
    onSquareTap: (Int) -> Unit,
    onClearSelection: () -> Unit = {}, // Llamado al cancelar arrastre fuera del tablero o click en fondo
    modifier: Modifier = Modifier,
    theme: BoardTheme = BoardTheme.LICHESS,
    pieceSet: PieceSet = PieceSet.DEFAULT,
    showMoveIndicators: Boolean = true,
    showCoordinates: Boolean = true,
    interactionEnabled: Boolean = true,
    premoves: List<Pair<Int, Int>> = emptyList()
) {
    // Estado del arrastre. Se limpia SIEMPRE al terminar/cancelar el gesto y
    // también cuando la pieza arrastrada desaparece del tablero. Antes el
    // `pointerInput` se reiniciaba con cada jugada del motor: la cancelación de
    // la corrutina no llamaba a `onDragCancel` y dejaba `dragSquare` con un
    // valor, con lo que la casilla de origen dejaba de dibujarse (pieza
    // "desaparecida" cuando tocaba mover a Stockfish).
    var dragSquare by remember { mutableStateOf<Int?>(null) }
    // Posición del fantasma y casilla destino como State sin `by`: se leen en
    // las fases de layout y dibujo, así mover el dedo NO recompone los 64
    // cuadros (arrastre fluido incluso en tablets antiguas).
    val dragPosition = remember { mutableStateOf<Offset?>(null) }
    // Casilla bajo el fantasma: es la que se resalta y la que recibe la jugada.
    val dragTargetSquare = remember { mutableStateOf<Int?>(null) }

    // Valores actualizados: se leen dentro de los callbacks sin depender de las
    // claves del pointerInput (evita closures viejos y gestos cancelados).
    val currentSnapshot by rememberUpdatedState(snapshot)
    val currentOnSquareTap by rememberUpdatedState(onSquareTap)
    val currentOnClearSelection by rememberUpdatedState(onClearSelection)

    fun clearDrag() {
        dragSquare = null
        dragPosition.value = null
        dragTargetSquare.value = null
    }

    // El detector se reinicia si cambia `perspective` o `interactionEnabled`
    // (claves del pointerInput/LaunchedEffect); al reiniciarse la corrutina del
    // gesto se cancela SIN avisar, así que limpiamos aquí para no dejar la
    // casilla de origen oculta. En el primer compose no hay arrastre: es un no-op.
    LaunchedEffect(interactionEnabled, perspective) {
        clearDrag()
    }

    Layout(
        modifier = modifier
            .background(theme.boardBackground)
            .then(
                if (interactionEnabled) Modifier.clickable { onClearSelection() } else Modifier
            )
            .then(
                if (interactionEnabled) {
                    Modifier.pointerInput(perspective) {
                        // Arrastre libre de piezas. Los toques simples los cubre el
                        // `clickable` de cada casilla (BoardSquare).
                        //
                        // Notas importantes:
                        // - El `snapshot` NO es clave del pointerInput: si lo fuera,
                        //   cada jugada del motor reiniciaría el gesto y cancelaría
                        //   la corrutina sin llamar a `onDragCancel`, dejando el
                        //   tablero con la pieza de origen oculta (el bug de la pieza
                        //   que desaparece). La posición actual se lee con
                        //   `currentSnapshot`/`currentOnSquareTap` (sin closures
                        //   viejos y sin reiniciar el gesto).
                        // - El destino se calcula con la posición del dedo al
                        //   levantarse, no con el último MOVE: en un arrastre rápido
                        //   la última muestra puede estar media casilla atrás y la
                        //   pieza "saltaba" a otra casilla.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val cell = size.width / 8f
                            val lift = cell * DRAG_LIFT_FRACTION
                            val from = displayToSquare(
                                (down.position.y / cell).toInt().coerceIn(0, 7),
                                (down.position.x / cell).toInt().coerceIn(0, 7),
                                perspective
                            )
                            val piece = currentSnapshot.board.getOrNull(from)
                            // Solo se arrastran piezas propias; el resto de gestos no
                            // se consumen y el clickable de la casilla sigue operativo.
                            if (piece == null || piece.color != perspective) return@awaitEachGesture
                            // Un toque simple no debe iniciar un arrastre: esperamos
                            // el touch slop. Si el movimiento no llega, el toque lo
                            // resuelve el `clickable` de la casilla.
                            val slop = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                            }
                            if (slop == null) return@awaitEachGesture
                            val start = slop.position

                            dragSquare = from
                            dragPosition.value = Offset(start.x, start.y - lift)
                            dragTargetSquare.value = from
                            // Selecciona la pieza origen (feedback visual + prepara la jugada)
                            currentOnSquareTap(from)

                            var finishSquare: Int? = null
                            var missed = 0
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    if (++missed > 3) break
                                    continue
                                }
                                missed = 0
                                val point = change.position
                                val ghostCenter = Offset(point.x, point.y - lift)
                                dragPosition.value = ghostCenter
                                dragTargetSquare.value = displayToSquare(
                                    (ghostCenter.y / cell).toInt().coerceIn(0, 7),
                                    (ghostCenter.x / cell).toInt().coerceIn(0, 7),
                                    perspective
                                )
                                // Soltar el dedo. Se comprueba SIEMPRE y antes
                                // de mirar si el evento está consumido: si un
                                // nodo hijo (el clickable de la casilla) consume
                                // el evento, el bucle se rompía antes y la pieza
                                // volvía a su casilla de origen en vez de caer
                                // en la destino.
                                val upNow = !change.pressed && change.previousPressed
                                if (upNow) {
                                    finishSquare = dragTargetSquare.value
                                    change.consume()
                                    break
                                }
                                // NO comprobar isConsumed aquí. El clickable de
                                // la casilla y awaitTouchSlopOrCancellation consumen
                                // los movimientos; si rompemos al ver consumido,
                                // el gesto se cancela antes del soltar y la pieza
                                // vuelve a su casilla. Solo resta ver el `up`.
                                // Si la pieza arrastrada desaparece del tablero (por
                                // ejemplo, Stockfish la captura) se cancela el gesto y
                                // se limpia el estado para no dejar la casilla de origen
                                // dibujada como vacía.
                                val now = currentSnapshot.board.getOrNull(from)
                                if (now == null || now.color != perspective) break
                                change.consume()
                            }
                            val to = finishSquare
                            if (to != null && to != from) {
                                currentOnSquareTap(to)
                            } else {
                                // Arrastre cancelado (soltado fuera del tablero): limpiar selección
                                currentOnClearSelection()
                            }
                            clearDrag()
                        }
                    }
                } else Modifier
            ),
        content = {
            // Vista previa de los premoves: aplica la cola sobre una copia del
            // tablero SOLO para dibujar. La lógica (selección, destinos, arrastre)
            // sigue usando el tablero real del motor, así que un premove que el
            // motor invalide simplemente desaparece del preview al repintar.
            val premoveBoard = remember(premoves, snapshot) {
                if (premoves.isEmpty()) snapshot.board
                else {
                    val board = snapshot.board.copyOf()
                    for ((from, to) in premoves) {
                        if (from !in 0..63 || to !in 0..63) continue
                        val p = board[from] ?: continue
                        board[from] = null
                        board[to] = p
                    }
                    board
                }
            }
            val premoveSquares = remember(premoves, snapshot) {
                premoves.mapNotNull { (_, to) ->
                    if (to !in 0..63) return@mapNotNull null
                    if (premoveBoard[to] != snapshot.board[to]) to else null
                }.toSet()
            }
            for (row in 0 until 8) {
                for (col in 0 until 8) {
                    val sq = displayToSquare(row, col, perspective)
                    BoardSquare(
                        index = sq,
                        // Durante un arrastre la pieza origen no se dibuja (la sigue
                        // el fantasma); los premoves se pintan sobre una copia.
                        piece = if (dragSquare == sq) null else premoveBoard.getOrNull(sq),
                        isLight = (row + col) % 2 == 0,
                        theme = theme,
                        pieceSet = pieceSet,
                        showCoordinates = showCoordinates,
                        displayRow = row,
                        displayCol = col,
                        selected = selection.from == sq,
                        legalTarget = showMoveIndicators && selection.legalTargets.contains(sq),
                        dragTargetSquare = dragTargetSquare,
                        premoveHighlight = sq in premoveSquares,
                        lastMoveSq = selection.lastMove?.let { it.first == sq || it.second == sq } == true,
                        checkKing = selection.checkKingSquare == sq,
                        errorSq = selection.errorSquare == sq,
                        onSquareTap = if (interactionEnabled) onSquareTap else { _ -> },
                        interactionEnabled = interactionEnabled
                    )
                }
            }
            // Pieza arrastrada (fantasma sobre el dedo)
            if (dragSquare != null) {
                val sq = dragSquare!!
                val piece = snapshot.board.getOrNull(sq)
                if (piece != null) {
                    Box(modifier = Modifier) {
                        if (pieceSet == PieceSet.LICHESS || pieceSet.resKey != null) {
                            Image(
                                painter = painterResource(id = pieceResource(LocalContext.current, piece, pieceSet)),
                                contentDescription = piece.symbol(),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            PieceIcon(piece, Modifier.fillMaxSize(), pieceSet)
                        }
                    }
                } else {
                    Box(modifier = Modifier)
                }
            } else {
                Box(modifier = Modifier)
            }
        }
    ) { measurables, constraints ->
        val boardSize = minOf(constraints.maxWidth, constraints.maxHeight)
        val coordinates = IntArray(9) { index -> index * boardSize / 8 }
        val cells = measurables.mapIndexed { index, measurable ->
            val row = index / 8
            val col = index % 8
            val cellSize = coordinates[1] - coordinates[0]
            val box = if (index >= 64) {
                // Fantasma de la pieza arrastrada: misma medida que una casilla
                androidx.compose.ui.unit.Constraints.fixed(cellSize, cellSize)
            } else {
                androidx.compose.ui.unit.Constraints.fixed(
                    coordinates[col + 1] - coordinates[col],
                    coordinates[row + 1] - coordinates[row]
                )
            }
            measurable.measure(box)
        }
        layout(boardSize, boardSize) {
            val cellSize = coordinates[1] - coordinates[0]
            cells.forEachIndexed { index, cell ->
                if (index < 64) {
                    cell.place(coordinates[index % 8], coordinates[index / 8])
                } else {
                    val dp = dragPosition.value
                    if (dragSquare != null && dp != null) {
                        cell.place(
                            (dp.x - cellSize / 2f).toInt(),
                            (dp.y - cellSize / 2f).toInt()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardSquare(
    index: Int,
    piece: Piece?,
    isLight: Boolean,
    theme: BoardTheme,
    pieceSet: PieceSet,
    showCoordinates: Boolean,
    displayRow: Int,
    displayCol: Int,
    selected: Boolean,
    legalTarget: Boolean,
    dragTargetSquare: State<Int?>,
    premoveHighlight: Boolean,
    lastMoveSq: Boolean,
    checkKing: Boolean,
    errorSq: Boolean,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    interactionEnabled: Boolean = true
) {
    val base = if (isLight) theme.lightSquare else theme.darkSquare
    BoxWithConstraints(
        modifier = modifier
            .background(base)
            // Toque simple: tocar pieza -> tocar casilla.
            // El arrastre lo gestiona el pointerInput del Layout padre.
            // En tableros de vista previa se desactiva para no capturar gestos
            // ni bloquear el scroll de la pantalla.
            .then(
                if (interactionEnabled) {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onSquareTap(index) }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val ctx = LocalContext.current
        // Resaltados encima del color base
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (lastMoveSq) drawRect(color = GoldHl.copy(alpha = 0.28f), size = size)
            if (selected) drawRect(color = GoldHl.copy(alpha = 0.45f), size = size)
            if (checkKing) drawCircle(color = RedKing.copy(alpha = 0.55f), radius = size.minDimension / 2.4f, center = Offset(size.width / 2f, size.height / 2f))
            if (errorSq) drawRect(color = RedKing.copy(alpha = 0.55f), size = size)
            if (dragTargetSquare.value == index) {
                // Casilla bajo el fantasma: es EXACTAMENTE la que recibirá la jugada.
                drawRect(color = GoldHl.copy(alpha = 0.28f), size = size)
                drawRect(color = GoldHl.copy(alpha = 0.95f), size = size, style = Stroke(width = 2.dp.toPx()))
            }
            if (premoveHighlight) {
                // Pieza movida por un premove encolado: se muestra en verde hasta
                // que Stockfish juegue y la jugada se aplique de verdad.
                drawRect(color = GreenDot.copy(alpha = 0.26f), size = size)
                drawRect(color = GreenDot.copy(alpha = 0.9f), size = size, style = Stroke(width = 2.dp.toPx()))
            }
            if (legalTarget) {
                if (piece != null) {
                    // Captura: anillo dorado alrededor
                    drawCircle(
                        color = GreenDot.copy(alpha = 0.75f),
                        radius = size.minDimension / 2f - 2.dp.toPx(),
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                } else {
                    // Destino libre: punto central
                    drawCircle(
                        color = GreenDot.copy(alpha = 0.75f),
                        radius = size.minDimension / 6f,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
            }
            if (showCoordinates) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = (if (isLight) Color(0xFF70583F) else Color(0xFFFFE6B9)).toArgb()
                        textSize = size.minDimension * 0.17f
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                    val inset = size.minDimension * 0.08f
                    if (displayCol == 0) {
                        val rank = (index / 8 + 1).toString()
                        native.drawText(rank, inset, paint.textSize + inset, paint)
                    }
                    if (displayRow == 7) {
                        val file = ('a'.code + index % 8).toChar().toString()
                        native.drawText(file, size.width - paint.measureText(file) - inset, size.height - inset, paint)
                    }
                }
            }
        }
        piece?.let {
            if (pieceSet == PieceSet.LICHESS || pieceSet.resKey != null) {
                Image(
                    painter = painterResource(id = pieceResource(ctx, it, pieceSet)),
                    contentDescription = it.symbol(),
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                PieceIcon(it, Modifier.fillMaxSize().padding(1.dp), pieceSet)
            }
        }
    }
}

@Composable
fun PieceIcon(piece: Piece, modifier: Modifier = Modifier, pieceSet: PieceSet = PieceSet.CHESS_COM) {
    val modern = pieceSet == PieceSet.CHESS_COM
    val fill = when {
        modern && piece.color == ChessColor.WHITE -> Color(0xFFF9F7F0)
        modern -> Color(0xFF26384F)
        piece.color == ChessColor.WHITE -> Color(0xFFFFF4DC)
        else -> Color(0xFF252B34)
    }
    val outline = when {
        modern && piece.color == ChessColor.WHITE -> Color(0xFF929A9E)
        modern -> Color(0xFF9AB8D5)
        piece.color == ChessColor.WHITE -> Color(0xFF765B3A)
        else -> Color(0xFFD7B66B)
    }
    Canvas(modifier = modifier) {
        scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero) {
            val stroke = Stroke(width = if (modern) 2.2f else 3.2f)
            fun path(points: List<Offset>): Path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            fun silhouette(points: List<Offset>) {
                val p = path(points)
                if (modern) {
                    drawContext.transform.translate(2f, 3f)
                    drawPath(p, Color(0x66000000))
                    drawContext.transform.translate(-2f, -3f)
                }
                drawPath(p, fill)
                drawPath(p, outline, style = stroke)
            }
            drawRoundRect(fill, topLeft = Offset(14f, 79f), size = Size(72f, 11f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f))
            drawRoundRect(outline, topLeft = Offset(14f, 79f), size = Size(72f, 11f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f), style = stroke)
            when (piece.type) {
                PieceType.PAWN -> {
                    silhouette(listOf(Offset(24f, 79f), Offset(31f, 62f), Offset(39f, 54f), Offset(32f, 48f), Offset(34f, 43f), Offset(66f, 43f), Offset(68f, 48f), Offset(61f, 54f), Offset(69f, 62f), Offset(76f, 79f)))
                    drawCircle(fill, 12f, Offset(50f, 30f))
                    drawCircle(outline, 12f, Offset(50f, 30f), style = stroke)
                }
                PieceType.ROOK -> silhouette(listOf(
                    Offset(15f, 24f), Offset(29f, 24f), Offset(29f, 34f), Offset(40f, 34f),
                    Offset(40f, 24f), Offset(60f, 24f), Offset(60f, 34f), Offset(71f, 34f),
                    Offset(71f, 24f), Offset(85f, 24f), Offset(80f, 48f), Offset(73f, 56f),
                    Offset(78f, 79f), Offset(22f, 79f), Offset(27f, 56f), Offset(20f, 48f)
                ))
                PieceType.KNIGHT -> silhouette(listOf(
                    Offset(20f, 79f), Offset(27f, 61f), Offset(18f, 50f), Offset(23f, 37f),
                    Offset(46f, 20f), Offset(43f, 34f), Offset(62f, 29f), Offset(82f, 41f),
                    Offset(77f, 54f), Offset(65f, 61f), Offset(78f, 79f)
                )).also {
                    drawLine(outline, Offset(40f, 45f), Offset(47f, 45f), strokeWidth = 3f)
                }
                PieceType.BISHOP -> {
                    silhouette(listOf(Offset(21f, 79f), Offset(31f, 61f), Offset(40f, 51f), Offset(34f, 42f), Offset(50f, 24f), Offset(66f, 42f), Offset(60f, 51f), Offset(69f, 61f), Offset(79f, 79f)))
                    drawCircle(fill, 6f, Offset(50f, 28f))
                    drawCircle(outline, 6f, Offset(50f, 28f), style = stroke)
                    drawLine(outline, Offset(45f, 39f), Offset(55f, 49f), strokeWidth = 2.5f)
                }
                PieceType.QUEEN -> {
                    silhouette(listOf(Offset(19f, 79f), Offset(28f, 56f), Offset(23f, 34f), Offset(41f, 48f), Offset(50f, 27f), Offset(59f, 48f), Offset(77f, 34f), Offset(72f, 56f), Offset(81f, 79f)))
                    listOf(Offset(24f, 31f), Offset(50f, 21f), Offset(76f, 31f)).forEach { center ->
                        drawCircle(fill, 6f, center)
                        drawCircle(outline, 6f, center, style = stroke)
                    }
                }
                PieceType.KING -> {
                    silhouette(listOf(Offset(20f, 79f), Offset(30f, 58f), Offset(39f, 48f), Offset(35f, 39f), Offset(65f, 39f), Offset(61f, 48f), Offset(70f, 58f), Offset(80f, 79f)))
                    drawLine(outline, Offset(50f, 12f), Offset(50f, 36f), strokeWidth = 4f)
                    drawLine(outline, Offset(40f, 22f), Offset(60f, 22f), strokeWidth = 4f)
                }
            }
        }
    }
}