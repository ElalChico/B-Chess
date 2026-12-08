# B-Chess 1.0.116 - Release Notes

## Correcciones

**🐛 En jaque no te dejaba capturar a la pieza que da jaque (con premove activado)**

- Con el modo **premove** activado, todos los toques —incluso en tu turno—
  pasaban por la cola de premove. Estando en jaque, el ejecutor descartaba la
  jugada **sin comprobar si resolvía el jaque**: la pieza "no se dejaba mover"
  y no había ningún aviso.
- Ahora, **en tu turno los toques siempre son jugada normal**; la cola de
  premove solo actúa fuera de tu turno.
- Además, un premove que **captura al atacante o bloquea el jaque se ejecuta**;
  solo se descarta el que de verdad es ilegal.
- La copia del ejecutor de `compose-web` recibe el mismo arreglo.
- Tests nuevos: regresión de la posición exacta reportada (caballo en c2,
  jaque, Qxc2 legal y ejecutable), 3 tests nuevos y actualización de la suite
  de premoves.

---

### Historial anterior (1.0.115)

## Mejoras

**🎨 Conexiones: el diseño correcto, el actual del Desktop**

- Rediseño de la pantalla de **Conexiones** alineado con la versión **actual**
  del B-Chess Desktop (antes se basó en una versión anterior del tema).
- **Selector de modo de transporte** (Bluetooth / P2P / Red local) con tiles
  que se encienden en verde cuando están activos, igual que el selector
  P2P/LAN del escritorio.
- Las acciones ahora son **baldosas cuadradas** con icono verde, al estilo de
  las tarjetas "Crear sala / Unirme" del Desktop (2 columnas).
- Estado de la conexión con **píldoras con punto brillante** (red en vivo,
  anfitrión/invitado, partida en curso / en sala).
- El dorado `#CFA64F` queda reservado para el CTA principal; el verde
  `#2FD36F`/`#6FAE8F` marca todo lo relacionado con la conectividad.
- Al conectar, las acciones del modo elegido cambian al instante.

---

### Historial anterior (1.0.114)

## Mejoras

**⚡ Velocidad de respuesta del motor seleccionable**

- Nueva opción **"Velocidad de respuesta"** para Stockfish con 4 niveles:
  - **Instantáneo** (~0,2 s; el motor responde al instante)
  - **Rápido** (la mitad del tiempo de cálculo habitual)
  - **Normal** (equilibrado, por defecto; comportamiento actual)
  - **Lento** (el doble de tiempo de cálculo; piensa más a fondo, tope 45 s)
- Disponible en **Práctica** (setup de la partida, junto a la fuerza) y en
  **Ajustes ▸ Stockfish (Práctica)**. También se muestra en la cabecera de la
  partida junto al nivel y el reloj.
- La velocidad escala solo el presupuesto de tiempo del motor; la fuerza
  (profundidad y ruido) sigue controlada por el nivel. Los cambios surten
  efecto al instante, incluso en mitad de una partida.
- La preferencia se guarda como `ai_speed` (compatibilidad con instalaciones
  anteriores) y se incluye ahora en la **copia de seguridad**.
- Tests nuevos: escalado del presupuesto por velocidad, orden
  instantáneo < rápido < normal < lento y validación de valores.

**🎨 Botones de Conexiones rediseño (tema B-Chess Desktop)**

- La pantalla de **Conexiones** adopta el tema del escritorio: fondo negro
  puro, paneles casi negros (`#101012`), bordes finos (`#1D1E21`), acento
  dorado (`#CFA64F`), iconos en "baldosa" y esquinas cerradas.
- **Crear partida Bluetooth** y **Volver a la partida / Configurar partida**:
  botón primario dorado estilo Desktop.
- **Unirse a un móvil**, **Peer-to-Peer**, **Red local** y los botones de
  torneo: tarjetas negras con filas separadas por líneas finas e icono dorado.
- **Finalizar conexión**: botón de peligro estilo Desktop (borde rojizo, texto
  salmón).
- El diálogo de "Crear torneo" también sigue el nuevo estilo.

---

### Historial anterior (1.0.113)

## Mejoras

