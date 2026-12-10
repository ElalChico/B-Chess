## B-Chess v1.0.132

### Correcciones (arrastre + rendimiento)
- **Arrastre de piezas**: se elimina el `if (change.isConsumed) break` que cortaba el gesto en movimientos consumidos por la casilla; la pieza puede caer en la casilla destino al soltar. El evento de soltar se detecta antes que nada.
- **Rendimiento**: `LowTimeBlink` no crea una animación infinita cuando el reloj no está bajo; evita recomposición perpetua que saturaba la UI en tablets lentos y hacía lentos los botones. Solo anima con reloj <30s.
- Barra inferior fija en todas las pantallas menos tablero; en el tablero hay "CONFIGURACIÓN" para volver.
