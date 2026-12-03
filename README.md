# B-Chess · Ajedrez por Bluetooth y Peer-to-Peer

**Ajedrez entre móviles. Super liviano. Con Stockfish.**

Juega entre dos móviles por **Bluetooth (SPP)** o por **Peer-to-Peer (WebRTC)**: conexión directa entre los dos dispositivos, sin cuentas ni servidores en la partida. También practica contra Stockfish con fuerza ajustable.

[![Descargar B-Chess APK](https://img.shields.io/github/v/release/ElalChico/B-Chess?label=Descargar%20APK&color=0078D4&logo=github&style=for-the-badge)](https://github.com/ElalChico/B-Chess/releases/latest)
[![B-Chess Desktop](https://img.shields.io/badge/Desktop-Windows-2ea043?style=for-the-badge&logo=github)](https://github.com/ElalChico/B-Chess-Desktop)
[![B-Chess Web](https://img.shields.io/badge/Web-Navegador-blue?style=for-the-badge&logo=google-chrome)](https://elalchico.github.io/B-Chess-Desktop/)

**Instala el APK en Android 8 o superior.** La app se actualiza sola desde GitHub Releases: al iniciar consulta si hay versión nueva y muestra un botón para descargar e instalar, conservando tus partidas, perfil y ajustes (mismo paquete y misma firma de release).

## Otras plataformas

**B-Chess Desktop** — versión para PC (Windows). Instalador nativo y PWA. Mismo protocolo P2P y motor Stockfish que el APK.
[Ver en GitHub](https://github.com/ElalChico/B-Chess-Desktop)

**B-Chess Web** — versión de B-Chess Desktop que corre en el navegador. No es el APK: es la aplicación de escritorio ejecutándose como PWA.
[Abrir en el navegador](https://elalchico.github.io/B-Chess-Desktop/)

**Compatibilidad multiplataforma:** El APK de Android, el Desktop de Windows y la Web usan el mismo protocolo P2P y motor Stockfish. Puedes jugar entre cualquier combinación: Android ↔ PC, Android ↔ Web, PC ↔ Web.

---

## Qué es

App de ajedrez simple y directa para partidas entre dos dispositivos. Un móvil crea la partida (anfitrión) y el otro se une (invitado). Se vinculan al instante y juegan con reloj, sonidos y movimientos legales comprobados por un motor propio.

- **Bluetooth (SPP)** para partidas presenciales.
- **Peer-to-Peer por Internet** para partidas a distancia: los dos móviles se conectan directamente por WebRTC; Firebase solo comparte el código/SDP inicial (apretón de manos), y una vez abierta la conexión la partida viaja de dispositivo a dispositivo, sin intermediarios ni servidores.
- **Sin registro.** Solo escribes tu nombre para jugar.
- **Stockfish local** con fuerza ajustable; a partir del 50 % usa la potencia máxima real del motor (Elo 3190, Skill 20).
- **Actualizaciones in-app** desde GitHub Releases (misma firma, datos conservados).

## Funciones principales

- **Partidas Bluetooth y Peer-to-Peer** con el mismo protocolo de mensajes.
- **Torneo** por Bluetooth: varias partidas con puntuación acumulada.
- **Replay estilo chess.com**: repasa cualquier partida del historial con navegación paso a paso, reproducción automática (1x/2x/3x), reloj y coordenadas.
- **17 conjuntos de piezas** con vista previa.
- **7 temas de tablero** con vista previa.
- **Historial** con pestañas Historial/Torneos, estadísticas (V/D/E, racha, balance) y minigráfico de las últimas partidas. Límite de 2 MB: se sobreescriben automáticamente las más antiguas.
- **Exportar PGN/OGN** manual desde el diálogo de fin de partida y desde el perfil.
- **Perfil del rival**: foto, estado de datos compartidos (foto/historial/PGN) y revisiones a petición.
- **Premove** por toque (pieza a casilla) y por arrastre, con cola ilimitada.
- **Vibración robusta** para Motorola y otros fabricantes (amplitud explícita).

## Proyecto relacionado

**Chess-X** es el proyecto hermano: el mismo juego de ajedrez por Bluetooth, pero sin Stockfish y más ligero.

[![Ver Chess-X en GitHub](https://img.shields.io/badge/Chess--X-Proyecto%20similar%20sin%20Stockfish-0078D4?style=for-the-badge&logo=github)](https://github.com/ElalChico/chess-x)

[Ir a Chess-X](https://github.com/ElalChico/chess-x)

## El desarrollador

Creado por **[Elal Chico](https://github.com/ElalChico)**.

Hacking ético & OpenSource | Soberanía tecnológica al alcance de todos: herramientas propias, sin ataduras ni permisos ocultos | Comprometido con la justicia, el antiespecismo y el conocimiento al servicio de la crítica social.

[![Perfil de GitHub](https://img.shields.io/badge/GitHub-ElalChico-181717?style=for-the-badge&logo=github)](https://github.com/ElalChico)

## Instalar (APK)

Descarga el APK de la última versión desde **Releases** e instálalo en Android 8 o superior.

**Peer-to-Peer por Internet** requiere una conexión de datos disponible; el Bluetooth funciona siempre sin red. Si falta la configuración de Firebase en un build concreto, el modo P2P mostrará un error y podrás jugar por Bluetooth.

## Actualizaciones (APK)

Al iniciar, la app consulta un **manifiesto estático** publicado en GitHub Pages (`update.json`, unos 375 bytes). Si hay una versión nueva, aparece un aviso distintivo en **Inicio** y en **Ajustes** con un botón para descargar e instalar. Android lo instala sobre la versión actual sin desinstalar, conservando tus partidas, perfil y ajustes (mismo paquete y misma firma de release).

Detalles del diseño (todo sin claves ni tokens dentro del APK):

- **Sin cuota de API**: el manifiesto se sirve por el CDN de GitHub Pages, así que da igual cuántas personas lo consulten a la vez. La API de GitHub (60 peticiones/hora por IP sin autenticar) solo se usa como respaldo y como máximo 1 vez cada 30 minutos, además con `ETag` (las respuestas 304 no consumen cuota).
- **Tráfico mínimo**: el manifiesto se cachea 15 minutos en el dispositivo y se revalida con `ETag` (respuesta 304 sin cuerpo).
- **Descarga ligera**: cada release publica un APK por ABI (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) más el universal. La app descarga el de su arquitectura: **~22-27 MB en vez de ~59 MB**. El universal sigue publicado por compatibilidad con las apps instaladas antes de esta función.

## Compilar tú mismo

```bash
./gradlew assembleUniversalDebug        # APK universal de depuración
./gradlew testUniversalDebugUnitTest     # tests del motor de reglas y del actualizador
```

Para un release firmado (genera los 5 APKs: universal + uno por ABI):

```bash
./gradlew assembleRelease -PbchessVersion=1.0.94
```

Requiere JDK 17 y Android SDK 34. La firma debe ser siempre la misma (mismo keystore) para que las actualizaciones futuras no requieran desinstalar. El modo Peer-to-Peer requiere `google-services.json` (Firebase Realtime Database) para la señalización inicial.

## B-Chess Desktop (PC)

Además del APK para Android, B-Chess tiene una **versión de escritorio independiente** en el repositorio **[B-Chess Desktop](https://github.com/ElalChico/B-Chess-Desktop)**: mismas piezas, mismo motor Stockfish y mismo protocolo P2P que el APK.

Descárgalo desde **[Releases · B-Chess Desktop](https://github.com/ElalChico/B-Chess-Desktop/releases/latest)** e instálalo en Windows igual que una app nativa — con **actualizaciones automáticas** al publicar un release nuevo (como el APK). Si prefieres, también puedes instalarlo como app web (PWA) en https://elalchico.github.io/B-Chess-Desktop/.

**B-Chess Web** es la versión de B-Chess Desktop que corre en el navegador: https://elalchico.github.io/B-Chess-Desktop/. No es el APK ni una versión separada del APK: es la aplicación de escritorio ejecutándose como PWA.

Sus funciones avanzadas (torneos, Replay del historial, premove, estadísticas, reloj con autoridad del anfitrión) están en este repo Desktop, ya que ambos son proyectos independientes.

---

Hecho por **Elal Chico** · B-Chess

## Licencia

Código bajo **MIT** (`LICENSE`): puedes modificarlo, contribuir y redistribuirlo, incluso comercialmente, siempre que mantengas el aviso de copyright `© 2026 Elal Chico`.
