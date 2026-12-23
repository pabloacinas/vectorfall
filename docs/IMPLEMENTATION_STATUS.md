# Corrección visual Búnker 17 (P0/P1/P2)

Integrado en `main` sobre `304d010`. Aplica la revisión visual completa sobre **Búnker 17** antes de replicar las texturas PBR específicas a Complejo Hélix y Osario, manteniendo intactos el motor, la simulación, la economía, el `applicationId` (`com.vectorfall.game`), la firma y el permiso único `VIBRATE`.

- **P0 · Cámara y proporciones**: cámara táctica elevada a **72°** sobre el suelo (18° respecto a la vertical), FOV Y **26°**, distancia base `25.0`, con intersección exacta de los 4 rayos del frustum contra el plano `y = 0` para *culling* y *clamping* de bordes sin vacíos negros en 16:9 ni 20:9. Comparativa 70° vs 75° × 2 zooms en `docs/screens/3d-bunker-p0/cam-compare.png`; encuadres 16:9 (`1280×720`) y 20:9 (`960×432`) en `docs/screens/3d-bunker-p0/bunker-16x9-mesa.png` y `bunker-20x9-mesa.png` (operador proyectado al **7,7 %** de la altura de pantalla, **+57 %** de terreno visible en 16:9 respecto al 2D). Escala coherente: `ceniza` a `0.74×` (`1,49 m`), muros de Búnker a `2,45 m`, compuertas a `2,65 m`, blindado `bunker_vehicle` (`2,47 × 1,55 × 1,65 m`) y coberturas correlacionadas con sus hitboxes.
- **P0 · Materiales UV + PBR ligero e iluminación**: `kit_common.py`, `GlbData.kt` y `Mesh3D.kt` soportan `TEXCOORD_0` (stride 36) y AO de contacto horneado. `WorldGlRenderer.kt` muestrea albedo + normal map en espacio tangente con texturas CC0 verificadas (`damaged_concrete_floor`, `Concrete042D`, `Metal064`, 512×512 JPEG), calcomanías reutilizadas de `ground-kit.png` (huellas de neumáticos, escombros, flecha, casquillos), sombras suaves bajo vehículos/estaciones/actores, iluminación direccional contrastada y foco cálido de linterna. Eliminadas las franjas amarillas saturadas de la rejilla y suavizados los tonos de `station_perk`, `station_supply` y `station_workbench`.
- **P1 · VFX texturizados**: `FxBatch3D.kt` y `WorldGlRenderer.kt` sustituyen rombos sólidos y rayos permanentes en armas convencionales por atlas RGBA CC0 de Kenney Particle Pack 1.1 (`textures3d/vfx_atlas.png`): fogonazos cálidos anclados exactamente en la boca del arma animada (`Mesh3D.computeMuzzleWorldPos`), humo ligero, trazadoras cortas, fuego/humo en explosiones y proyectiles especiales texturizados.
- **P1 · Enemigos**: `EnemyType.ORBITER` (Antidisturbios) sustituye sus disparos genéricos cada 2,1 s por bloqueo frontal + cono telegráfico de aviso (`0,58 s`) + embestida con escudo y onda de impacto local (`110 u`).
- **P2 · UI responsiva y sprites 3D**: eliminados los botones `LAB 3D` del menú principal; corregidos solapamientos en 20:9 (`960×432`) entre las tarjetas del selector y el botón `VOLVER`, botones de menú/ajustes y zonas seguras de etiquetas 3D/HUD; corregido el texto de Game Over (`CAÍSTE EN LA RONDA 1` / `COMPLETASTE 1 RONDA` / `COMPLETASTE N RONDAS`); sustituidos los sprites 2D de armas y estaciones en HUD, tienda y plano táctico por miniaturas 3D renderizadas en Blender (`ui_weapons_3d.png`, `ui_stations_3d.png`).
- **Corrección de cierre al arrancar en pantallas FHD+/QHD+ (Galaxy S25)**: sustituidos los rangos `.coerceIn(minProporcional, maxFijo)` en `TouchController.resize` y `GameRenderer.layoutUiRects` (que lanzaban `IllegalArgumentException` con `w ≥ 2067 px` o `h ≥ 1001 px`, como `2340×1080` y `3120×1440`), asegurados los límites en `Camera3D.clampTargetSim` y `drawCaptionPill`, forzada decodificación `ARGB_8888` sin reescalado en `WorldGlRenderer.loadTexture` y acotado `pow()` en `MESH_FRAG_SHADER`.
- **Pruebas, assets y APK**: **49 pruebas JVM** en verde (`0` fallos, `0` errores, `0` omitidas; `5` en `Render3DTest`, incluyendo regresión de resoluciones hasta `3120×1440` y `3840×2160`). Catálogo regenerado en Blender 4.0.2 (**79 GLB**, **49 808 triángulos únicos**, **5 298 736 bytes**), **8 texturas** en `textures3d/` (**892 KB**) y **2 atlas 3D de UI** (**217 KB**). APK debug de **28 611 301 bytes** (`27,3 MiB`), firma v2, `zipalign -c 4` y permiso único `android.permission.VIBRATE` verificados. Compilación y enlazado de shaders GLSL ES 1.00 verificados en Mesa ES 2.0 (renders técnicos, no capturas de Android).
- **Pendiente de aprobación y hardware real**: aprobar visualmente esta sección de Búnker 17 antes de replicar texturas PBR a Hélix y Osario, y validar FPS, temperatura, controles multitáctiles/mando, audio y legibilidad en un Galaxy S25 físico.

