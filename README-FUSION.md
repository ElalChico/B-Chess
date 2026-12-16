================================================================================
 B-CHESS ANDROID ELO v2.0 — NUEVAS IMPLEMENTACIONES
================================================================================
CARPETA: B-Chess-Android-ELO-v2
FECHA: 2026-12-04
ESTADO: APK v1.0.97 compilado e instalado vía ADB (pendiente de prueba)

================================================================================
1. ¿QUÉ SE AGREGÓ?
================================================================================

El sistema ELO B-Chess v2.0 para Android. Todas las nuevas carpetas y archivos:

├── app/src/main/assets/ratings.json              → Configuración ELO (modos, K, σ, techo)
├── app/src/main/assets/rating_vectors.json       → Vectores iniciales por modo
├── app/src/main/java/com/bchess/android/data/rating/
│   ├── RatingDatabase.kt            → Base Room "bchess_rating.db"
│   ├── Entity/
│   │   ├── ProfileEntity.kt         → Tabla perfiles (estado, σ, globalScore)
│   │   ├── ModalityEntity.kt        → Tabla modalidades (clasico, blitz, etc.)
│   │   ├── MatchEntity.kt           → Tabla partidas (resultado, tiempo, bot)
│   │   └── RatingHistoryEntity.kt   → Tabla historial de calibración
│   ├── MatchDao.kt                  → DAO partidas
│   ├── ProfileDao.kt                → DAO perfil
│   ├── ModalityDao.kt               → DAO modalidades
│   ├── RatingHistoryDao.kt          → DAO historial
│   └── RatingRepository.kt          → Lógica de guardado + recálculo ELO
├── app/src/main/java/com/bchess/android/data/calibration/
│   ├── PerformanceRating.kt         → Algoritmo FIDE 400 pts (K · (S - E))
│   ├── PuzzleAssessment.kt          → Evaluación 12 puzzles → ELO estimado
│   └── CalibrationService.kt        → Ensemble 1/σ², transición oficial/stable/elite
├── app/src/main/java/com/bchess/android/data/export/
│   └── BchessExport.kt              → Export/import .bchess AES-256-GCM + HKDF
├── app/src/main/java/com/bchess/android/data/signing/
│   └── Ed25519.kt                   → Firmas Ed25519 opcionales P2P
├── app/src/main/java/com/bchess/android/data/lichess/
│   └── LichessApi.kt                → API Lichess (eval, opening, daily puzzle)
├── app/src/main/java/com/bchess/android/ui/qr/
│   ├── QrPayload.kt                 → Parser bchess://pair (BT/LAN/P2P)
│   ├── QrCode.kt                    → Generador bitmap QR (ZXing)
│   ├── QrScannerScreen.kt           → Escáner CameraX + ZXing en vivo
│   └── QrPairingSheet.kt            → Hoja Mostrar QR / Escanear QR
└── app/src/main/AndroidManifest.xml → Permiso CAMERA agregado

================================================================================
2. ARCHIVOS MODIFICADOS (no nuevos)
================================================================================

• app/build.gradle.kts        → KSP + Room 2.6.1 + CameraX + ZXing + KSP aplicado
• app/src/main/java/com/bchess/android/ui/GameViewModel.kt
   └─ saveGameRecord() llama a ratingRepository.recordGame(base)
• app/src/main/java/com/bchess/android/ui/screens/RatingPanel.kt
   └─ Reescrito: muestra ProfileEntity con estado, σ, techo, Puntaje Global
• gradle.properties           → bchessVersion=1.0.97

================================================================================
3. IMPLEMENTACIÓN ELO v2.0 — RESUMEN DE REGLAS
================================================================================

• ELO Clásico es el único oficial. Blitz/Rápido/Bullet/Correspondencia son secundarias.
• Calibración multi-método con promedio ponderado 1/σ².
• Techo dinámico anti-inflación: ceiling -= 8 · (E_me - S).
• Estados: uncalibrated → provisional → official → stable → elite.
• Techo dinámico solo durante calibración (primeras 5 partidas).
• Partidas contra bots: cuentan para calibración, NO para ELO oficial.
• Partidas P2P sin ambas firmas: cuentan como casuales.
• Puntaje Global = promedio ponderado 1/σ² de todos los modos.
• Firma "ELO B-Chess v1.0" con config_hash de ratings.json.

