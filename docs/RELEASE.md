# B-Chess (APK nativa) — Memoria de implementación y playbook de release

> Este documento es la memoria operativa permanente del repo. Léelo antes de publicar
> una versión o de tocar firma/CI/update. Escrito el 2026-12-11 tras la release v1.0.136.

## 1. Qué hay en este repo

- App **nativa Android (Kotlin)**, `applicationId: com.bchess.android`.
- Repo GitHub: `ElalChico/B-Chess`. Releases con APK firmado + `update.json` (GitHub Pages).
- Motores: Stockfish empaquetado + Lichess Cloud/Tablebase/Aperturas (gating por modo de motor).
- La **APK tablet** (`com.bchess.desktop`, wrapper Capacitor de la web) **no** vive aquí:
  vive en `ElalChico/B-Chess-Desktop` (carpeta `tablet-apk/`). No confundir.

## 2. Firma (CRÍTICO — nunca cambiar la clave)

- La firma de release usa **`keystore/bchess-release.jks` + `keystore.properties`**.
- En CI, ambos llegan vía **secrets del repo** (decodificados en el workflow):
  - `BCHESS_ANDROID_KEYSTORE_BASE64` → `keystore/bchess-release.jks`
  - `BCHESS_ANDROID_KEYSTORE_PROPERTIES_BASE64` → `keystore.properties`
- Certificado actual (verificado idéntico en v1.0.135 y v1.0.136, 2026-12-11):
  **SHA-256 `51942381b8c8631402d517597bf63bd5f10f23cc37a001891d5702828439aee7`**
  (SHA-1 `52a865fee35e59ed561394e29f92107c86cee1f7`).
- **Si la clave cambia, Android NO actualiza in-place** (obliga a desinstalar).
  Prohibido regenerar el keystore o tocar `signingConfigs` sin plan de migración
  aprobado por el dueño. Las contraseñas NUNCA se escriben en el repo ni en docs
  (solo en `keystore.properties` local / secrets de CI).

## 3. Versionado (automático desde el tag)

- `versionName`/`versionCode` se **derivan** de la propiedad Gradle `bchessVersion`
  en `app/build.gradle.kts`: `versionCode = major*1_000_000 + minor*1_000 + patch`.
  Ej.: v1.0.136 → versionCode 1000136. **No editar versiones a mano en el gradle.**
- El CI pasa `-PbchessVersion=<tag sin la v>`. En local, pásala tú explícitamente.

## 4. Procedimiento de release (paso a paso)

1. (Opcional) Añade `RELEASE_NOTES_X.Y.Z.md` en la raíz con las novedades.
2. Crea la release **publicada** con tag `vX.Y.Z` apuntando a `main`
   (`gh release create vX.Y.Z --target main --title ... --notes-file ...`).
   Publicarla dispara el workflow **`release: [published]`**.
3. ⚠️ **Espera ~4–5 minutos a que termine el run** «B-Chess Android release»
   (`gh run list --repo ElalChico/B-Chess --limit 5`).
   Mientras corre, la release se ve **sin APK**: es normal, NO es un fallo.
   (Incidente 2026-12-11: un agente declaró "sin APK / sin CI" mirando a mitad del run.)
4. Al terminar en verde, la release debe tener exactamente:
   - `B-Chess-X.Y.Z.apk` (firmado, universal) · `B-Chess-latest.apk` (alias estable, mismo archivo)
   - `Stockfish-sf_19-source.tar.gz` (fuente GPL)
5. El workflow publica **`update.json`** en `main` (lo sirve GitHub Pages). **No editarlo
   a mano**: lo sobrescribe el CI en cada release. Contenido esperado:
   `{format:1, version, apkUrl, size, sha256, notes, prerelease:false, publishedAt}`
   donde `sha256` = hash del APK de la release.
6. Verificación global obligatoria antes de cerrar:
   `node "C:\Users\elalc\.config\opencode\scripts\verify-release.mjs" --repo ElalChico/B-Chess --version X.Y.Z --manifest-url https://elalchico.github.io/B-Chess/update.json --asset B-Chess-X.Y.Z.apk --prev-version <anterior>`
   Debe salir **0 fallos**.
7. Firma: si hay duda, descarga la APK de la release y compara el certificado con `apksigner verify --print-certs` (debe coincidir con el SHA-256 de §2).

### Alternativa manual (workflow_dispatch)

`gh workflow run bchess-release.yml --ref main -f version=X.Y.Z [-f tag=vX.Y.Z]`
Útil para recompilar sin republicar. Los assets se suben a la release indicada.

## 5. Build local (fallback sin CI)

Requisitos: JDK 17 + Android SDK 34 + `keystore.properties` presente (desde
`keystore.properties.example`, **no versionado**).

```bash
./gradlew :app:assembleRelease -PbchessVersion=X.Y.Z
# → app/build/outputs/apk/release/app-release.apk
# Renombrar a B-Chess-X.Y.Z.apk (+ alias B-Chess-latest.apk) y subir con:
gh release upload vX.Y.Z B-Chess-X.Y.Z.apk B-Chess-latest.apk --clobber
# Actualizar update.json a mano SOLO si el CI está caído (mismo formato, sha256 real).
```

Preferir siempre el CI (firma idéntica garantizada por los mismos secrets).

## 6. Incidente 2026-12-11 (lección registrada)

Un agente anterior publicó la v1.0.136 y, al comprobarla **antes** de que terminara
el workflow (~4,5 min), concluyó erróneamente: "sin APK, sin CI, sin keystore".
Realidad verificada después: CI en verde, APKs firmadas subidas `21:58Z`, `update.json`
válido con sha256 coincidente. **Regla: nunca declarar una release rota hasta que el
run `B-Chess Android release` haya completado.**

## 7. Premove en este repo (fixes del 2026-12-11, commit `e208eed`)

- `ChessEngine.premoveMovesFor(color, sq)`: destinos por **patrón** (sin filtro de
  jaque/clavada), en `app/.../core/ChessEngine.kt` y en `compose-web/.../commonMain/ChessEngine.kt`.
- `PracticeScreen` y `GameViewModel`: encolan por patrón; en mi turno **recalculan**
  los destinos frescos antes de mover (carrera turno/rival).
- Preferencia `premoveCancelPartial` («Cancelar solo la jugada imposible»): cableada en
  ambas pantallas y en Ajustes (`SettingsScreen`).
- `PremoveExecutor` **sin cambios** (semántica deliberada: un premove que resuelve el
  jaque se ejecuta; cubierto por `PremoveExecutorTest` / `ChessEngineInCheckTest`).
- Detalle completo de la causa original (bug de rayas "cellAt" en Desktop) en
  `temp- revisar.md` (raíz de este repo).

## 8. Política de releases del dueño (dos ranuras)

- Se conservan **dos** releases: la **estable** (correcciones probadas; título con
  `(stable)` + tag alias `stable`) y la **nueva** (`Latest`).
- Al promover una versión nueva a estable: su título pasa a `(stable)`, el tag `stable`
  se mueve a su commit, y la anterior estable se borra en la siguiente publicación.
- En este repo hay histórico largo (1.0.118…1.0.136): **podarlo requiere orden explícita
  del dueño**; no hacerlo en silencio. Referencia de implementación:
  `ElalChico/B-Chess-Desktop` → `scripts/publish-release.js`.