**⚡ La actualización se detecta AL INSTANTE al abrir la app**

- Al abrir la app, el manifiesto se **revalida contra la red** en lugar de
  usar la copia local en caché. Con el `ETag` de por medio, un "no ha
  cambiado" responde `304` sin descargar nada: es una petición mínima, pero
  una versión recién publicada se ve **en el primer arranque**, sin esperar a
  que caduque la caché de 15 minutos.
- Los **dos orígenes** del manifiesto se consultan **los dos** y gana el que
  anuncie la **versión más alta**. Antes se ganaba el primero que respondiera:
  si GitHub Pages iba atrasado (su CDN cachea unos minutos) y
  `raw.githubusercontent.com` ya tenía la versión nueva, la app se quedaba con
  la vieja. Ahora da igual el orden: siempre se ve la más reciente.
- Cada origen guarda además su propia copia del manifiesto, para que un `304`
  de un origen no dependa del estado del otro.

## Correcciones

- `IMPLEMENTACION_ELO.md`: enlace de la release v1.0.96 corregido (era 404).
- Las notas de las releases antiguas ya no incluyen URLs del owner
  inexistente: se describen como menciones de texto, no como enlaces que
  parezcan pulsables.

## Documentación

- `AGENTS.md`: sección con los **botones de descarga obligatorios** y sus
  enlaces canónicos (alias estable, con versión, página de release).
- Regla global de OpenCode ampliada: toda app que distribuya un APK/EXE debe
  tener botones de descarga visibles y verificados en cada release, un alias
  estable que no se rompa, y el **binario real** detrás del enlace (comprobando
  la cabecera `MZ`/`PK`, no solo el HTTP 200).

---

### Historial anterior (1.0.112)

## Mejoras

**⬇️ Botones de descarga en la app**

- La tarjeta del desarrollador (Inicio ▸ tarjeta "Creado por S4moth") tiene ahora
  un botón **"Descargas ↗"** que abre la última release, donde están el APK y
  los demás archivos.
- El diálogo **"Acerca de este desarrollador"** incluye un botón ancho
  **"⬇ Descargar la última versión"**.
- La app incluye además el enlace directo al APK (`B-Chess-latest.apk`), que
  apunta siempre a la versión más reciente sin depender del navegador.

**🔗 Alias estable de descarga (`B-Chess-latest.apk`)**

- El CI publica, además del APK con versión, un **alias sin versión**
  (`B-Chess-latest.apk`). El botón de descarga del README y de la app apuntan a
  ese alias, así que **no hay que actualizar ningún enlace al publicar una
  versión nueva**: no se pueden romper.
- Cada release conserva además su enlace con versión exacta
  (`B-Chess-1.0.112.apk`) y el enlace a la página de la release.

## Correcciones

- **Badge del README arreglado**: apuntaba a `img.shields.io/.../S4moth/B-Chess`
  (un usuario de GitHub que no existe → "repo not found"). Ahora apunta al
  owner real `ElalChico/B-Chess`.
- README: tabla **"Descarga directa"** con los botones reales (APK directo,
  APK con versión, página de releases, instalador de Desktop).
- Enlaces de perfil/avatar del resumen PDF (`generar_resumen_pdf.py`):
  `github.com/S4moth` → `github.com/ElalChico`.

---

### Historial anterior (1.0.111)

## Correcciones

**🛡️ Canal de actualización con doble origen y diagnóstico visible**

- El manifiesto de actualización se consulta ahora en **dos orígenes
  independientes**, por orden:
  1. `https://elalchico.github.io/B-Chess/update.json` (GitHub Pages, CDN)
  2. `https://raw.githubusercontent.com/ElalChico/B-Chess/main/update.json`
     (el CI escribe ese mismo fichero en `main`)
- Si el primero no responde (404, caída del host, cambio de owner), la app usa
  el segundo. Antes dependía de **un único host**: si ese host devolvía 404, la
  app se quedaba **sin actualizaciones** sin avisar.
