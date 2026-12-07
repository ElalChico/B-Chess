# B-Chess 1.0.109 - Release Notes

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

Descargar `B-Chess-1.0.109.apk` desde
[Releases](https://github.com/S4moth/B-Chess/releases/latest) e instalar.

Actualización desde 1.0.108: `adb install -r B-Chess-1.0.109.apk`
(conserva los datos por la misma firma).

Requisitos: Android 8.0 (API 26) o superior.
