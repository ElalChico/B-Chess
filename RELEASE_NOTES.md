# B-Chess 1.0.138

## Novedades

- **Motor en la nube (prioridad)**: en VS IA puedes elegir **NUBE (API)** o **LOCAL**.
  La nube usa Stockfish real vía Lichess Cloud Eval; si no está disponible
  (sin internet o posición no cacheada), pasa automáticamente al motor local
  sin interrumpir la partida. El selector está en la configuración VS IA y en Ajustes.
- **Botones grandes y cuadrados en VS IA**: controles de partida (Pausar, Tablas,
  Rendirse, Reiniciar, Rematch), pantalla completa y configuración con esquinas
  rectas (2dp) y altura de 52-56dp, pensados para tablet. Información mínima:
  solo fuerza %, tiempo y motor (Nube/Local).
- **Guardar partida en 2 pasos**: primero aparece solo el cuadro de comentario
  con el botón Guardar (sobre el teclado, también en horizontal); al guardar
  se muestra el panel normal de Victoria/Derrota/Tablas.
- **Avatares de Desktop**: la galería de avatares ahora usa las imágenes de
  B-Chess Desktop, recortadas ajustadas sin fondo blanco.

## Correcciones

- **Premove**: corregido el fallo por el que el premove dejaba de funcionar
  tras los primeros movimientos (variable de selección obsoleta). Ahora se
  pueden encolar varios premoves mientras el motor piensa y se ejecutan al
  volver el turno. Tampoco se marcan casillas ocupadas por piezas propias.
- **Premove**: al soltar una pieza fuera del tablero el premove se cancela
  correctamente (antes la selección quedaba activa y bloqueaba el juego).
- **Setup VS IA en horizontal**: la pantalla de configuración ahora tiene
  scroll; el botón "Comenzar partida" ya no queda cortado en tablet horizontal.
- **Modo inmersivo en partida**: durante el juego se ocultan las barras del
  sistema y se bloquean los gestos de borde (atrás/inicio/recientes) para que
  un toque accidental no saque de la partida.
