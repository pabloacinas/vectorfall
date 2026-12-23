# Registro de recursos de Operación Ceniza

Todo el material se incluye localmente. Esta versión incorpora arte generado para el proyecto y recursos procedurales. No incorpora archivos extraídos de juegos comerciales, grabaciones de terceros ni paquetes descargados de catálogos externos.

| Archivo | Origen y uso | Tratamiento |
|---|---|---|
| cover.png | Imagen generada con OpenAI para esta implementación | Portada del operador ante el refugio, escalada al tamaño de la pantalla |
| sectors.png | Imagen generada con OpenAI | Tres panoramas horizontales, selección por región |
| surfaces.png | Imagen generada con OpenAI | Tres muestras verticales repetidas en espejo sobre el suelo |
| sector-kit.png | Generado con OpenAI para el juego | 4 × 4, equipos, dispensadores y coberturas |
| ground-kit.png | Generado con OpenAI para el juego | 4 × 4, estaciones, botiquín y detalles de suelo |
| emblems.png | Generado con OpenAI para el juego | 4 × 4, ventajas y recogibles |
| arsenal.png | Generado con OpenAI para el juego | 2 × 4, siete armas y cuchillo |
| props.png | Imagen generada con OpenAI | Nueve objetos con transparencia en matriz 3 × 3 |
| operators.png y floor0.jpg a floor2.jpg | Gráficos originales producidos con tools/atlas.py | Atlas y terrenos de calidad baja |
| field0.wav a field15.wav | Síntesis original de tools/sound.py | PCM mono a 24 kHz. Armas 0–6, latido 7, paso 8, puerta 9, sirena 10, infectado 11, jefes 12–14 y señal de radio 15 |
| Iconos XML | Dibujo vectorial original del proyecto | Casco de CENIZA-1 |
| docs/screens | Fotogramas de la app dibujados con Paparazzi durante la revisión | Evidencia visual de la rama |

Los dos generadores se ejecutan desde la raíz con Python 3, NumPy y Pillow. No son dependencias de la aplicación ni de la compilación. El material generado con OpenAI está sujeto a las condiciones de uso aplicables a la cuenta. No se le asigna una licencia externa ni se presupone exclusividad. Los recursos creados en código se entregan junto al proyecto. Para futuras incorporaciones externas, registrar autor, enlace, licencia, permiso de redistribución, cambios y atribución antes de añadirlas al APK.

## Laboratorio 3D · Búnker 17

Los nueve GLB en `app/src/main/assets/models3d/` son modelos originales procedurales generados con Blender 4.3.2 para VECTORFALL. Geometría, paleta por vértice, pivotes y movimientos definidos en [generate_assets.py](../tools/blender/generate_assets.py). Sin modelos, texturas, imágenes generativas ni bibliotecas de animaciones de terceros. [Inventario](../tools/blender/asset_manifest.json).

Las vistas en `docs/screens/3d-slice/` proceden de esos GLB. Cycles produjo los renders y ImageMagick montó la hoja de contacto con DejaVu Sans Bold del sistema. La vista técnica sala-mesa.png se obtuvo con Mesa y los shaders del proyecto. Ninguna vista se empaqueta en el APK.

## Laboratorio 3D · Complejo Hélix

Los nueve GLB adicionales (`helix_floor.glb`, `helix_lane.glb`, `helix_wall.glb`, `helix_gate.glb`, `helix_capsule.glb`, `helix_console.glb`, `helix_purge.glb`, `helix_crate.glb`, `helix_zombie.glb`) en `app/src/main/assets/models3d/` son modelos originales procedurales generados con Blender 4.0.2 mediante [generate_assets.py](../tools/blender/generate_assets.py), reutilizando la paleta clínica y `ceniza.glb` sin modelos, texturas ni imágenes externas. [Inventario](../tools/blender/asset_manifest.json).

Las vistas en `docs/screens/3d-slice-helix/` proceden de esos GLB: Cycles produjo los renders individuales y `sala-blender.png`, ImageMagick montó `contacto.png` con DejaVu Sans Bold, y `sala-mesa.png` se obtuvo con Mesa ES 2.0 usando los shaders exactos de `LabRenderer.kt`. Ninguna vista se empaqueta en el APK.

