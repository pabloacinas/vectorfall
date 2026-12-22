# Laboratorio 3D · Búnker 17

En el menú principal elige **Laboratorio 3D**. Arrastra en la mitad izquierda para moverte y en la derecha para apuntar y disparar. Con mando usa los dos sticks. Elimina a los tres zombis. Las cajas, los barriles y la terminal bloquean el paso y los disparos. La compuerta queda cerrada. Toca al terminar o pulsa A para repetir. Sal con **SALIR**, Atrás o B. La prueba usa un único fusil sin recarga y no guarda progreso.

![Vista técnica con los shaders del laboratorio](../../docs/screens/3d-slice/sala-mesa.png)

Prueba de encuadre independiente con Mesa ES 2.0 a 640 × 360. Se cargaron los GLB en pose base y los shaders de LabRenderer con un programa temporal en Linux. Esta vista no incluye Android, HUD ni animaciones. Se conserva como evidencia puntual fuera del lote de Blender.

![Hoja de contacto de Blender](../../docs/screens/3d-slice/contacto.png)

[Previsualización de la sala en Cycles](../../docs/screens/3d-slice/sala-blender.png). La iluminación, las sombras y el margen de cámara difieren del visor GLES.

## Regenerar desde la raíz del repositorio

En Debian 13 con acceso a los paquetes del sistema, ejecuta el primer comando como root o con sudo disponible. Para reproducir los GLB usa Blender 4.3.2. El script comprueba la versión mínima 4.3. El montaje requiere ImageMagick y DejaVu Sans Bold.

```bash
bash tools/blender/setup_cloud.sh
blender -b --factory-startup --python-exit-code 1 --python tools/blender/generate_assets.py
blender -b --factory-startup --python-exit-code 1 --python tools/blender/render_previews.py
```

El segundo comando sobrescribe los nueve GLB y [el manifiesto](asset_manifest.json). El tercero los reimporta, comprueba los triángulos y produce las vistas PNG y una sola hoja de contacto con semilla fija. El archivo [room.txt](../../app/src/main/assets/models3d/room.txt) es una entrada versionada con posiciones y huellas en los ejes X y Z. Conserva este archivo al regenerar. Los PNG pueden variar entre versiones de Cycles o CPU.

El workflow manual **Blender kit** genera el artefacto `bunker-blender`. GitHub habilita el disparador manual cuando el workflow existe en la rama predeterminada. El CI Android normal usa los GLB versionados.

## Decisiones técnicas

OpenGL ES 2.0 y GLSurfaceView ya están disponibles en Android. Una actividad privada carga el kit solo al entrar. El modo 2D conserva su renderizador, dependencias y reglas. Se reutilizan TouchController, GamepadController, Vec2 y Collisions. La simulación trabaja en XZ con pasos máximos de 1/60 s. El apuntado compensa la proyección ortográfica a 49°. Los zombis consultan las distancias precalculadas entre esquinas de cobertura.

Cada modelo comparte un VBO entre instancias. El lector está limitado al formato que exporta el script desde mallas de Blender trianguladas. Usa triángulos sin índices, posición y normal float, color lineal RGBA8 y 28 bytes por vértice. No admite GLB arbitrarios. Los nodos rígidos independientes evitan pesos y esqueletos. Idle, Walk y Attack contienen 17 claves uniformes de rotación local Z por articulación. Android interpola los ángulos de estos arcos cortos. Los enemigos desaparecen al morir. El suelo recibe sombras de contacto aproximadas.

## Verificación local

- Dos generaciones con Blender 4.3.2 dieron SHA-256 idénticos para los nueve GLB y el manifiesto. En total suman 539 876 bytes y 6 000 triángulos únicos. La escena reutiliza piezas.
- `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug` completado con 42 pruebas, incluidas cuatro de cobertura, límites, persecución y victoria o derrota con reinicio. APK debug local de 26 328 146 bytes. Firma v2 y alineación verificadas. Único permiso declarado, VIBRATE.
- Se comprobó el enlace de los shaders y el dibujo en Mesa. Sin emulador ni dispositivo Android disponible. Queda probar arranque, controles, pausa, salida, legibilidad y fluidez en el teléfono. En el Galaxy S25 conviene comparar FPS y temperatura con el modo 2D tras varias repeticiones.