- El ETag se cachea **por origen**, así que cada URL mantiene su propia caché.
- **Diagnóstico en Ajustes ▸ Actualización**: nueva fila **"Canal de
  actualización"** que muestra el host que respondió (`✓`) o, si ninguno lo
  hizo, el motivo de cada fallo (`HTTP 404`, etc.). Si el canal vuelve a
  romperse, se ve al instante sin necesidad de logs ni de debugger.
- Los mensajes de error ahora indican también el origen que falló.

## Documentación

- `AGENTS.md` nuevo en el repositorio: reglas permanentes de encoding y de
  publicación de releases (crear la release, esperar al CI y validar con el
  script de verificación) para que el problema no se repita.
- README: enlaces de descarga corregidos al repositorio real, botón global
  documentado y aviso sobre el fix del auto-actualizador.
- Nota: la v1.0.110 sigue siendo válida; esta v1.0.111 añade el doble origen
  del manifiesto y el diagnóstico del canal.

---

### Historial anterior (1.0.110)

## Correcciones

**🐛 El auto-actualizador estaba apuntando a un repositorio inexistente**

- `UpdateManager` consultaba el manifiesto en el host `s4moth.github.io`
  (un usuario de GitHub que no existe) y la API de releases del owner
  `S4moth` (también inexistente). Ambas URLs devolvían **404**, así que la app
  **nunca detectaba ni proponía ninguna actualización** (era el motivo por el que un
  móvil con la v1.0.109 no recibía avisos, aunque la v1.0.110 ya estuviera publicada).
- Ahora apunta al repositorio real: manifiesto en
  `https://elalchico.github.io/B-Chess/update.json` y API en
  `https://api.github.com/repos/ElalChico/B-Chess/releases`.
- También se corrigen los enlaces de perfil/avatar/proyecto hermano
  (`GitHubProfile`, `DeveloperAvatarCache`) y los enlaces de descarga del README,
  que apuntaban al mismo usuario inexistente (avatar roto y descargas a 404).
- **Nota:** las versiones anteriores a la 1.0.110 siguen con la URL rota en su
  código, por lo que **esta versión hay que instalarla a mano una vez**
  (descargar el APK de la release). A partir de aquí el auto-actualizador
  funciona con normalidad.

**🔧 Motor de ajedrez: fuerza real en nivel máximo**

- **Android (minimax Kotlin)**: `depthFor(100%)` sube de 6 → **8**; presupuesto de tiempo en 100%: 4.5s → **10s**. La curva de profundidad ahora es 1/2/3/4/5/6/7/8 por tramos 0-15/27/40/55/70/85/95/100. Test actualizado (`LocalChessEngineStrengthTest`).
- **Desktop (Stockfish WASM)**: dificultades 8-10 usan **solo `movetime`** (sin límite de depth). Tiempos reales: diff 8 = 4.6s, diff 9 = 11.1s, diff 10 = **26.6s**. `UCI_LimitStrength + UCI_Elo + Skill Level` ya limitan la fuerza internamente; Stockfish usa todo el tiempo para buscar lo más profundo posible.

## Nuevas características

**🎯 Botón global "Volver a la partida"**

- Overlay flotante **global** en `MainActivity`: aparece sobre cualquier pantalla
  (Inicio, Ajustes, Perfil, Conexiones…) mientras hay una partida en curso y
  devuelve al usuario a ella con un toque.
- Detecta los dos casos: partida contra **Stockfish** (vuelve a Práctica) y partida
  contra **otro dispositivo** por Bluetooth/P2P/LAN (vuelve al tablero en grande).
- No se muestra cuando ya estás en la pantalla de la partida, y solo ocupa su
  propia superficie: no bloquea los toques del resto de la interfaz.
- La partida contra Stockfish solo se ofrece mientras su pantalla sigue montada
  (Práctica o Ajustes), porque al cerrarla ya no hay partida a la que volver.

## Cambios internos

- `gradle.properties`: `bchessVersion=1.0.110`
- `LocalChessEngine.kt`: profundidad y presupuesto de tiempo escalados para minimax puro
- `engine.js` (Desktop): `thinkTimeMs` exponencial en 8-10 + `go movetime` sin límite depth
- `UpdateManager.kt`, `GitHubProfile.kt`, `DeveloperAvatarCache.kt`: URLs del repositorio real
- `MainActivity.kt`: overlay global "Volver a la partida" (`BackToGameButton`)
- `README.md`: enlaces de descarga corregidos, botón global documentado y aviso sobre el fix del auto-actualizador

