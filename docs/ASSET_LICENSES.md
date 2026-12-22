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