Recomiendo probar esta sala en hardware antes de ampliar el kit. La silueta y el volumen se distinguen en la vista técnica. El coste de varias decenas de enemigos y la comodidad al apuntar siguen abiertos.

---

# Laboratorio 3D · Complejo Hélix

En el menú principal elige **LAB 3D · COMPLEJO HÉLIX** junto a **LAB 3D · BÚNKER 17**. Reutiliza el mismo cargador GLB (`KitMesh`), simulación planar XZ (`LabWorld`) y renderizador OpenGL ES 2.0 (`LabRenderer`), añadiendo:

- **Cámara 2.5D en perspectiva suave** (31°–34° FOV, inclinación de 38°) y escala `1.18×` en actores (`ceniza.glb` reutilizado y `helix_zombie.glb`).
- **Iluminación clínica y atmósfera**: luz clave azul fría, reflejo cian, realce emisivo en elementos cian/alarma, foco rojo en la compuerta norte, oclusión ambiental en bordes suelo-muro, niebla de distancia y viñeta sutil.
- **Estación de purga interactiva** (`helix_purge`, centro de la sala): al acercarse y pulsar **ACTIVAR PURGA [X]** (táctil, botón `X` en mando o `E`/`F` en teclado), lanza una onda criogénica que ralentiza al 15 % e impide atacar a los zombis cercanos durante 4 segundos, con 14 segundos de recarga y feedback visual de congelación.
- **Animaciones de `helix_zombie`**: usa exactamente el mismo esquema de nodos rígidos con pivotes raíz (`Torso`, `Head`, `LegR`, `LegL`, `ArmR`, `ArmL`) y tres clips (`Idle` 2,0 s, `Walk` 0,8 s, `Attack` 0,62 s) con 17 claves uniformes de rotación local Z interpoladas linealmente en `KitMesh.draw`.

![Vista técnica de Complejo Hélix con los shaders del laboratorio](../../docs/screens/3d-slice-helix/sala-mesa.png)

Vista técnica independiente obtenida en Linux con Mesa ES 2.0 (960 × 540) cargando los GLB en pose base y los shaders exactos de `LabRenderer.kt`. No es una captura de Android y no incluye HUD ni animaciones.

![Hoja de contacto de Complejo Hélix en Blender](../../docs/screens/3d-slice-helix/contacto.png)

[Previsualización de Complejo Hélix en Cycles](../../docs/screens/3d-slice-helix/sala-blender.png) (render offline de Blender Cycles; la iluminación y sombras difieren del visor GLES).

## Cambios mínimos del pipeline y verificación

- `setup_cloud.sh` añade `python3-numpy` (omitido por `--no-install-recommends` en Ubuntu 24.04 y requerido por `io_scene_gltf2` en `render_previews.py`) y relaja el mínimo de versión a Blender `>= 4.0.0` (probado en Ubuntu 24.04 con Blender 4.0.2).
- `render_previews.py` deja vacío `ShaderNodeVertexColor.layer_name` para usar el atributo activo de color por vértice en cualquier versión de Blender 4.x y genera ambas carpetas (`3d-slice/` y `3d-slice-helix/`).
- **Inventario total**: 18 modelos GLB (`9` Búnker: 6 000 triángulos / 539 876 bytes; `9` Hélix: 8 892 triángulos / 767 552 bytes; total: **14 892 triángulos únicos** y **1 307 428 bytes**).
- **Tests y APK**: 44 pruebas JVM en verde (incluyendo 6 en `LabWorldTest` con colisiones, purga de 4 s, recarga y limpieza de sala). APK debug local de **26 484 073 bytes**, firma v2 y `zipalign` verificados, permiso único `VIBRATE`.
- **Pendiente en hardware real**: rendimiento (FPS), temperatura, precisión de controles táctiles/mando en perspectiva 38°, legibilidad del botón contextual de purga y comportamiento tras pausa/reanudación en Android (Galaxy S25).

---

# Migración 3D completa (los tres mapas)

Sobre la base de los dos laboratorios, los módulos procedurales en `tools/blender/` se ampliaron para cubrir el juego real completo (**Búnker 17**, **Complejo Hélix** y **Osario**) con el mismo perfil glTF 2.0 binario (triángulos sin índices, normales planas, color lineal RGBA8 por vértice, 28 bytes/vértice, pivotes raíz y 17 claves uniformes de rotación local Z en `Idle`, `Walk` y `Attack`).

