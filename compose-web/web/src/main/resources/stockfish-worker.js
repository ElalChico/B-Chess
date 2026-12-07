// Stockfish Web Worker para Wasm/JS
// Este archivo se genera en compile-time y se incluye en el bundle.
// El worker real carga stockfish.wasm y expone una API de mensajes.

interface WorkerMessage {
    id: number;
    method: string;
    params: Record<string, any>;
}

interface WorkerResponse {
    id: number;
    response?: string;
    ready?: boolean;
    error?: string;
}

let stockfish: any = null;
let initialized = false;

async function initStockfish() {
    if (initialized) return;
    
    try {
        // Cargar Stockfish WASM
        // En producción, esto viene del bundle de Compose
        const response = await fetch('stockfish.wasm');
        const wasmBytes = await response.arrayBuffer();
        
        // Instanciar módulo WASM (simplificado - en realidad usa stockfish.js wrapper)
        const module = await WebAssembly.instantiate(wasmBytes, {
            env: {
                memory: new WebAssembly.Memory({ initial: 256 }),
                // ... imports necesarios
            }
        });
        
        stockfish = module.instance.exports;
        initialized = true;
        postMessage({ id: 0, ready: true });
    } catch (e) {
        postMessage({ id: 0, error: String(e) });
    }
}

function handleMessage(event: MessageEvent<WorkerMessage>) {
    const { id, method, params } = event.data;
    
    if (!initialized && method !== 'init') {
        // Colar hasta que esté listo
        setTimeout(() => handleMessage(event), 100);
        return;
    }
    
    try {
        let response: string;
        
        switch (method) {
            case 'init':
                initStockfish();
                return; // ready se envía async
                
            case 'bestmove_fen':
                response = getBestMoveFromFen(params.fen, params.strength);
                break;
                
            case 'bestmove_moves':
                response = getBestMoveFromMoves(params.moves, params.strength);
                break;
                
            default:
                throw new Error(`Unknown method: ${method}`);
        }
        
        postMessage({ id, response });
    } catch (e) {
        postMessage({ id, error: String(e) });
    }
}

function getBestMoveFromFen(fen: string, strength: number): string {
    // Implementar usando stockfish instance
    // stockfish.position('fen', fen);
    // stockfish.go({ depth: mapStrengthToDepth(strength) });
    // return stockfish.bestMove();
    return "e2e4"; // placeholder
}

function getBestMoveFromMoves(moves: string[], strength: number): string {
    // stockfish.position('startpos', moves.join(' '));
    // stockfish.go({ depth: mapStrengthToDepth(strength) });
    // return stockfish.bestMove();
    return "e2e4"; // placeholder
}

function mapStrengthToDepth(strength: number): number {
    if (strength <= 15) return 1;
    if (strength <= 27) return 2;
    if (strength <= 40) return 3;
    if (strength <= 60) return 4;
    if (strength <= 80) return 5;
    return 6;
}

self.onmessage = handleMessage;

// Auto-inicializar
initStockfish();