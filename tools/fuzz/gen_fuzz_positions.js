/*
 * B-Chess · © S4møth
 * Genera posiciones de referencia (FEN + movimientos legales) usando chess.js
 * para fuzzear el motor Kotlin (app/src/main/java/com/bchess/android/core/ChessEngine.kt).
 *
 * Uso (Node 18+):
 *   set CHESSJS_PATH=<ruta a chess.min.js>
 *   node tools/fuzz/gen_fuzz_positions.js
 *
 * Salida: app/src/test/resources/fuzz_positions.json
 */
'use strict';

const fs = require('fs');
const path = require('path');

const DEFAULT_CHESSJS = 'D:/archivos/elalc_backup_priority/B-Chess-Desktop/js/vendor/chess.min.js';
const CHESSJS_PATH = process.env.CHESSJS_PATH || DEFAULT_CHESSJS;
const { Chess } = require(CHESSJS_PATH);

/** PRNG determinista (mulberry32) para que el fichero de referencia sea reproducible. */
function mulberry32(a) {
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const rnd = mulberry32(20261206);
const pick = (arr) => arr[Math.floor(rnd() * arr.length)];

const cases = [];
const seenFen = new Set();

function uciOf(m) {
  return m.from + m.to + (m.promotion || '');
}

// chess.js 0.10 usa in_check()/in_checkmate()/in_stalemate(); las versiones
// nuevas usan inCheck()/isCheckmate()/isStalemate(). Se soportan ambas.
const inCheck = (c) => (typeof c.in_check === 'function' ? c.in_check() : c.inCheck());
const isCheckmate = (c) => (typeof c.in_checkmate === 'function' ? c.in_checkmate() : c.isCheckmate());
const isStalemate = (c) => (typeof c.in_stalemate === 'function' ? c.in_stalemate() : c.isStalemate());

function record(chess, tag) {
  const fen = chess.fen();
  if (seenFen.has(fen)) return;
  seenFen.add(fen);
  const moves = chess.moves({ verbose: true });
  const ucis = moves.map(uciOf).sort();

  // FEN resultante de cada jugada (para verificar que applyMove() del motor
  // reproduce exactamente el estado de la referencia: en passant, castling,
  // coronación, capturas y derechos de enroque).
  // OJO: en chess.js 0.10 `move()` con texto interpreta SAN; para jugar por
  // UCI hay que pasar el objeto {from, to, promotion}.
  const fens = ucis.map((uci) => {
    const c2 = new Chess(fen);
    const from = uci.substring(0, 2);
    const to = uci.substring(2, 4);
    const promotion = uci.length > 4 ? uci[4] : undefined;
    const applied = c2.move({ from: from, to: to, promotion: promotion });
    if (!applied) throw new Error('No se pudo aplicar ' + uci + ' en ' + fen);
    return c2.fen();
  });

  cases.push({
    fen: fen,
    moves: ucis,
    fens: fens,
    inCheck: !!inCheck(chess),
    checkmate: !!isCheckmate(chess),
    stalemate: !!isStalemate(chess),
    tag: tag || 'random'
  });
}

// ---------------------------------------------------------------------------
// 1) Posiciones "trampa" crafted: en passant, castling, clavadas, mate, ahogado
// ---------------------------------------------------------------------------
const CRAFTED = [
  // En passant disponible
  ['rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3', 'ep-basic'],
  // En passant que descubre jaque (captura en passant abre una diagonal)
  ['8/8/8/8/k1p4R/8/3P4/4K3 w - - 0 1', 'ep-double-check'],
  // Castling disponible con todas las piezas
  ['r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1', 'castling-full'],
  // Castling bloqueado por piezas atacadas
  ['r3k2r/pppppppp/8/8/8/5q2/PPPPPPPP/R3K2R w KQkq - 0 1', 'castling-attacked'],
  // Piezas clavadas (pinned): no se pueden mover aunque ataquen
  ['4k3/8/8/8/8/8/4R3/4K3 b - - 0 1', 'pin-basic'],
  ['4k3/8/8/8/8/4r3/4R3/4K3 b - - 0 1', 'pin-pinned'],
  // Jaque mate
  ['rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3', 'mate-fools'],
  ['6k1/5ppp/8/8/8/8/8/R5K1 b - - 0 1', 'back-rank'],
  // Ahogado
  ['7k/5Q2/6K1/8/8/8/8/8 b - - 0 1', 'stalemate'],
  // Solo rey y caballo (material insuficiente)
  ['8/8/8/4k3/8/8/8/4K1N1 w - - 0 1', 'insufficient'],
  // Peones promocionables en ambos bandos
  ['8/P7/8/8/8/8/7p/K6k w - - 0 1', 'promotion'],
  // Jaque doble
  ['4k3/8/8/8/8/2n5/8/4K2R w K - 0 1', 'double-check'],
  // Rey contra rey con casillas近
  ['8/8/8/4k3/8/8/8/4K3 w - - 0 1', 'kings-close']
];

for (const [fen, tag] of CRAFTED) {
  try {
    const c = new Chess(fen);
    record(c, tag);
  } catch (e) {
    console.error('FEN inválido (se omite):', fen, e.message);
  }
}

// ---------------------------------------------------------------------------
// 2) Positions generadas jugando partidas aleatorias (cubre e.p., castling,
//    promoción, jaques, capturas, finales)
// ---------------------------------------------------------------------------
const GAMES = Number(process.env.FUZZ_GAMES || 260);
const MAX_CASES = Number(process.env.FUZZ_MAX_CASES || 2200);

for (let g = 0; g < GAMES && cases.length < MAX_CASES; g++) {
  const chess = new Chess();
  record(chess, 'start');
  const plies = 12 + Math.floor(rnd() * 70);
  for (let p = 0; p < plies && cases.length < MAX_CASES; p++) {
    const moves = chess.moves({ verbose: true });
    if (moves.length === 0) break;
    // Sesgo: 25 % de jugadas "de puzzle" (prioriza capturas y jaques) para
    // llegar antes a posiciones-liquidation con jaque.
    let mv;
    if (rnd() < 0.25) {
      const juicy = moves.filter((m) => m.captured || (m.san && m.san.includes('+')));
      mv = juicy.length ? pick(juicy) : pick(moves);
    } else {
      mv = pick(moves);
    }
    chess.move({ from: mv.from, to: mv.to, promotion: mv.promotion });
    // Guardamos la posición cada 3 jugadas para no generar un fichero enorme.
    if (p % 3 === 2) record(chess, 'random');
  }
}

const out = path.resolve(__dirname, '../../app/src/test/resources/fuzz_positions.json');
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify({ generated: 'chess.js', cases }, null, 0), 'utf8');

const withMoves = cases.filter((c) => c.moves.length > 0).length;
const mates = cases.filter((c) => c.checkmate).length;
const stales = cases.filter((c) => c.stalemate).length;
console.log('Casos generados:', cases.length, '| con movimientos:', withMoves, '| mates:', mates, '| ahogados:', stales);
console.log('Escrito en:', out);