================================================================================
4. CÓMO FUSIONAR CON LA OTRA VERSIÓN DE ANDROID
================================================================================

Si tienes otra copia del proyecto Android con cambios importantes:

PASO 1 — Copiar las carpetas nuevas:
  cp -r app/src/main/assets/ratings.json           [otra]/app/src/main/assets/
  cp -r app/src/main/assets/rating_vectors.json    [otra]/app/src/main/assets/
  cp -r app/src/main/java/com/bchess/android/data/rating/   [otra]/app/src/main/java/com/bchess/android/data/
  cp -r app/src/main/java/com/bchess/android/data/calibration/ [otra]/app/src/main/java/com/bchess/android/data/
  cp -r app/src/main/java/com/bchess/android/data/export/     [otra]/app/src/main/java/com/bchess/android/data/
  cp -r app/src/main/java/com/bchess/android/data/signing/    [otra]/app/src/main/java/com/bchess/android/data/
  cp -r app/src/main/java/com/bchess/android/data/lichess/    [otra]/app/src/main/java/com/bchess/android/data/
  cp -r app/src/main/java/com/bchess/android/ui/qr/             [otra]/app/src/main/java/com/bchess/android/ui/

PASO 2 — Fusionar build.gradle.kts (agregar dependencias + aplicar KSP):
  implementation("androidx.room:room-ktx:2.6.1")
  ksp("androidx.room:room-compiler:2.6.1")
  implementation("androidx.camera:camera-core:1.3.3")
  implementation("androidx.camera:camera-camera2:1.3.3")
  implementation("androidx.camera:camera-lifecycle:1.3.3")
  implementation("androidx.camera:camera-view:1.1.0")
  implementation("androidx.camera:camera-video:1.3.3")
  implementation("com.google.zxing:core:3.5.3")
  id("com.google.devtools.ksp") version "2.0.21-1.0.28"  (sin apply false)

PASO 3 — Fusionar AndroidManifest.xml (agregar permiso CAMERA + feature camera)

PASO 4 — Fusionar GameViewModel.kt:
  - Agregar import RatingRepository
  - Agregar: private val ratingRepository = RatingRepository(appContext)
  - En saveGameRecord(): agregar ratingRepository.recordGame(base)

PASO 5 — Fusionar RatingPanel.kt (reemplazar por el nuevo con estados/σ/techo/global)

PASO 6 — Ejecutar sync-ratings.js para regenerar config_hash

================================================================================
5. NOTAS
================================================================================
• El APK v1.0.97 está compilado y listo para instalarse en el móvil vía ADB.
• La versión pública firmada está en GitHub Actions (secrets necesarios para keystore).
• Este README se ELIMINA una vez fusionado todo con la otra versión.
## Versión 1.0.142 (2026-12-15)

- **Tag:** `v1.0.142`
- **Release:** [B-Chess Desktop v1.0.142](https://github.com/ElalChico/B-Chess/releases/tag/v1.0.142)
- **APK:** [B-Chess-1.0.142.apk](https://github.com/ElalChico/B-Chess/releases/download/v1.0.142/B-Chess-1.0.142.apk)
- **Enlace estable:** `https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk`
- **Enlace versión:** `https://github.com/ElalChico/B-Chess/releases/download/v1.0.142/B-Chess-1.0.142.apk`
- **Notas:** Todas las mejoras de UI, corrección de compilación y nueva versión estable.
## Versión 1.0.144 (2026-12-16)

- **Tag:** `v1.0.144`
- **Release:** [B-Chess Desktop v1.0.144 (stable)](https://github.com/ElalChico/B-Chess/releases/tag/v1.0.144)
- **APK:** [B-Chess-1.0.144.apk](https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-1.0.144.apk)
- **Enlace estable:** `https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk`
- **Enlace versión:** `https://github.com/ElalChico/B-Chess/releases/download/v1.0.144/B-Chess-1.0.144.apk`
- **Notas:** `formatClock()` siempre en minutos:segundos; tablero grande en tablet en ReplayScreen; pantalla encendida durante reproducción PGN; settings scrollable; botones de volver solo si partida anterior finalizó.
================================================================================