## Estructura modular y regeneración

- [kit_common.py](kit_common.py): paleta compartida (`PALETTE`/`RGB`), constructores de geometría (`part`, `loft`, `bevel_box`, `tube`, `cone`, `limb`, `diamond`, `wheel`), `motion(...)` (`hero`, `zombie`, `hound`, `crawler`, `heavy`) y exportador `export(...)`.
- [kit_maps.py](kit_maps.py): `map_bunker` (8), `map_helix` (6) y `map_osario` (9).
- [kit_stations.py](kit_stations.py): `stations` (11 estaciones) y `arsenal` (8 armas centradas en origen apuntando a `+X`, 5 recogibles y `prop_mine`).
- [kit_enemies.py](kit_enemies.py): `enemies` (9 enemigos/jefes + `enemy_crypt_zombie`, `enemy_hound`, `enemy_parasite` y `elite_plate`).
- [generate_assets.py](generate_assets.py): conserva los 18 GLB originales de los laboratorios, invoca los módulos anteriores y escribe [asset_manifest.json](asset_manifest.json).

Comandos de regeneración desde la raíz del repositorio:

```bash
blender -b --factory-startup --python-exit-code 1 --python tools/blender/generate_assets.py
blender -b --factory-startup --python-exit-code 1 --python tools/blender/render_previews.py
```

Total verificado en `asset_manifest.json`: **79 GLB**, **49 928 triángulos únicos**, **4 459 076 bytes**:

| Grupo | Modelos | Triángulos únicos | Tamaño (bytes) |
|---|---:|---:|---:|
| `bunker` (lab) | 9 | 6 000 | 539 876 |
| `helix` (lab) | 9 | 8 892 | 767 552 |
| `map_bunker` | 8 | 4 904 | 418 492 |
| `map_helix` | 6 | 3 528 | 301 184 |
| `map_osario` | 9 | 5 380 | 459 256 |
| `stations` | 11 | 5 000 | 429 208 |
| `arsenal` | 14 | 2 904 | 255 780 |
| `enemies` | 13 | 13 320 | 1 287 728 |
| **Total** | **79** | **49 928** | **4 459 076** |

## Previews y vistas técnicas

- **Hojas de contacto en Blender Cycles** (no son capturas de Android): [contacto-mapas.png](../../docs/screens/3d-full/contacto-mapas.png), [contacto-estaciones.png](../../docs/screens/3d-full/contacto-estaciones.png), [contacto-enemigos.png](../../docs/screens/3d-full/contacto-enemigos.png) y [contacto-armas.png](../../docs/screens/3d-full/contacto-armas.png).
- **Vistas técnicas en Mesa ES 2.0** (960 × 540, usando los shaders exactos de `WorldGlRenderer.kt`, sin HUD ni animaciones; tampoco son capturas de Android): [bunker-mesa.png](../../docs/screens/3d-full/bunker-mesa.png), [helix-mesa.png](../../docs/screens/3d-full/helix-mesa.png) y [osario-mesa.png](../../docs/screens/3d-full/osario-mesa.png).

## Arquitectura `render3d` y verificación

- Paquete `app/src/main/java/com/vectorfall/game/render3d/`: `GlbData.kt`, `Camera3D.kt`, `MapScene3D.kt`, `Mesh3D.kt`, `FxBatch3D.kt`, `FrameSnapshot3D.kt` y `WorldGlRenderer.kt`.
- `GameView.kt` compone `GLSurfaceView` + capa `View` transparente para HUD, menús y rótulos 2D proyectados mediante `GameEngine.render3DOverlay(...)`. No se modificó la lógica de simulación ni el estado guardado.
- **Pruebas JVM**: **47 pruebas** (`0` fallos, `0` errores, `0` omitidas), incluyendo `3` en `Render3DTest` y `6` en `LabWorldTest`.
- **APK debug local**: **27 176 127 bytes**, firma v2 y `zipalign -c 4` verificados, paquete `com.vectorfall.game` y único permiso `android.permission.VIBRATE`.
- **Pendiente en hardware real (Galaxy S25)**: FPS, temperatura, controles multitáctiles y de mando con cámara a 43° y láser táctico, pausa/reanudación y audio.

