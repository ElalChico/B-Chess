# AGENTS.md — B-Chess (APK Android)

<!-- encoding-allow-mojibake-examples -->

Reglas permanentes para cualquier agente que trabaje en este repositorio.
La versión global está en `C:\Users\elalc\.config\opencode\AGENTS.md` y aplica
a **todas** las apps; aquí se concreta lo específico de B-Chess.

## 1. Encoding UTF-8 (obligatorio)

Una conversión automática `UTF-8 → Windows-1252 → UTF-8` ya destruyó texto de
forma irreversible en este proyecto (acentos, `…`, `→`, `·`, `♔`, `∞` → `âˆž`).

**Antes de cualquier `git commit`, build o publicación**, ejecutar:

```bash
node "D:\archivos\elalc_backup_priority\B-Chess-Desktop\scripts\verify-encoding.js" "D:\archivos\elalc_backup_priority\B-Chess"
```

- Cubre ficheros de texto (`.md`, `.js`, `.json`, `.yml`…). Para Kotlin usar
  además el verificador propio o revisar que no haya `Ã³`, `Â·`, `âˆž`, `U+FFFD`.
- Si falla: **no publicar**. Restaurar desde el último commit con contenido
  íntegro y re-aplicar la reparación **una sola vez** con Windows-1252 (CP1252),
  nunca ISO-8859-1, nunca conversiones encadenadas.
- Al escribir desde PowerShell: `[System.IO.File]::WriteAllText()` /
  `WriteAllBytes()` con UTF-8 explícito. **Nunca** `Out-File`, `>` ni `Set-Content`.
- La herramienta `edit`/`write` de OpenCode escribe UTF-8 correcto: usarla en
  lugar de scripts de PowerShell para editar texto.

## 2. Publicación de releases (obligatorio)

El workflow `.github/workflows/bchess-release.yml` **solo** se dispara con
`event: release, types: [published]`. **Subir el código no publica nada.**

Procedimiento completo al cambiar la versión (`gradle.properties:bchessVersion`):

1. `git push origin main`
2. Crear el tag: `git tag -a v<VERSION> -m "B-Chess v<VERSION>"` + `git push origin v<VERSION>`
3. Crear la release (**con `--target <branch>`, nunca `--target <tag>`**):
   `gh release create v<VERSION> --title "B-Chess v<VERSION>" --notes-file RELEASE_NOTES.md --target main --verify-tag`
4. Esperar al CI (`gh run watch <run-id> --exit-status`): compila el APK firmado,
   lo adjunta a la release y publica `update.json` en `main` (y en GitHub Pages).
5. **Validar la publicación** con el script global:

```bash
node "C:\Users\elalc\.config\opencode\scripts\verify-release.mjs" \
  --repo ElalChico/B-Chess \
  --version <VERSION> \
  --manifest-url https://elalchico.github.io/B-Chess/update.json \
  --asset B-Chess-<VERSION>.apk \
  --code-dir "D:\archivos\elalc_backup_priority\B-Chess"
```

Sale con código 1 si algo no cuadra: **no dar la publicación por buena** hasta
que salga con 0.

## 3. Reglas del repositorio

- **El owner real de GitHub es `ElalChico`**. `S4moth` es la marca del autor, no
  un usuario de GitHub: cualquier URL con `github.com/S4moth`, `s4moth.github.io`
  o `api.github.com/repos/S4moth` está **rota** (404). No reintroducirlas.
- El canal de actualización tiene **dos orígenes** (`UpdateManager.manifestUrls`):
  GitHub Pages y `raw.githubusercontent.com/.../main/update.json`. Si se cambia uno,
  hay que cambiar los dos y volver a validar.
  - Se consultan **los dos** y gana el que anuncie la **versión más alta**: si
    Pages va atrasado (su CDN cachea unos minutos) y `raw` ya tiene la nueva,
    la app la ve igualmente. No basta con quedarse con el primero que responde.
  - Al abrir la app se **revalida** (el ETag hace que un 304 no descargue
    nada), para que una versión recién publicada se detecte en el primer
    arranque. La caché de 15 min solo se usa para comprobaciones en segundo plano.
- `update.json` lo escribe el CI en `main`: **no editarlo a mano**.
- Los enlaces de descarga del README son parte del producto: deben apuntar a
  `ElalChico/B-Chess` y devolver 200.
- **Botones de descarga obligatorios**: cada release debe poder instalarse desde
  la propia app y desde el README. Enlaces canónicos:
  - directo estable (no se toca nunca):
    `https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk`
    (el CI sube ese alias sin versión en cada release).
  - directo con versión (se actualiza en cada release):
    `.../releases/download/v<VERSION>/B-Chess-<VERSION>.apk`
  - página de la release (estable): `.../releases/latest`
  - release concreta: `.../releases/tag/v<VERSION>`
  Comprobar con `curl -L -r 0-255 -o NUL -w "%{http_code} %{content_type}"` que
  devuelven 200/206 y `application/vnd.android.package-archive`.
- `IMPLEMENTACION_ELO.md` y `README-FUSION.md` son documentos de trabajo: **no
  incluirlos en commits** salvo indicación expresa.
- La firma de release es la misma en todas las versiones
  (`SHA-256: 51942381…8439aee7`): nunca cambiar el keystore, o si se cambia,
  obligaría a desinstalar la app.

## 4. Memoria operativa completa (leer antes de publicar)

- **Playbook de release + firma + CI + incidente 1.0.136:** `docs/RELEASE.md`.
  Es la fuente operativa: secrets, procedimiento, verificación y lecciones.
- **Bugs de premove corregidos (patrón al encolar, carrera al soltar, modo parcial):**
  `temp- revisar.md` (raíz). Fixes ya en `main` (commit `e208eed`); **no revertir**
  el gate de encolado a legalidad completa.
- **Estado verificado 2026-12-11:** `v1.0.136` publicada **con APK firmada por CI**
  (assets presentes, `update.json` válido, firma idéntica a v1.0.135). Nunca declarar
  "sin APK" sin esperar a que el run `B-Chess Android release` termine (~4,5 min).
- **Memorias globales del usuario** (avisos de captura, política de dos ranuras
  estable+nueva, no cambiar la identidad de firma): `C:\Users\elalc\.config\opencode\memories.md`.
