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