---

# Migración 3D completa (los tres mapas)

Rama `gemini/full-3d-migration` sobre `58765a7` (`gemini/helix-3d-blender-lab`, PR #8). Migra la presentación visual del juego real completo (**Búnker 17**, **Complejo Hélix** y **Osario**) a OpenGL ES 2.0 con modelos procedurales de Blender, manteniendo intacta la simulación, la economía, las oleadas, las 12 estaciones, el arsenal (7 armas + cuchillo), el tutorial de 9 pasos, los 9 arquetipos enemigos + 3 jefes + élites, los controles, el audio, el HUD, los índices de mapas, las claves de preferencias, el paquete `com.vectorfall.game`, la firma y el único permiso `VIBRATE`. Los dos laboratorios 3D (`com.vectorfall.game.lab.*`) siguen operativos.

- **Catálogo procedural en Blender 4.0.2**: **79 GLB**, **49 928 triángulos únicos** y **4 459 076 bytes** (`4,25 MiB`), regenerables desde `tools/blender/generate_assets.py` (con `kit_common.py`, `kit_maps.py`, `kit_stations.py` y `kit_enemies.py`). Incluye los 18 GLB de los laboratorios (`bunker`: 9, `helix`: 9) más 61 nuevos (`map_bunker`: 8, `map_helix`: 6, `map_osario`: 9, `stations`: 11, `arsenal`: 14, `enemies`: 13).
- **Renderizador OpenGL ES 2.0 (`render3d/`)**: `GlbData.kt`, `Camera3D.kt` (perspectiva 2.5D de 43° y 32° FOV), `MapScene3D.kt` (suelos, cruces de Osario, paredes perimetrales norte/oeste/este y coberturas sólidas), `Mesh3D.kt` (cuerpo dividido de CENIZA-1 con arma equipada intercambiable), `FxBatch3D.kt` (láser táctico de apuntado, trazadoras, fogonazos, rayos, portales, partículas sin GC), `FrameSnapshot3D.kt` y `WorldGlRenderer.kt` (bucle fijo a 60 Hz, luces puntuales y sombras de contacto limitadas en calidad Baja, `uCutaway` solo en muros altos, emisivos ajustados).
- **Integración con UI y HUD**: `GameView.kt` aloja `GLSurfaceView` + capa `View` transparente para menús, HUD y rótulos 2D proyectados mediante `GameEngine.render3DOverlay(...)` y `GameRenderer.kt` sin alterar reglas de juego.
- **Pruebas y compilación**: **47 pruebas JVM** en verde (`0` fallos, `0` errores, `0` omitidas), incluyendo `3` en `Render3DTest` y `6` en `LabWorldTest`. APK debug local de **27 176 127 bytes**, firma v2 y `zipalign -c 4` verificados; permiso único `android.permission.VIBRATE`.
- **Evidencia visual en nube (no son capturas de Android)**: cuatro hojas de contacto offline de Blender Cycles (`docs/screens/3d-full/contacto-*.png`) y tres vistas técnicas en Mesa ES 2.0 (`docs/screens/3d-full/{bunker,helix,osario}-mesa.png`) que validan compilación y enlace de ambos programas GLSL ES 1.00 (`MESH` y `FX`).
- **Pendiente en hardware real (Galaxy S25)**: FPS y estabilidad térmica con hordas grandes (hasta 64 enemigos) en las tres calidades, precisión de controles multitáctiles y de mando con cámara en perspectiva de 43° y láser táctico, legibilidad de rótulos proyectados y del modo tienda/pausa, audio y retorno desde segundo plano.

---

# Laboratorio 3D · Complejo Hélix

Rama `gemini/helix-3d-blender-lab` sobre `a3e1383` (`codex/vectorfall-3d-blender-slice`). Reutiliza el pipeline de Blender y el visor OpenGL ES 2.0 de Búnker 17 sin modificar el modo 2D, el paquete, la firma ni los permisos.

- Kit procedural ampliado a 18 GLB (9 de Búnker 17 + 9 de Complejo Hélix; 14 892 triángulos únicos y 1 307 428 bytes totales) regenerados desde `tools/blender/generate_assets.py` en Blender 4.0.2 (Ubuntu 24.04) tras añadir `python3-numpy` y compatibilidad Blender `>= 4.0` en `setup_cloud.sh`.
- `LabActivity` y el menú principal ofrecen ambos accesos (`LAB 3D · BÚNKER 17` y `LAB 3D · COMPLEJO HÉLIX`). Hélix incorpora cámara 2.5D en perspectiva (38°), iluminación clínica azul/cian con contraste rojo de alarma, emisivos, AO en bordes suelo-muro y estación de purga interactiva (congelación/ralentización de 4 s y 14 s de recarga).
- Compilación y 44 pruebas JVM en verde (6 en `LabWorldTest`). APK debug de 26 484 073 bytes con firma v2 y `zipalign` verificados. Enlazado GLSL ES 2.0 y encuadre comprobados en Mesa ES 2.0 (`docs/screens/3d-slice-helix/sala-mesa.png`, lo que permitió corregir la precisión del uniform `mode` en el vertex shader).
- Pendiente en hardware real (Galaxy S25): FPS, temperatura, respuesta táctil y de mando con cámara en perspectiva, claridad del botón de purga y retorno desde segundo plano.

---

# Sectores y estaciones

Base `df44ea3` de main, con Supervivencia 2.0 integrada. Los mapas se definen en `maps/SectorLayout.kt`. Cada dígito representa un sector, cada punto indica una celda inaccesible y cada celda mide 320 unidades. Las puertas se colocan en los límites entre sectores.

- Búnker 17 mide 5120 × 2880, Hélix 4480 × 3200 y Osario 4800 × 4160. Las pruebas comprueban que la superficie jugable de cada mapa descontando obstáculos supera en más de un 30 % el rectángulo original.
- Se verifican la accesibilidad de entradas y puestos a medida que se abren las compuertas, las interacciones propias y los dos puestos de suministro por mapa.
- El ensayo externo en Paparazzi recorrió los tres mapas en 16:9 y 20:9, comprobó la selección de puestos, las compras de ventajas y el uso repetido de alijos, purgas y braseros. También completó el tutorial y alcanzó R2. Se usaron posiciones programadas, audio de campo simulado y preferencias en memoria.
- Pendiente en hardware físico. Revisar consumo de memoria, legibilidad de iconos en pantallas pequeñas y ritmo de aparición al abrir las zonas más distantes.

---

# Supervivencia 2.0

Rama `codex/supervivencia-2` sobre `ec440d3`. Se conservan el paquete, los permisos, las preferencias de carrera y las claves de los mapas.

- Gradle ejecutó 36 pruebas JVM sin fallos y generó el APK debug. Se comprobó la firma v2, la alineación y el permiso único VIBRATE.
- Prueba complementaria fuera del proyecto con Paparazzi, preferencias simuladas y audio de campo sustituido por un doble silencioso. Se renderizaron los tres mapas en 1280 × 720 y 1600 × 720. Se inyectaron pulsaciones táctiles y de mando. La prueba coloca al jugador directamente en algunos objetivos y automatiza el apuntado.
- El entrenamiento llegó al selector tras un lanzamiento fallido, una compra de cargador y una minihorda. El saldo de práctica tras la compra fue de 300. En una sesión con invulnerabilidad se llegó a R2 sin comprar y se comprobó que la pausa y el catálogo congelan la tregua.
- La prueba de perforación contra un coloso de 260 HP dejó 155 HP y concedió 5 puntos. Una granada solicitada durante 55 ms de pausa de impacto se lanzó una sola vez. Reiniciar descartó los proyectiles y restauró el inventario.
- Pendiente en dispositivo físico con personas nuevas. Comprobar la duración y comprensión del tutorial, controles multitáctiles y gatillos, rendimiento y audio. Anotar primera compra importante, primer nivel del banco y supervivencia en rondas avanzadas. Los objetivos R2–3 y R6–9 siguen siendo hipótesis de diseño.

[Granada](screens/granada.png) · [Catálogo](screens/accesorios.png)

---

# Estado de Operación Ceniza

Base de implementación `e1b59fd`. Rama `codex/operacion-ceniza`. El paquete y las preferencias de carrera mantienen sus identificadores. No se realizó una migración de datos.

| Área | Resultado de la revisión en nube |
|---|---|
| Presentación | Portada, selector, tres terrenos, obstáculos, estaciones, atlas de personajes, siete armas, HUD y ajustes integrados |
| Combate | Daño por fuente, blindaje parcial, curación, recuperación del atacante y esquiva |
| Hordas | Navegación compartida, separación, flanqueos, élites, grupos y límites de admisión |
| Jefes | Carga y golpe del Verdugo, derrame del Portador, abanico y minas del Coronel |
| Audio | Música adaptativa y 16 muestras sintetizadas incluidas en el APK |
| Compilación | SDK 35, Build Tools 34.0.0, Gradle 8.7, JDK 21 en la nube y bytecode JVM 17. El AGP 8.5.2 avisa que su máximo probado es API 34 |
| Pruebas | 31 pruebas JVM correctas, sin omisiones. Ensayo de presupuestos hasta R100, paso de una puerta, daño, regeneración y límites de mejoras |
| Distribución | APK debug local verificado con apksigner y zipalign. Solo se declara VIBRATE. La versión descargable desde main depende de la revisión del PR |

## Evidencia visual y de simulación

Se usó un proyecto de prueba temporal fuera del checkout con Paparazzi 1.3.5. El ensayo dibujó el menú, ajustes, selector, partidas de los tres sectores, jefes y mejoras, con superficies de 1280 × 720 y 1600 × 720. Las imágenes guardadas en [screens](screens/) proceden de ese renderizado. Se sustituyeron el audio de campo y las preferencias del dispositivo por dobles de prueba. Los estados de las rondas altas se alcanzaron adelantando el director.

En una ejecución de estrés de 1800 segundos simulados en Osario se observaron 64 enemigos simultáneos como máximo. Se inició en la ronda 31, se abrieron las puertas y se automatizaron movimiento y disparo con invulnerabilidad. El ensayo comprobó en cada paso el límite de enemigos y avisos y la posición finita del jugador. Los fotogramas de control se tomaron periódicamente. El ensayo mide la simulación, sin reproducir el coste de dibujar cada fotograma en un móvil.

## Continuación para Gemini Neon

1. Ejecuta las pruebas indicadas en [BUILD](BUILD.md). En un teléfono Android conserva la instalación y sus récords si la firma de la nueva APK difiere. Usa otro dispositivo o perfil de pruebas compatible.
2. Juega 30 minutos reales en un Galaxy S25. Registra tiempos de fotograma, memoria, temperatura y latencia en las tres calidades. Comprueba especialmente los picos con 60–64 enemigos y al entrar en un mapa.
3. Comprueba sticks simultáneos, mando físico, cambio de arma, interacción, pausa, regreso desde segundo plano, audio estéreo y vibración. Reabre la app para verificar que se mantienen los récords y las preferencias.
4. Ajusta la curva según [BALANCE](BALANCE.md). Revisa bloqueos al girar en pasillos y distingue bajas por cuerpo a cuerpo de bajas por ataques a distancia.
5. El arte actual usa sprites cenitales rotados y animación por capas, con caídas interpoladas. Ampliar variantes de ropa, animaciones de ataque, caída y esquiva y detalle ambiental específico de cada sala. La radio es una señal sintetizada sin locución.
