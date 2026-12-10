# B-Chess ♟️ Ajedrez entre móviles (Bluetooth + Peer-to-Peer)

**Juega al ajedrez entre dos móviles sin servidores, sin cuentas, sin registro.**
Bluetooth (SPP) para partidas presenciales · Peer-to-Peer (WebRTC) para distancia · Stockfish local

[![Descargar B-Chess (ESTABLE)](https://img.shields.io/badge/Descargar-ESTABLE_%28recomendada%29-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.121/B-Chess-1.0.121.apk)
[![B-Chess Desktop](https://img.shields.io/badge/Desktop-Windows-2ea043?style=for-the-badge&logo=github)](https://github.com/ElalChico/B-Chess-Desktop)
[![B-Chess Web](https://img.shields.io/badge/Web-Navegador-blue?style=for-the-badge&logo=google-chrome)](https://elalchico.github.io/B-Chess-Desktop/)

> **Instala el APK en Android 8 o superior.** La app se actualiza sola desde GitHub Releases: al iniciar consulta si hay versión nueva y muestra un botón para descargar e instalar, conservando tus partidas, perfil y ajustes (mismo paquete y misma firma de release).

---

## Descargas

| **? ESTABLE (recomendada) ? v1.0.126** | **Para casi todo el mundo.** Ya fue probada y tiene menor riesgo de fallos. Si dudas, elige esta. | [![Descargar estable v1.0.126](https://img.shields.io/badge/Descargar-ESTABLE_v1.0.126-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.126/B-Chess-1.0.126.apk) |

### Android (APK)

| Opci?n | ?Cu?l elegir? | Descargar |
|---|---|---|
| **? ESTABLE (recomendada) ? v1.0.126** | **Para casi todo el mundo.** Ya fue probada y tiene menor riesgo de fallos. Si dudas, elige esta. | [![Descargar estable v1.0.126](https://img.shields.io/badge/Descargar-ESTABLE_v1.0.126-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.126/B-Chess-1.0.126.apk) |
| **?? NUEVA ? v1.0.127** | Solo si quieres **lo ?ltimo** (pantalla completa como Desktop: tablero a borde y relojes a la izquierda). Puede traer alg?n fallo nuevo. | [![Descargar nueva v1.0.127](https://img.shields.io/badge/Descargar-NUEVA_v1.0.127-f39c12?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ElalChico/B-Chess/releases/download/v1.0.127/B-Chess-1.0.127.apk) |

**Gu?a r?pida**
- **Quiero instalar y que funcione bien** ? **ESTABLE v1.0.126** (recomendada).
- **Quiero probar lo m?s nuevo** ? **NUEVA v1.0.127**.
- **Ya tengo B-Chess instalada** ? la app te avisar? sola cuando haya actualizaci?n. Tambi?n puedes instalar la nueva encima (no pierdes partidas/perfil/ajustes).

<details>
<summary>M?s opciones (avanzado)</summary>

- [?? ?ltima publicada (alias fijo: B-Chess-latest.apk)](https://github.com/ElalChico/B-Chess/releases/latest/download/B-Chess-latest.apk) ? nombre fijo; suele ser la m?s reciente, **no siempre la m?s probada**.
- [P?gina release estable v1.0.126](https://github.com/ElalChico/B-Chess/releases/tag/v1.0.126)
- [P?gina release nueva v1.0.127](https://github.com/ElalChico/B-Chess/releases/tag/v1.0.127)
- [Todas las releases](https://github.com/ElalChico/B-Chess/releases)

</details>

### Windows (Desktop)

| Opci?n | ?Cu?l elegir? | Descargar |
|---|---|---|
| **🖥️ Windows (instalador EXE)** | Para PC con Windows. Versi?n completa de escritorio. | [![Descargar Windows](https://img.shields.io/badge/Descargar-Windows_.EXE-2ea043?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/ElalChico/B-Chess-Desktop/releases/latest/download/B-Chess-Desktop-Setup.exe) |

<details>
<summary>M?s opciones (Desktop)</summary>

- [?ltima release de Desktop](https://github.com/ElalChico/B-Chess-Desktop/releases/latest)
- [Repositorio B-Chess-Desktop](https://github.com/ElalChico/B-Chess-Desktop)

</details>

### Web (PWA / demo, sin instalar)

| Opci?n | ?Cu?l elegir? | Abrir |
|---|---|---|
| **?? Web (navegador)** | Para probar sin instalar en PC o m?vil. | [![Abrir Web](https://img.shields.io/badge/Abrir-Web-1f6feb?style=for-the-badge&logo=googlechrome&logoColor=white)](https://elalchico.github.io/B-Chess-Desktop/) |
| **?? Web para tablet (demo)** | Tablet, pantalla completa. **No es la APK real** (sin Bluetooth nativo). | [![Abrir demo Tablet](https://img.shields.io/badge/Abrir-Demo_Tablet-6f42c1?style=for-the-badge&logo=android&logoColor=white)](https://elalchico.github.io/B-Chess-Desktop/) |

**Compatibilidad:** Android, Desktop y Web usan el **mismo protocolo P2P** y motor Stockfish. Puedes jugar entre cualquier combinaci?n: Android ? PC, Android ? Web, PC ? Web.

---

## 🗂️ Formatos: cuál es cuál

Hay **cuatro formatos** y no son lo mismo. La **web y la web para tablet son demos** (no tienen todo lo del `.EXE` completo):

|  | **APK real (este repo)** | **.EXE completo (Desktop)** | **Web (demo)** | **Web tablet (demo)** |
|---|---|---|---|---|
| Plataforma | Android | Windows | Navegador | Tablet Android |
| Bluetooth presencial | ✅ | — | — | — |
| P2P en línea | ✅ | ✅ | ✅ | ✅ |
| LAN entre PCs | — | ✅ | — | — |
| IA Stockfish | ✅ | ✅ | ✅ | ✅ |
| Torneos | ✅ | ✅ | ✅ | ✅ |
| Tienda / skins | — | ✅ | ✅ | ✅ |
| Relay de transmisión local | — | ✅ | — | — |
| Se instala como app | ✅ APK nativa | ✅ programa | Solo pestaña | ✅ PWA / APK demo |
| Actualización | Automática | Automática | Al abrir la página | Al abrir la app |

- **APK real** ← la de este repo, hecha para móvil: Bluetooth sin internet, P2P y Stockfish.
- **.EXE completo** ← la de PC (repo [B-Chess-Desktop](https://github.com/ElalChico/B-Chess-Desktop)): todo, con LAN, relay local y Tienda.
- **Web** ← la demo en el navegador: juegas igual, sin instalar; tus datos quedan en el navegador.
- **Web para tablet** ← la demo de escritorio adaptada a tablet: pantalla completa sin barra del navegador, tablero horizontal centrado y táctil. **No es la APK real** (sin Bluetooth nativo): es la web empaquetada para probar en tablet. Su icono y nombre instalados son **“B-Chess Tablet”** para no confundirla con la APK real.

> **En una frase:** en Android de verdad → **APK real** · en PC → **`.EXE` completo** · probar sin instalar → **web / web-tablet (demo)**. Todos comparten protocolo P2P, PGN, historial y ELO.

---

## 📱 Modo Tablet

B-Chess se adapta automáticamente al tamaño de pantalla:

| Orientación | Disposición |
|-------------|-------------|
| **Vertical** | Tablero ocupa el ancho, relojes arriba/abajo |
| **Horizontal** | Tablero a la izquierda, relojes y historial a la derecha (como Desktop/Chess.com) |
| **Modo tablet** | En **Ajustes → Modos de vista → Modo tablet**: fuerza layout horizontal incluso en móviles grandes |

Los relojes se disponen **al costado del tablero** (uno encima del otro) en modo horizontal, evitando que se corten en dispositivos ancho.

---

## 📱 Avatar de perfil

- **Galería o Cámara:** Elige foto desde la galería o toma una foto con la cámara (frontal o trasera).
- **Silueta profesional:** Si no tienes foto, el avatar muestra un icono de persona (❝ persona ❞) en lugar de una letra.
- **Avatares incluidos:** 16 avatares de siluetas profesionales minimalistas (piezas de ajedrez) para elegir sin necesidad de internet.

---

## 🎯 Qué es

> **B-Chess es ajedrez simple y directo para partidas entre dos dispositivos.**
>
> Un móvil crea la partida (anfitrión) y el otro se une (invitado). Se vinculan al instante y juegan con reloj, sonidos y movimientos legales comprobados por un motor propio.

| Modo | Descripción |
|------|-------------|
| **Bluetooth (SPP)** | Partidas presenciales, sin internet. El QR del anfitrión lleva su nombre Bluetooth real; el invitado lo escanea y conecta. |
| **Peer-to-Peer (WebRTC)** | Partidas a distancia. Los móviles se conectan directamente; Firebase solo comparte el código/SDP inicial (apretón de manos). Una vez abierta la conexión, la partida viaja dispositivo–dispositivo sin servidores. |
| **LAN / IP** | TCP directo en la misma Wi-Fi (o `127.0.0.1` entre instancias en PC). |
| **Stockfish local** | Fuerza ajustable 0–100 %. A partir del 50 % usa potencia real (Elo 3190, Skill 20). |

---

## ✨ Funciones principales

| Categoría | Detalles |
|-----------|----------|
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
| **Vibración** | Robusta para Motorola y otros (amplitud explícita) |
| **Volver a la partida** | Botón flotante **global**: si hay una partida en curso (contra Stockfish o contra otro dispositivo), aparece sobre cualquier pantalla (Inicio, Ajustes, Perfil, Conexiones…) y devuelve al usuario a la partida con un toque |
| **ELO v2.0** | Glicko-2 en Room · ELO oficial solo humanos · Bots calibran sin mover ELO · Recalibración ensemble 1/σ² · Estados: Sin calibrar → Provisional → Oficial → Estable → Elite · Techo dinámico |

---

## 📡 Transmisión en directo y espectador (B3)

> B-Chess puede **transmitir** la partida en curso y, a la vez, **ver** la partida
> que esté emitiendo otra app (incluido **ScreenCutRelay**). El canal de
> transmisión es **independiente**: no interfiere con la partida, el reloj ni el
> motor.

| | |
|---|---|
| **Protocolo** | B3 — un JSON por línea con discriminador `type` (`start`, `move`, `clock`, `snapshot`, `end`, `join`, `joinAck`, `leave`, `status`, `ping`, `pong`, `error`) |
| **Transporte** | WebSocket sin dependencias, endpoint `/broadcast/{código}?role=broadcaster\|spectator` |
| **Relay** | Incluido en B-Chess Desktop (`node relay-server.js`) y arranca solo con la app de escritorio (puerto **5892**, `0.0.0.0`) |

### Emitir (APK y EXE)

| Plataforma | Cómo |
|---|---|
| **Android** | Partida ▸ menú **⋮ ▸ Transmitir partida** → rellena **URL del relay**, **código de transmisión**, contraseña y token (opcionales) → *Transmitir*. Aparece la insignia **EN VIVO · N espectadores**. |
| **Windows** | Panel **📡 Transmitir** (inyectado en la interfaz) → *Iniciar transmisión*. La insignia *EN VIVO* aparece junto al reloj. |

### Ver (espectador)

| Plataforma | Cómo |
|---|---|
| **Android** | Partida ▸ **⋮ ▸ Transmitir partida** → pestaña **Espectador** → URL del relay + código → *Unirse*. El tablero y los relojes pasan a **solo lectura** y reflejan la partida remota. |
| **Windows** | Panel 📡 → *Ver transmisión* (visor web incrustado) o botón **Tablero ScreenCutRelay**. |
| **Navegador** | `http://<IP-del-relay>:5892/spectator?stream=<CÓDIGO>` (también acepta `&password=` y `&token=`). |

### Configurar ScreenCutRelay para que B-Chess la vea

ScreenCutRelay es **otro emisor** (scrcpy + OCR del teclado físico → PGN).
Para que B-Chess lo vea, en `config.json` de ScreenCutRelay:

```json
{
  "b3": {
    "relayUrl": "ws://192.168.1.50:5892",
    "streamId": "SCREENCUT",
    "password": ""
  }
}
```

Y en la interfaz de ScreenCutRelay, botón **📡 Transmitir a B-Chess** → *Iniciar*.
A partir de ahí, en B-Chess se entra como espectador con ese mismo **código**.

> ℹ️ ScreenCutRelay solo reconoce el PGN, así que transmite las jugadas en **SAN**
> (notación algebraica) sin FEN. B-Chess reconstruye el tablero reproduciendo esa
> lista de jugadas sobre la posición inicial.

### Topologías que funcionan

`APK ↔ APK` · `APK → Web` · `APK → EXE` · `EXE ↔ EXE` · `EXE → APK` · `EXE → Web` · `ScreenCutRelay → APK/EXE/Web`

> 🔎 Todos los dispositivos deben llegar al relay por IP (LAN o internet). En
> redes Wi-FiDomésticas sin salida a internet, `ws://` y `http://` en claro están
> permitidos en el APK mediante `network_security_config.xml`.

---

## 📊 ELO v2.0 (novedad v1.0.102)

> El sistema de rating está **integrado en la app** (Room, sin servidores).

| Característica | Detalle |
|----------------|---------|
| **Motor** | Glicko-2 idéntico a B-Chess Desktop (mu/phi/vol, Newton-Raphson) |
| **Partidas que cuentan** | Solo humanas (Bluetooth, P2P, LAN). Stockfish = calibración, no ELO oficial |
| **Recalibración** | Botón *Recalibrar* en Ajustes ▸ RATING ELO v2.0: prior Glicko-2 + Performance Rating (FIDE 400) con pesos 1/σ² |
| **Estados** | Sin calibrar → Provisional → Oficial → Estable → Elite |
| **Techo dinámico** | Durante calibración: `ceiling −= 8·(E_oponente − S)`, clamp `[estimación + 3σ, 3500]` |
| **Export/Import** | `.bchess` cifrado AES-256-GCM + HKDF-SHA256 (passphrase interna) |
| **Eliminar cuenta** | Escribe `ELIMINAR` / `DELETE` → borra Room + prefs + historial PGN |

---

## 🔄 Actualizaciones in-app

Al iniciar, la app consulta un **manifiesto estático** y, si no responde, recurre a la API de Releases de GitHub. Si hay versión nueva:

- Aviso en **Inicio** y en **Ajustes ▸ Actualización**
- Botón **Descargar e instalar** (ancho completo)
- Botones secundarios: *Ver en GitHub* · *Ver repositorio*
- Android instala sobre la versión actual sin desinstalar → **partidas, perfil y ajustes se conservan**

El manifiesto se lee de **dos orígenes independientes**, por orden, para que la caída de uno no deje la app sin actualizaciones:

1. `https://elalchico.github.io/B-Chess/update.json` (GitHub Pages, CDN)
2. `https://raw.githubusercontent.com/ElalChico/B-Chess/main/update.json` (el mismo fichero en `main`)

Además, **Ajustes ▸ Actualización** muestra la fila **"Canal de actualización"**: el host que respondió (`✓`) o, si ninguno lo hizo, el motivo del fallo en cada uno. Si el canal vuelve a romperse, se ve al instante.

> ⚠️ **Desde la v1.0.110** el manifiesto y la API apuntan al repositorio real
> (`ElalChico/B-Chess`). Las versiones anteriores buscaban el manifiesto en
> `s4moth.github.io` (un usuario de GitHub que no existe) y **nunca detectaban
> actualizaciones**: si actualizas a mano a la v1.0.110 o posterior, el
> auto-actualizador vuelve a funcionar desde ese momento.

> 🔐 **Seguridad:** Mismo paquete (`com.bchess.android`) y **misma firma de release** (`SHA-256: 51942381…8439aee7`) en todas las versiones. El APK universal (~61 MB) incluye las 4 ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

---

## 🖥️ Funciones exclusivas de B-Chess Desktop

> Estas características están implementadas **solo en la versión de escritorio** (Windows EXE + PWA Web) y **no** en el APK Android. El APK mantiene su foco en partidas P2P/Bluetooth con motor local optimizado para móvil.

| Función | Descripción |
|---------|-------------|
| **Full Premove (visual)** | La pieza se **mueve de verdad** en la vista mientras esperas tu turno (no solo marca casillas rojas). Permite **encadenar** varias premoves y **encimar** (si el destino tiene tu pieza, se dibuja encima; si el rival captura la de abajo, tu premove ejecuta captura; si no, falla y se limpia). Cancelación: clic fuera del tablero limpia todo. Dos modos: `GM-200` (marcas rojas clásicas) y `Full` (predeterminado, pieza real). |
| **Modo Explorar** | Permite **mover piezas de ambos colores** respetando turno y legalidad (partida sombra independiente). No afecta la partida real, al motor ni a la red. Barra superior con **Reiniciar** (vuelve a posición de entrada) y **Continuar** (sale y vuelve a la partida). Si el adversario mueve mientras exploras, aviso *"El adversario ya hizo su movimiento"*; la exploración NO se cancela. Si la partida termina, aviso y exploración sigue hasta pulsar Continuar. |
| **Explorar con arrastre + PGN paralelo** | En exploración también se puede **arrastrar** con el mouse. Línea de exploración guardada como PGN paralelo: `{san, from, to}` + `fens[]` + `ply`. Si te mueves en una jugada anterior, trunca la continuación y reescribe desde ahí. Panel de movimientos muestra la línea; al tocar una jugada salta a ese FEN y puedes seguir jugando. Botón **Copiar PGN** con cabeceras simples. Barra de exploración sobre el historial (panel derecho) con fondo sólido. |
| **Temas GM-3000** | 4 paletas de torneo de alta gama: `GM-3000` (verde), `GM-3000 Azul`, `GM-3000 Madera`, `GM-3000 Noche`. |
| **Selector color con imágenes reales** | En configuración, los botones "Blancas" / "Negras" muestran el **rey del set de piezas activo** (no glifos Unicode). Al cambiar de set, el icono cambia también. |
| **Resaltado último movimiento + paleta** | 6 colores elegibles: Amarillo (default), Rojo claro, Verde claro, Aqua claro, Azul claro, Violeta claro. Persistido en preferencias. |
| **Panel de transmisión rediseñado** | Overlay a pantalla completa (no navega a otra pantalla). Estado de conexión con píldora: Desconectado / Conectando / Conectado / Error (verde en vivo). Botón **Guardar y continuar** cierra el panel y vuelve a configurar el resto de la partida. Iconos SVG de línea profesional (torre emisión, enlace, candado, usuario, monitor, ojo, copiar, rejilla), **sin emojis**, **sin brillos ni neón**. Fondo negro, bordes finos, acento dorado. |
| **Rail con botón transmisión** | Ítem del rail (icono emisión) con **luz verde/roja** según estado real del broadcast. Aparece en "Personalizar barra". |
| **Pulido visual global** | Botones **sólidos** sin transparencias. Inicio: fondo `#000000` + marco blanco 1dp interior + botones principales iguales. Perfil: tipografía común (sin mayúsculas/letter-spacing), avatar circular borde neutro, sin sombras/glow. Avatar dev 200dp (140 móvil), **no descargable**, enlaces estilo botón GitHub. Ajustes: paleta resaltado dentro de "Último movimiento", firma `$ s4møth_` verde sobre negro. Selector color fondo amarillo ultra oscuro `#221d0d`/`#3a3012`. Historial fondo `#000000`, encabezados gráficas como tarjetas (borde izquierdo verde, fondo `#0d0e10`, título mayúsculas). Acciones partida con iconos línea profesional. Scrollbar reservado para evitar salto de tamaño al cambiar pestaña. |
| **Full Premove preciso** | Destinos **paran en la primera pieza** (esa casilla sí es destino: captura o encime). Peones no atraviesan piezas. Rey **nunca** es destino. Enroque: rey marca g/c si torre en sitio y sin piezas entre medias (se valida al ejecutar). Captura al paso: conserva campo `ep` en posición inicial y al forzar peón en diagonal a casilla vacía retira peón capturado. |
| **Arrastre estable** | Si `pointermove` llega con `buttons == 0` (se perdió evento soltar), suelta la pieza sola (elimina fantasma y clase `drag-source`). Nuevo arrastre limpia el anterior. |

---

## 🖥️ Otras plataformas

| Proyecto | Descripción |
|----------|-------------|
| **B-Chess Desktop** | Windows nativo + PWA. Mismo protocolo P2P y Stockfish. [GitHub](https://github.com/ElalChico/B-Chess-Desktop) · [Releases](https://github.com/ElalChico/B-Chess-Desktop/releases/latest) |
| **B-Chess Web** | PWA del Desktop corriendo en navegador. [Abrir](https://elalchico.github.io/B-Chess-Desktop/) |
| **Chess-X** | Proyecto hermano: mismo Bluetooth, sin Stockfish, más ligero. [GitHub](https://github.com/ElalChico/chess-x) |

---

## 🛠️ Compilar tú mismo

```bash
# APK debug
./gradlew assembleDebug

# Tests unitarios (motor de reglas, actualizador, PGN, ELO)
./gradlew testDebugUnitTest

# Release firmado (requiere keystore.properties y JDK 17)
./gradlew assembleRelease -PbchessVersion=1.0.102
```

| Requisito | Versión |
|-----------|---------|
| JDK | 17 |
| Android SDK | 34 (compileSdk) |
| minSdk | 26 (Android 8) |
| targetSdk | 34 |

> ⚠️ **Peer-to-Peer** requiere `google-services.json` (Firebase Realtime Database) para la señalización inicial. Sin él, el modo P2P muestra error y puedes jugar por Bluetooth.

---

## 👤 Autor

Creado por **[S4moth](https://github.com/ElalChico)** ([@ElalChico](https://github.com/ElalChico)).

> Hacking ético & OpenSource | Soberanía tecnológica al alcance de todos: herramientas propias, sin ataduras ni permisos ocultos | Comprometido con la justicia, el antiespecismo y el conocimiento al servicio de la crítica social.

[![Perfil GitHub](https://img.shields.io/badge/GitHub-ElalChico-181717?style=for-the-badge&logo=github)](https://github.com/ElalChico)

---

## 📄 Licencia

Código bajo **MIT** (`LICENSE`): puedes modificarlo, contribuir y redistribuirlo, incluso comercialmente, manteniendo el aviso de copyright `© 2026 S4møth`.

---

> **¿Problemas?** Abre un [Issue](https://github.com/ElalChico/B-Chess/issues) en GitHub.