---

### Historial anterior (1.0.109)

## Nuevas características

**📡 Transmisión en directo y espectador (protocolo B3)**

- Nuevo canal de transmisión **independiente de la partida**: no interfiere con el
  juego, el reloj ni el motor.
- Protocolo **B3** compartido por APK, EXE y Web: un JSON por línea con
  discriminador `type` (`start`, `move`, `clock`, `snapshot`, `end`, `join`,
  `joinAck`, `leave`, `status`, `ping`, `pong`, `error`).
- **Emisor en el APK**: Partida ▸ *Transmitir partida* → URL del relay, código de
  transmisión, contraseña y token opcionales. Insignia **EN VIVO · N espectadores**.
- **Emisor en B-Chess Desktop**: panel de transmisión inyectado en la interfaz,
  insignia *EN VIVO* y contador de espectadores.
- **Espectador en el APK**: se une a un stream existente; el tablero y los relojes
  pasan a solo lectura y reproducen la partida remota.
- **Espectador en el EXE** (visor web incrustado) y **espectador web** standalone
  en `http://<relay>:5892/spectator?stream=<CÓDIGO>`.
- **Relay B3 sin dependencias** (RFC 6455 implementado a mano), incluido en el
  escritorio y ejecutable por separado con `node relay-server.js` (puerto 5892).
- **Espectador de ScreenCutRelay**: B-Chess puede ver y transmitir a la vez las
  partidas de ScreenCutRelay (scrcpy + OCR → PGN). Como ScreenCutRelay solo
  reconoce PGN, se reconstruye el tablero **reproduciendo la lista de jugadas SAN**
  sobre la posición inicial.
- **Visor web de ScreenCutRelay**: modo directo por HTTP (`/get_data`) y modo
  Firebase, ambos con reconstrucción del tablero desde PGN.
- `network_security_config.xml` + `usesCleartextTraffic`: permite `ws://` y
  `http://` en LAN (antes el APK bloqueaba el relay local y el visor).
- Núcleo compartido nuevo (`shared-core/`) con el contrato B3 canónico en Kotlin
  (`BroadcastProtocol`, `BroadcastManager`, `BroadcastModels`) y sus tests.

## Correcciones y mejoras

- **Relay**: los espectadores que entraban **antes** que el emisor se quedaban
  colgados en `pending` y nunca recibían el `joinAck`. Ahora el relay reenvía las
  peticiones pendientes al llegar el emisor.
- **Parser SAN en el motor del APK** (`ChessEngine.applySan` / `parseSan`):
  soporta capturas, enroques, promociones, captura al paso, desambiguación por
  columna y fila, y marcadores `+` `#` `!` `?`.
- Tests nuevos: `ChessSanTest` (intérprete SAN) y `BroadcastManagerTest`
  (emisor/espectador del protocolo B3).
- Verificación de encoding UTF-8 de todo el repositorio antes de compilar y
  publicar (detecta `U+FFFD`, mojibake y UTF-8 inválido).

## Topologías verificadas

`APK ↔ APK` · `APK → Web` · `APK → EXE` · `EXE ↔ EXE` · `EXE → APK` · `EXE → Web` ·
`ScreenCutRelay → APK/EXE/Web`

## Instalación

- **Descarga directa (última versión, siempre actualizada):**
  [`B-Chess-latest.apk`](https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk)
- **Descarga de esta versión exacta:**
  [`B-Chess-1.0.116.apk`](https://github.com/ElalChico/B-Chess/releases/download/v1.0.116/B-Chess-1.0.116.apk)
- **Página de la release (todos los archivos):**
  [releases/latest](https://github.com/ElalChico/B-Chess/releases/latest)

Actualización desde 1.0.111 o superior: `adb install -r B-Chess-1.0.116.apk`
(conserva los datos por la misma firma).

Requisitos: Android 8.0 (API 26) o superior.