## Migración 3D completa (los tres mapas y entidades)

Los 61 GLB adicionales generados en `app/src/main/assets/models3d/` (total acumulado de **79 GLB**, **49 928 triángulos únicos** y **4 459 076 bytes**) son modelos originales procedurales creados exclusivamente en Blender 4.0.2 mediante los módulos [kit_common.py](../tools/blender/kit_common.py), [kit_maps.py](../tools/blender/kit_maps.py), [kit_stations.py](../tools/blender/kit_stations.py), [kit_enemies.py](../tools/blender/kit_enemies.py) y [generate_assets.py](../tools/blender/generate_assets.py). No incorporan modelos de terceros, texturas externas, Tripo, Meshy, Magnific ni imágenes generadas con IA. Inventario completo en [asset_manifest.json](../tools/blender/asset_manifest.json).

Las hojas de contacto en `docs/screens/3d-full/` (`contacto-mapas.png`, `contacto-estaciones.png`, `contacto-enemigos.png`, `contacto-armas.png`) se renderizaron con Blender Cycles y se montaron con ImageMagick y DejaVu Sans Bold. Las vistas técnicas `bunker-mesa.png`, `helix-mesa.png` y `osario-mesa.png` se generaron en Linux con Mesa ES 2.0 usando los shaders exactos de `WorldGlRenderer.kt`. Ninguna imagen de `docs/screens/` se empaqueta en el APK.

## Texturas PBR CC0, VFX y miniaturas 3D (corrección visual Búnker 17)

Todas las texturas añadidas en `app/src/main/assets/textures3d/` y los atlas de interfaz 3D se generan mediante [build_textures.py](../tools/blender/build_textures.py) y [render_ui_icons.py](../tools/blender/render_ui_icons.py) a partir de recursos CC0 verificados o propios del repositorio (sin SDK de Unity/Godot ni nuevas imágenes generativas):

| Archivo | Origen y licencia | Uso y tratamiento |
|---|---|---|
| `textures3d/bunker_floor_albedo.jpg`, `bunker_floor_nrm.jpg` | Poly Haven · `damaged_concrete_floor` (CC0 1.0, https://polyhaven.com/a/damaged_concrete_floor) | Albedo (con AO integrado) y normal GL del suelo de hormigón de Búnker 17, 512×512 JPEG |
| `textures3d/bunker_wall_albedo.jpg`, `bunker_wall_nrm.jpg` | ambientCG · `Concrete042D` (CC0 1.0, https://ambientcg.com/view?id=Concrete042D) | Albedo (con AO integrado) y normal GL de muros y zanjas de hormigón armado de Búnker 17, 512×512 JPEG |
| `textures3d/bunker_metal_albedo.jpg`, `bunker_metal_nrm.jpg` | ambientCG · `Metal064` (CC0 1.0, https://ambientcg.com/view?id=Metal064) | Desgaste y óxido metálico en compuertas, blindados, cajas, estaciones y equipo, 512×512 JPEG |
| `textures3d/bunker_decals.png` | Reutilizado de `app/src/main/assets/ground-kit.png` (recurso existente del repo) | Atlas RGBA 2×2 (512×512): huellas de neumáticos en barro, sacos/escombros, flecha desgastada y casquillos |
| `textures3d/vfx_atlas.png` | Kenney · Particle Pack 1.1 (CC0 1.0, https://github.com/Calinou/kenney-particle-pack, `LICENSE.txt` verificado CC0) | Atlas RGBA 4×4 (512×512) con `muzzle_01/02/05`, `flare_01`, `smoke_01/04/07`, `dirt_02`, `fire_01/02`, `flame_02`, `scorch_01`, `spark_01/05`, `trace_01` y `circle_02` |
| `ui_weapons_3d.png`, `ui_stations_3d.png` | Renders Cycles propios de los GLB del repositorio mediante `tools/blender/render_ui_icons.py` | Miniaturas 3D transparentes de las 8 armas y 12 estaciones para HUD, tienda y plano táctico |


