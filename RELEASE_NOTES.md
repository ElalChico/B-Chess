# B-Chess 1.0.140

## Correcciones

- **Premove en orden estricto, sin saltarse movimientos**: la cola de premoves
  se ejecuta uno por turno, siempre después de la jugada del rival. Si un
  premove deja de ser legal, se descarta **solo ese** y el resto de la cola
  se conserva para los turnos siguientes (antes se descartaba toda la cola).
- El jaque ya no vacía la cola de premoves: el ejecutor comprueba que el
  premove resuelva el jaque y solo descarta los que no lo resuelven.
- Una jugada manual ya no borra los premoves encolados: ocupan los turnos
  siguientes en orden, tras cada jugada del rival.
- Corregido un fallo de arranque en instalaciones nuevas al migrar ajustes.

Incluye todo lo de la 1.0.139: botones grandes y cuadrados en VS IA,
«COMENZAR PARTIDA» oscuro, color con iconos de pieza, Ajustes agrupado por
temática, progreso real de actualización en Inicio y Conexiones con nuevo
estilo grande y cuadrado en todas sus pantallas.
