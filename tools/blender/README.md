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
