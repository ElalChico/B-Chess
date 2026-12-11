## B-Chess v1.0.134

### Interfaz (Stockfish setup + barra inferior)

- **Barra inferior vuelve en Configuración de Stockfish**, también en pantalla vertical:
  - En pantallas reales de partida/práctica la barra sigue oculta.
  - En la configuración de Stockfish/Práctica vuelve a mostrar **Inicio / Partida / Conexiones / Perfil / Ajustes**.
  - Funciona aunque venías de pantalla completa.
- **Barra inferior restyling**:
  - Nuevos colores: fondo `#11161C`, línea `#2A323C`, activo verde `#00CA02`, muted `#8FA3A8`, activo de fondo `#152A20`.
  - Nuevo aspecto rectangular-redondeado (8dp), borde de activo suave, iconos y labels algo más grandes, espaciado mejorado.
- **Configuración de Stockfish restyling**:
  - Panels pasan a `PracticeCard2` + `PracticeLine2`, forma 8dp.
  - Botones principales usan verde `PracticeGreen` con tinta `PracticeBg`.
  - Botón "Comenzar partida", "Volver a la partida", opciones de color, speed y progreso re-coloreados.
  - Estado guardado / historial / tempo con acento verde en vez de dorado en esta pantalla.
