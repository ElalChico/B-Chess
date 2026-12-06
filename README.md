# B-Chess ♟️ Ajedrez entre móviles (Bluetooth + Peer-to-Peer)

**Juega al ajedrez entre dos móviles sin servidores, sin cuentas, sin registro.**
Bluetooth (SPP) para partidas presenciales · Peer-to-Peer (WebRTC) para distancia · Stockfish local

[![Descargar B-Chess APK](https://img.shields.io/github/v/release/ElalChico/B-Chess?label=Descargar%20APK&color=0078D4&logo=github&style=for-the-badge)](https://github.com/ElalChico/B-Chess/releases/latest)
[![B-Chess Desktop](https://img.shields.io/badge/Desktop-Windows-2ea043?style=for-the-badge&logo=github)](https://github.com/ElalChico/B-Chess-Desktop)
[![B-Chess Web](https://img.shields.io/badge/Web-Navegador-blue?style=for-the-badge&logo=google-chrome)](https://elalchico.github.io/B-Chess-Desktop/)

> **Instala el APK en Android 8 o superior.** La app se actualiza sola desde GitHub Releases: al iniciar consulta si hay versión nueva y muestra un botón para descargar e instalar, conservando tus partidas, perfil y ajustes (mismo paquete y misma firma de release).

---

## 📦 Descarga directa

| Plataforma | Enlace |
|------------|--------|
| **Android (APK universal 4 ABIs)** | [⬇️ Última release](https://github.com/ElalChico/B-Chess/releases/latest) · [Página de releases](https://github.com/ElalChico/B-Chess/releases) |
| **Windows (Desktop nativo + PWA)** | [B-Chess Desktop](https://github.com/ElalChico/B-Chess-Desktop/releases/latest) |
| **Web (PWA en navegador)** | [B-Chess Web](https://elalchico.github.io/B-Chess-Desktop/) |

> 💡 **Compatibilidad multiplataforma:** Android, Desktop y Web usan el mismo protocolo P2P y motor Stockfish. Puedes jugar entre cualquier combinación: Android ↔ PC, Android ↔ Web, PC ↔ Web.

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
| **ELO v2.0** | Glicko-2 en Room · ELO oficial solo humanos · Bots calibran sin mover ELO · Recalibración ensemble 1/σ² · Estados: Sin calibrar → Provisional → Oficial → Estable → Elite · Techo dinámico |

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

Al iniciar, la app consulta un **manifiesto estático** en GitHub Pages (`update.json`, ~375 bytes). Si hay versión nueva:

- Aviso en **Inicio** y en **Ajustes ▸ Actualización**
- Botón **Descargar e instalar** (ancho completo)
- Botones secundarios: *Ver en GitHub* · *Ver repositorio*
- Android instala sobre la versión actual sin desinstalar → **partidas, perfil y ajustes se conservan**

> 🔐 **Seguridad:** Mismo paquete (`com.bchess.android`) y **misma firma de release** (`SHA-256: 51942381…8439aee7`) en todas las versiones. El APK universal (~61 MB) incluye las 4 ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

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

Creado por **[Elal Chico](https://github.com/ElalChico)**.

> Hacking ético & OpenSource | Soberanía tecnológica al alcance de todos: herramientas propias, sin ataduras ni permisos ocultos | Comprometido con la justicia, el antiespecismo y el conocimiento al servicio de la crítica social.

[![Perfil GitHub](https://img.shields.io/badge/GitHub-ElalChico-181717?style=for-the-badge&logo=github)](https://github.com/ElalChico)

---

## 📄 Licencia

Código bajo **MIT** (`LICENSE`): puedes modificarlo, contribuir y redistribuirlo, incluso comercialmente, manteniendo el aviso de copyright `© 2026 Elal Chico`.

---

> **¿Problemas?** Abre un [Issue](https://github.com/ElalChico/B-Chess/issues) en GitHub.