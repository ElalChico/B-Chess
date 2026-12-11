# B-Chess — Ajedrez entre móviles (Bluetooth + Peer-to-Peer)

**Juega al ajedrez entre dos móviles sin servidores, sin cuentas, sin registro.**

Bluetooth (SPP) para partidas presenciales · Peer-to-Peer (WebRTC) para distancia · Motor local de ajedrez.

[![Descargar B-Chess (ESTABLE)](https://img.shields.io/badge/Descargar-ESTABLE_%28recomendada%29-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.135/B-Chess-1.0.135.apk)
[![B-Chess Desktop](https://img.shields.io/badge/Desktop-Windows-2ea043?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/ElalChico/B-Chess-Desktop)
[![B-Chess Web](https://img.shields.io/badge/Web-Navegador-blue?style=for-the-badge&logo=google-chrome&logoColor=white)](https://elalchico.github.io/B-Chess-Desktop/)

> **Instala el APK en Android 8 o superior.** La app se actualiza sola desde GitHub Releases: al iniciar consulta si hay versión nueva y muestra un botón para descargar e instalar, conservando tus partidas, perfil y ajustes (mismo paquete y misma firma de release).

---

## Descargas

> **?No sabes cu?l elegir? Descarga la versión ESTABLE (recomendada).** Es la más segura para casi todo el mundo.

### Android (APK)

| Opción | Cuál elegir? | Descargar |
|---|---|---|
| **✅ ESTABLE (recomendada) v1.0.135** | Para casi todo el mundo. Incluye sonidos corregidos y gestos de retroceso en pantalla completa. | [![Descargar estable v1.0.135](https://img.shields.io/badge/Descargar-ESTABLE_v1.0.135-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.135/B-Chess-1.0.135.apk) |
| **📱 APK Tablet (demo)** | Demo nativo Android optimizado para tablets. **No es la versión completa** (sin Bluetooth nativo, sin P2P remoto). | [![Descargar Tablet](https://img.shields.io/badge/Descargar-Tablet_Demo-34a853?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess-Desktop/releases/latest/download/B-Chess-Desktop-Tablet.apk) |

**Guía rápida**
- **Quiero instalar y que funcione bien** → **ESTABLE v1.0.135** (recomendada).
- **Quiero probar lo nuevo** → **v1.0.135** es la última con las correcciones.
- **Ya tengo B-Chess instalada** → la app te avisará sola cuando haya actualización. También puedes instalar la nueva encima (no pierdes partidas/perfil/ajustes).

- **Quiero la APK Tablet** → Descarga la demo wrapper web empaquetada como APK nativo para tablets. **No es la versión completa**: sin Bluetooth nativo ni conexión P2P remota, pero con interfaz optimizada para grandes pantallas.

<details>
<summary> Opciones (avanzado)

- [📱 APK Tablet demo (alias estable: B-Chess-Desktop-Tablet-latest.apk)](https://github.com/ElalChico/B-Chess-Desktop/releases/latest/download/B-Chess-Desktop-Tablet.apk)
- [✓ última publicada (alias fijo: B-Chess-latest.apk)](https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk)
- [Página release v1.0.135](https://github.com/ElalChico/B-Chess/releases/tag/v1.0.135)
- [Todas las releases](https://github.com/ElalChico/B-Chess/releases)

</details>

### Windows (Desktop)

| Opción | Cuál elegir? | Descargar |
|---|---|---|
| **🖥️ Windows (instalador EXE)** | Para PC con Windows. Versión completa de escritorio. | [![Descargar Windows](https://img.shields.io/badge/Descargar-Windows_.EXE-2ea043?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/ElalChico/B-Chess-Desktop/releases/latest/download/B-Chess-Desktop-Setup.exe) |

<details>
<summary> Opciones (Desktop)

- [Última release de Desktop](https://github.com/ElalChico/B-Chess-Desktop/releases/latest)
- [Repositorio B-Chess-Desktop](https://github.com/ElalChico/B-Chess-Desktop)

</details>

### Web (PWA / demo, sin instalar)

| Opción | Cuál elegir? | Abrir |
|---|---|---|
| **🌐 Web (navegador)** | Para probar sin instalar en PC o móvil. | [![Abrir Web](https://img.shields.io/badge/Abrir-Web-1f6feb?style=for-the-badge&logo=google-chrome&logoColor=white)](https://elalchico.github.io/B-Chess-Desktop/) |
| **🌐 Web para tablet (demo)** | Tablet, pantalla completa. **No es la APK real** (sin Bluetooth nativo). | [![Abrir demo Tablet](https://img.shields.io/badge/Abrir-Demo_Tablet-6f42c1?style=for-the-badge&logo=android&logoColor=white)](https://elalchico.github.io/B-Chess-Desktop/) |

**Compatibilidad:** Android, Desktop y Web usan el **mismo protocolo P2P** y el mismo motor de ajedrez. Puedes jugar entre cualquier combinación: Android ↔ PC, Android ↔ Web, PC ↔ Web.

---

## Formatos: cuál es cuál

Hay cuatro formatos y no son lo mismo:

|  | **APK real (este repo)** | **.EXE completo (Desktop)** | **Web (demo)** | **Web tablet (demo)** |
|---|---|---|---|---|
| Plataforma | Android | Windows | Navegador | Tablet Android |
| Bluetooth presencial | ✅ | — | — | — |
| P2P en línea | ✅ | ✅ | ✅ | ✅ |
| LAN entre PCs | — | ✅ | — | — |
| IA local | ✅ | ✅ | ✅ | ✅ |
| Torneo | — | ✅ | — | — |
| Tienda / skins | — | ✅ | — | — |
| Relay de transmisión local | — | ✅ | — | — |
| Se instala como app | ✅ APK nativa | ✅ programa | Solo pestaña | ✅ PWA / APK demo |
| Actualización | Automática | Automática | Al abrir la página | Al abrir la app |

- **APK real** ← la de este repo, hecha para móvil: Bluetooth sin internet, P2P y motor local optimizado para móvil.
- **.EXE completo** ← el de PC (repo [B-Chess-Desktop](https://github.com/ElalChico/B-Chess-Desktop)): todo, con LAN, relay y Tienda.
- **Web** ← la demo en el navegador: juegas igual, sin instalar; tus datos quedan en el navegador.
- **Web para tablet** ← la demo de escritorio adaptada a tablet: pantalla completa sin barra del navegador, tablero horizontal centrado y táctil. **No es la APK real** (sin Bluetooth nativo): es la web empaquetada para probar en tablet. Su icono y nombre instalados son **“B-Chess Tablet”** para no confundirla con la APK real.

> **En una frase:** en Android de verdad → **APK real** · en PC → **`.EXE` completo** · para probar sin instalar → **web / web-tablet (demo)**. Todos comparten protocolo P2P, PGN, historial y ELO.

---

## Modo Tablet

B-Chess se adapta automáticamente al tamaño de pantalla:

| Orientación | Disposición |
|---|---|
| **Vertical** | Tablero ocupa el ancho, relojes arriba/abajo |
| **Horizontal** | Tablero escalado para llegar a los bordes, relojes y paneles laterales |
| **Modo tablet** | En **Ajustes → Modos de vista → Modo tablet**: fuerza layout horizontal incluso en móviles grandes |

Los relojes se disponen **al costado del tablero** (uno encima del otro) en modo horizontal, evitando que se corten en dispositivos anchos.

---

## Funciones principales

| Categoría | Detalles |
|---|---|
| **Partidas** | Bluetooth, Peer-to-Peer, LAN/IP · Mismo protocolo de mensajes |
| **Torneo** | Varias partidas con puntuación acumulada (solo Bluetooth) |
| **Replay** | Estilo chess.com: navegación paso a paso, auto-play 1x/2x/3x, reloj, coordenadas |
| **Piezas** | 17 conjuntos con vista previa |
| **Tableros** | 7 temas con vista previa |
| **Historial** | Pestañas Historial / Torneos · Estadísticas V/D/E, racha, balance · Minigráfico últimas partidas · Límite 2 MB (auto-purga antiguas) |
| **Guardar partida** | Al terminar, la app **pregunta si guardar** la partida y permite añadir un **comentario/anotación** que se consulta en el historial y en la reproducción |
| **Rotación** | Vertical y horizontal (móvil girado) sin perder la partida: el tablero se adapta y la práctica usa panel lateral en horizontal |
| **Exportar** | PGN / OGN manual desde fin de partida y perfil |
| **Perfil rival** | Foto, estado de datos compartidos (foto/historial/PGN), revisiones a petición |
| **Premove** | Por toque (pieza→casilla) y arrastre, cola ilimitada |
| **Sonidos** | Movimiento, captura, jaque, mate, derrotas, clics de controles y alarmas de reloj |
| **Vibración** | Robusta para Motorola y otros (amplitud explícita) |
| **Volver a la partida** | Botón flotante **global**: si hay una partida en curso (contra Stockfish o contra otro dispositivo), aparece sobre cualquier pantalla (Inicio, Ajustes, Perfil, Conexiones…) y devuelve al usuario a la partida con un toque |
| **ELO v2.0** | Glicko-2 en Room · ELO oficial solo humanos · Bots calibran sin mover ELO · Recalibración ensemble 1/σ² · Estados: Sin calibrar → Provisional → Oficial → Estable → Elite |

---

## Transmisión en directo y espectador (B3)

> B-Chess puede **transmitir la partida en curso** y, a la vez, **ver** la partida remota (incluido **ScreenCutRelay**). El canal de transmisión es independiente: no interfiere con la partida, el reloj ni el motor.

| | |
|---|---|
| **Protocolo** | B3 — un JSON por línea con discriminador `type` (`start`, `move`, `clock`, `snapshot`, `end`, `join`, `joinAck`, `leave`, `status`, `ping`, `pong`, `error`) |
| **Transporte** | WebSocket sin dependencias, endpoint `/broadcast/{código}?role=broadcaster\|spectator` |

### Emitir (APK y EXE)

| Plataforma | Cómo |
|---|---|
| **Android** | Partida ▸ menú **⋮ ▸ Transmitir partida** → rellena **URL del relay**, **código** de transmisión, contraseña y token (opcionales) → *Transmitir*. Aparece la insignia **EN VIVO · N espectadores**. |
| **Windows** | Panel **📡 Transmitir** (inyectado en la interfaz) → *Iniciar* transmisión. La insignia *EN VIVO* aparece junto al reloj. |

### Ver (espectador)

| Plataforma | Cómo |
|---|---|
| **Android** | Partida ▸ **⋮ ▸ Transmitir partida** → pestaña **Espectador** → URL del relay + código → *Unirse*. El tablero y los relojes pasan a **solo lectura** y reflejan la partida remota. |
| **Windows** | Panel 📡 → **Ver transmisión** (visor web integrado) → botón **Tablero ScreenCutRelay**. |
| **Navegador** | `http://<IP-del-relay>/5892/spectator?stream=<código>` (también con `&password=` si usas contraseña). |

### Configurar ScreenCutRelay para que B-Chess la vea

ScreenCutRelay es otro emisor (scrcpy + OCR del teclado físico → PGN). Para la interfaz de B-Chess, configura en `config.json` de ScreenCutRelay:

```json
{
  "b3": {
    "relayUrl": "ws://192.168.1.50:5892",
    "streamId": "SCREENCUT",
    "password": ""
  }
}
```

Y en la interfaz de ScreenCutRelay, botón **📡 Transmitir a B-Chess** → *Iniciar*. A partir de ahí, en B-Chess entras como espectador con ese mismo **código**.

> ℹ️ ScreenCutRelay solo reconoce el PGN, así que transmite las jugadas en **SAN** (notación algebraica) sin FEN. B-Chess reconstruye el tablero reproduciendo esa lista de jugadas sobre la posición inicial.

### Topologías que funcionan

`APK ↔ APK` · `APK → Web` · `APK → EXE` · `EXE ↔ EXE` · `EXE → APK` · `EXE → Web` · `ScreenCutRelay` ↔ todo.

> 🔎 Todos los dispositivos deben llegar al relay por IP (LAN o internet). En redes Wi-Fi, las comunicaciones son en claro solo si el dispositivo lo permite.

---

## ELO v2.0 (novedad v1.0.102)

> El sistema de rating está **integrado en la app** (Room, sin servidores).

| Característica | Detalle |
|---|---|
| **Motor** | Glicko-2 idéntico a B-Chess Desktop (mu/phi/vol, Newton-Raphson) |
| **Partidas que cuentan** | Solo humanos (Bluetooth, P2P, LAN). Stockfish = calibración, no ELO oficial |
| **Recalibración** | Botón *Recalibrar* en Ajustes ▸ RATING ELO v2.0: prior Glicko-2 y Performance Rating (FIDE 400) con pesos 1/σ² |
| **Estados** | Sin calibrar → Provisional → Oficial → Estable → Elite |
| **Techo dinámico** | Durante calibración: `ceiling −= 8·(oponente − S)`, clamp `[estimación + 2S, 3500]` |
| **Export/Import** | `.bchess` cifrado AES-256-GCM + HKDF-SHA256 (passphrase interna) |
| **Eliminar cuenta** | Escribe `ELIMINAR` / `DELETE` → borra Room + prefs + historial PGN |

---

## Actualizaciones in-app

Al iniciar, la app consulta un **manifiesto estático** y, si no responde, recurre a la API de Releases de GitHub. Si hay versión nueva:

- Aviso en **Inicio** y en **Ajustes ▸ Actualización**
- Botón **Descargar e instalar** (ancho completo)
- Botones secundarios: *Ver en GitHub* · *Ver repositorio*
- Android instala sobre la versión actual sin desinstalar → **partidas, perfil y ajustes se conservan**

El manifiesto se lee de **dos orígenes independientes**, para que la caída de uno no deje la app sin actualizaciones:

1. `https://elalchico.github.io/B-Chess/update.json` (GitHub Pages, CDN)
2. `https://raw.githubusercontent.com/ElalChico/B-Chess/main/update.json` (el mismo fichero en `main`)

Además, **Ajustes ▸ Actualización** muestra la fila **"Canal de actualización"**: el host que respondió (`✓`) o, si ninguno lo hizo, el motivo del fallo en cada uno. Si el canal vuelve a romperse, se ve al instante.

> ⚠️ **Desde la v1.0.110** el manifiesto y la API apuntan al repositorio real (`ElalChico/B-Chess`). Las versiones anteriores buscaban el manifiesto en `s4moth.github.io` (un usuario de GitHub que no existe) y **nunca detectaban actualizaciones**: si actualizas a mano a la v1.0.110 o posterior, el auto-actualizador vuelve a funcionar desde ese momento.

> 🔐 **Seguridad:** Mismo paquete (`com.bchess.android`) y **misma firma de release** en todas las versiones. El APK universal (~61 MB) incluye las 4 ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

---

## Otras plataformas

| Proyecto | Descripción |
|---|---|
| **B-Chess Desktop** | Windows nativo + PWA. Mismo protocolo P2P y motor de ajedrez. [GitHub](https://github.com/ElalChico/B-Chess-Desktop) · [Releases](https://github.com/ElalChico/B-Chess-Desktop/releases/latest) |
| **B-Chess Web** | PWA del Desktop corriendo en navegador. [Abrir](https://elalchico.github.io/B-Chess-Desktop/) |
| **Chess-X** | Proyecto hermano: mismo Bluetooth, sin motor, más ligero. [GitHub](https://github.com/ElalChico/Chess-X) |

---

## Compilar tú mismo

```bash
# APK debug
./gradlew assembleDebug

# Tests unitarios (motor de reglas, actualizador, PGN, ELO)
./gradlew testDebugUnitTest

# Release firmado (requiere keystore.properties y JDK 17)
./gradlew assembleRelease
```

| Requisito | Versión |
|---|---|
| JDK | 17 |
| Android SDK | 34 (compileSdk) |
| minSdk | 26 (Android 8) |
| targetSdk | 34 |

> ⚠️ **Peer-to-Peer** requiere `google-services.json` (Firebase Realtime Database) para la señalización inicial. Sin él, el modo P2P muestra error y puedes jugar por Bluetooth.

---

## Autor

Creado por **[S4moth](https://github.com/ElalChico)** ([@ElalChico](https://github.com/ElalChico)).

> Hacking ético & OpenSource | Soberanía tecnológica al alcance de todos: herramientas propias, sin ataduras ni permisos ocultos | Licencia MIT (`LICENSE`).

[![Perfil GitHub](https://img.shields.io/badge/GitHub-ElalChico-181717?style=for-the-badge&logo=github)](https://github.com/ElalChico)

---

## Licencia

Código bajo **MIT** (`LICENSE`): puedes modificarlo, contribuir y redistribuirlo, incluso comercialmente, manteniendo el aviso de copyright `© 2026 S4moth`.
