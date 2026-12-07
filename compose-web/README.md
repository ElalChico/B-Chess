# B-Chess Web (Compose Multiplatform)

Versión web de B-Chess construida con **Compose Multiplatform (Kotlin → Wasm/JS)** que comparte código con la app Android.

## Estructura

```
compose-web/
├── shared/          # Código común (motor, modelos, lógica de juego)
│   ├── commonMain/  # Kotlin puro: ChessEngine, GameRecord, PgnArchive, RatingEngine, etc.
│   ├── androidMain/ # Implementaciones Android: Room, Bluetooth, CameraX, LocalChessEngine
│   └── wasmJsMain/  # Implementaciones Web: localStorage, WebRTC, Web Audio, Stockfish WASM
├── web/             # App Wasm/JS (entry point, UI Compose Web)
└── build.gradle.kts # Configuración raíz
```

## Arquitectura multiplataforma

| Capa | Android | Web (Wasm/JS) |
|------|---------|---------------|
| **UI** | Jetpack Compose | Compose for Web (Wasm) |
| **Motor** | LocalChessEngine (minimax Kotlin) | Stockfish WASM (Web Worker) |
| **Almacenamiento** | SharedPreferences + Room | localStorage + IndexedDB |
| **Red P2P** | Bluetooth + WebRTC + Firebase | WebRTC DataChannels + Firebase |
| **Cámara (QR)** | CameraX + ZXing | MediaDevices API + BarcodeDetector |
| **Sonido** | SoundPool / MediaPlayer | Web Audio API |
| **Crypto** | SecureRandom + UUID | Web Crypto API + UUID |
| **Ciclo de vida** | ProcessLifecycleOwner | visibilitychange / pagehide |

## Requisitos

- JDK 17+
- Node.js 18+ (para desarrollo web)
- Android SDK (para compilar el módulo Android)

## Desarrollo

```bash
# Desde compose-web/
./gradlew :web:wasmJsBrowserDevelopmentRun   # Servidor de desarrollo (puerto 8080)
./gradlew :web:wasmJsBrowserProductionWebpack # Build de producción
./gradlew :shared:assemble                    # Build del módulo compartido
```

## Build de producción

```bash
./gradlew :web:wasmJsBrowserProductionWebpack
```

Genera en `web/build/dist/wasmJs/productionExecutable/`:
- `web.js` / `web.wasm` - Código compilado
- `index.html` - Punto de entrada
- `manifest.json` - PWA manifest
- `sw.js` - Service Worker (offline)

## Despliegue

Los archivos de `web/build/dist/wasmJs/productionExecutable/` se pueden servir desde cualquier hosting estático:
- GitHub Pages
- Netlify / Vercel / Cloudflare Pages
- Firebase Hosting
- Servidor propio (nginx, Apache)

## Compartir código con Android

El módulo `shared` se publica como biblioteca Android (AAR) y puede consumirse desde el proyecto `app` principal:

```kotlin
// En app/build.gradle.kts
dependencies {
    implementation(project(":compose-web:shared"))
}
```

## Estado actual

🚧 **En desarrollo** - Estructura base creada, pendiente:
- [ ] Motor Stockfish WASM + Web Worker
- [ ] WebRTC DataChannel implementation
- [ ] IndexedDB para historial grande
- [ ] UI completa (Home, Practice, Play, Profile, Settings, Game, Replay)
- [ ] Service Worker offline
- [ ] Tests compartidos
- [ ] CI/CD para GitHub Pages