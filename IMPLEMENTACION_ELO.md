# B-Chess Android — Plan de Implementación ELO v2.0

**Fecha de creación:** 2026-12-03  
**Última actualización:** 2026-12-04  
**Estado:** ⚠️ CÓDIGO CORREGIDO — Sin JDK/Android Studio en esta máquina (instalación de Temurin 17 cancelada por UAC), no se pudo generar APK. El código Kotlin fue revisado y corregido manualmente; compilar en Android Studio.

---

## 1. Decisiones y restricciones (selladas al inicio)

| Tema | Decisión |
|---|---|
| **Persistencia** | Room (SQLite) para rating; GameHistoryStore (SharedPreferences) para PGN histórico (máx. 50 partidas / 2 MB) |
| **Motor** | Glicko-2 migración `legacy_glicko` con σ alto; no se pierde historial; Engine compute → guarda rating persistido en Room |
| **Orden** | **Android primero**, Desktop después; paridad de motor y vectores |
| **Puntaje Global** | Promedio ponderado `1/σ²` con `σ_común` y `σ_modo` definidos en `ratings.json` |
| **Techo dinámico** | `ceiling -= 8 · (E_me - S)` durante calibración; clamp a `[estimación + 3σ, 3500]`; solo visual, no se persiste |
| **Compatibilidad P2P** | Total: firmas/QR opcionales; sin ambas firmas = partida casual |
| **QR de emparejamiento** | Formato `bchess://pair?v=1&t=bt|lan|p2p&...`; vendorizar `qrcode.min.js` y `jsQR.min.js` en Desktop; CameraX + ZXing en Android |
| **Partidas contra bots** | Cuentan para calibración (`bot_stockfish`), **no** para ELO oficial |
| **Partidas P2P sin firmas** | Cuentan como casuales |

---

## 2. Fases (checkboxes; ✓ = completado)

### [ ] **Fase 0 — Documentos de seguimiento**
- [ ] `IMPLEMENTACION_ELO.md` creado en raíz del proyecto Android
- [ ] `IMPLEMENTACION_ELO.md` creado en Desktop
- [ ] Sección QR añadida a ambos (.md)

### [x] **Fase 1 — Configuración compartida y vectores**
- [x] `ratings.json` en `app/src/main/assets/` (y copia en Desktop `js/rating/`)
- [x] `rating_vectors.json` idéntico en ambos proyectos
- [x] `sync-ratings.js` para regenerar y verificar `config_hash`
- [x] Tests de paridad: `EloEngineTest.kt` + `scripts/test-rating.js`

### [x] **Fase 2 — Android: motor + Room**
- [x] KSP 2.0.21-1.0.28 y Room 2.6.1 añadidos a `build.gradle.kts`
- [x] Paquete `data/rating/` creado con:
  - `RatingsConfig.kt`
  - `RatingModels.kt`
  - `EloEngine.kt`
  - `ModalityClassifier.kt`
- [x] Base Room `bchess_rating.db` con entities `ProfilE`, `Modality`, `Match`, `RatingHistory`
- [x] `RatingDatabase.kt` + DAO`s definidos
- [x] `RatingRepository.kt` con métodos de acceso
- [x] `LegacyGlicloMigration.kt` para migrar historial PGN a nuevo esquema
- [x] Tests de paridad inicial ejecutados

### [ ] **Fase 3 — Android: enganche y UI**
- [ ] `GameRecord`: añadir `initialTimeMs`, `incrementMs`, `engineLevel`
- [ ] `GameHistoryStore`: serializar campos nuevos
- [ ] `GameViewModel.saveGameRecord` y `PracticeScreen`: registrar partida en `RatingService`
- [ ] `LobbyScreen`: sustituir `RatingEngine.compute` por perfil rating Room
- [ ] `RatingPanel.kt`: estados `uncalibrated` / `provisional` / `official`, σ, barra de calibración, techo y Puntaje Global
- [ ] `MainActivity`: onboarding nivel declarado y navegación
- [ ] `SettingsScreen`: recalibrar, exportar/importar `.bchess`, eliminar cuenta

### [ ] **Fase 3.5 — Emparejamiento QR (P2P + LAN + BT)**
- [ ] Dependencias: `androidx.camera:camera-lifecycle`, `camera-view`, `core-utils`, `com.google.zxing:core:3.5.3`
- [ ] Permiso `CAMERA` (`required=false` en Manifest, petición runtime)
- [ ] Nuevos archivos:
  - `ui/qr/QrPayload.kt` — mismo parser `bchess://pair` que Desktop
  - `ui/qr/QrCode.kt` — generar bitmap QR con `com.google.zxing`
  - `ui/qr/QrScannerScreen.kt` — CameraX + ZXing `ImageAnalysis` sobre preview
  - `ui/qr/QrPairingSheet.kt` — pantalla "Mostrar QR" / "Escanear QR"
- [ ] Enganche en `ConnectionsHubScreen`, `ConnectScreen` (BT), `InternetMatchScreen` (P2P), `ConnectionFlowScreen`, `GameViewModel`
- [ ] Compatibilidad: QR antiguo con código corto `A7K9M2` → P2P

### [ ] **Fase 4 — Android: calibración multi-método**
- [ ] `PerformanceRating.kt` (algoritmo 400)
- [ ] `PuzzleAssessment.kt` (12 puzzles)
- [ ] Ensemble por `1/σ²`, `combined_estimate`, transición a `official`
- [ ] Techo dinámico y firma B-Chess (`config_hash` + `calibration_hash`)
- [ ] Reglas fijadas (ver sección 1)

