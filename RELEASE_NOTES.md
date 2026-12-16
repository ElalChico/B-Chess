# Release Notes - B-Chess Desktop v1.0.144

## Fixed
- `formatClock()`: ahora siempre muestra `totalMinutos:segundos` (e.g. `92:32`) en lugar de `horas:minutos` (e.g. `1:32`) cuando el tiempo supera 1 hora. Evita confusión donde `1:32` parecía 1 minuto 32 segundos.
- `ReplayScreen.kt` en tablet: tablero usa hasta 95% de ancho y 90% de alto en lugar de `minOf(maxWidth, maxHeight)`. Padding reducido (8dp→4dp) y spacedBy (8dp→6dp) para tablero más grande en tablets.
- `ReplayScreen.kt`: `FLAG_KEEP_SCREEN_ON` activado durante la reproducción de PGN, igual que durante una partida activa. La pantalla no se apaga mientras se ve el tablero de replay.
- `SettingsScreen.kt`: `.verticalScroll()` → `.scrollable()` para que el panel de ajustes se desplace correctamente con el dedo. Botones "Volver a la partida" y "Volver a la partida (VS IA)" solo aparecen cuando `!gameInProgress` (partida anterior finalizada).

## Added
- Pantalla encendida durante reproducción de PGN (ReplayScreen).
- Responsive UI para replay en tablet.
- Mejoras de desplazamiento en panel de ajustes.

## Versioning
- Version: 1.0.144
- Tag: v1.0.144
- Stable release: reemplaza a v1.0.143 como única versión estable (política de dos ranuras).