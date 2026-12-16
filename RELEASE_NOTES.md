# Release Notes - B-Chess Desktop v1.0.143

## Fixed
- `formatClock()`: now always shows `totalMinutos:segundos` (e.g. `92:32`) instead of `horas:minutos` (e.g. `1:32`) when time exceeds 1 hour. Fixes confusion where `1:32` looked like 1 minute 32 seconds.
- `ReplayScreen.kt` on tablet: board now uses up to 95% of width and 90% of height instead of being limited by `minOf(maxWidth, maxHeight)`. Reduced padding and spacing for larger board on tablets.
- `SettingsScreen.kt`: replaced `.verticalScroll()` with `.scrollable()` so the settings panel scrolls correctly with touch. Added `!gameInProgress` guard so "Volver a la partida" / "Volver a la partida (VS IA)" buttons only appear when the previous game has ended.
- Compilation errors in `ReplayScreen.kt`: resolved duplicate imports, missing imports, and `Icons.Filled.*` references.

## Added
- Responsive UI adjustments for mobile vertical orientation and tablet replay board.
- Streamlined dialogs and layout improvements.

## Versioning
- Version: 1.0.143
- Tag: v1.0.143
- Stable release: replaces v1.0.142 as the single stable version (two-slot policy).