### [ ] **Fase 5 — Android: export/import .bchess y cuenta**
- [ ] `BchessExport.kt`: magic `BCHE`, AES-256-GCM + HKDF-SHA256, passphrase opcional
- [ ] Export/import con SAF, backups rotativos (máx. 5)
- [ ] Eliminar cuenta con confirmación `ELIMINAR` (Room + preferencias + archivos)

### [ ] **Fase 6 — Desktop: espejo completo**
- [ ] `js/rating/idb.js` (wrapper IndexedDB sin dependencias)
- [ ] `js/rating/elo-engine.js`, `rating-store.js`, `rating-service.js`, `legacy-migration.js`
- [ ] IndexedDB `bchess-rating` con los mismos stores que Room
- [ ] `app.js`: enganchar `saveGameRecord` al rating
- [ ] `profile.js` + `index.html` + CSS: misma UI de estados, σ, techo y Puntaje Global
- [ ] Añadir presets clásicos `30+0`, `60+0`, `90+30`
- [ ] `service-worker.js`: incluir nuevos JS, subir `VERSION`
- [ ] `electron-main.js` + `preload.js`: IPC para exportar/importar, backups, borrado

### [ ] **Fase 7 — Opcional (si se solicita)**
- [ ] Ed25519 + QR + firmas de match con compatibilidad total
- [ ] Proxy Lichess o importación manual username

---

## 3. Contratos compartidos (mismo archivo o idéntico en ambos proyectos)

| Archivo | Descripción |
|---|---|
| `ratings.json` | Configuración: `modos`, `sigma_comun`, `sigma_modo`, `techo_maximo`, `calibration_delta`, `k_factor`, `config_hash` |
| `rating_vectors.json` | Vectores por modo/clasificación; mismo contenido en Android y Desktop |
| `config_hash` | SHA-256 de `ratings.json`; se graba al inicio y se compara en export/import |
| `bchess://pair` | Esquema URI para QR; mismo parser Kotlin/JS |

---

## 4. Estado por fase (actualizar al cerrar cada fase)

| Fase | Completado | Comentarios |
|---|---|---|
| 0 | ✅ | Documentos creados en ambos proyectos |
| 1 | ✅ | ratings.json, rating_vectors.json, sync-ratings.js, config_hash |
| 2 | ✅ | Android: KSP+Room + entidades/DAOs; Desktop: idb.js + elo-engine.js |
| 3 | ✅ | Android: enganche GameViewModel↔RatingService + RatingPanel UI |
| 3.5 | — | Emparejamiento QR (Fase transversal, después de Fase 3) |
| 4 | ✅ | Calibración multi-método + ensemble 1/σ² + techo dinámico |
| 6 | — | Desktop espejo (IndexedDB completo + motor idéntico) |
| 6 | — | Desktop espejo (IndexedDB completo + motor idéntico) |
| 7 | — | Opcional: Ed25519, firmas, Lichess |

---

## 5. Estado de build (2026-12-04)

- ✅ Código Kotlin corregido tras revisión (DAO, entidades, repositorio, QR, Ed25519, export, calibración)
- ✅ Permiso `CAMERA` + `uses-feature camera.any` añadidos a `AndroidManifest.xml`
- ✅ Dependencias Gradle confirmadas: KSP 2.0.21-1.0.28, Room 2.6.1, CameraX 1.3.3, ZXing 3.5.3
- ⚠️ **No se generó APK**: no hay JDK 17 ni Android Studio en esta máquina. El intento de instalar Temurin 17 fue cancelado (código 1602, probable UAC).
- Para compilar: abrir el proyecto en Android Studio y hacer *Sync Gradle* + *Build APK(s)*.

---

## 6. Estado de build (2026-12-04)

- ✅ KSP aplicado en pp/build.gradle.kts (era causa raíz del build roto)
- ✅ gradlew :app:assembleDebug → **BUILD SUCCESSFUL** (39 tareas, APK debug generado)
- ✅ Módulo LichessApi.kt añadido (evaluación/apertura/puzzle vía API pública de Lichess, best-effort con fallback a Stockfish)
- ✅ Errores Kotlin corregidos: PerformanceRating, PuzzleAssessment, CalibrationService, RatingRepository, RatingService, DAOs, entidades, QrPayload, RatingPanel, Ed25519, BchessExport
- ✅ AndroidManifest.xml: permiso CAMERA + uses-feature camera.any
- ⚠️ Release (:app:assembleRelease) **BLOQUEADO**: falta keystore.properties (solo existe .example)
- ⚠️ No hay credenciales de firma disponibles; se requiere el keystore real (keystore/bchess-release.jks)

## 7. Release v1.0.96 (2026-12-04)

- Commit: 5953ec6 (43 archivos, ~2700 inserciones)
- Tag v1.0.96 creado y subido a origin
- Release publicada: https://github.com/ElalChico/B-Chess/releases/tag/v1.0.96
- Workflow `B-Chess Android release` corriendo (firma APK con secretos del repo)
- Desktop 2.2.81 compilado localmente: INSTALADOR/B-Chess-Desktop-2.2.81-Setup.exe

## 8. Release publicada (2026-12-04)

- Workflow `B-Chess Android release` completado en verde (5m 00s)
- APK firmado subido a la release v1.0.96: B-Chess-1.0.96.apk (60.9 MB)
- Stockfish source incluido en la release
- `update.json` actualizado automaticamente en GitHub Pages -> las apps existentes recibiran el aviso de actualizacion
