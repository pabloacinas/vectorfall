# VECTORFALL — Neon Twin-Stick Arcade Shooter para Android

**VECTORFALL** es un videojuego arcade nativo para Android (100% Kotlin, sin motores pesados, sin backend, sin cuentas, sin anuncios y 100% offline), inspirado en *Geometry Wars* y diseñado para partidas rápidas e intensas de 2 a 6 minutos en orientación horizontal (`sensorLandscape`), optimizado para pantallas AMOLED de alta densidad como el **Samsung Galaxy S25**.

---

## Metadatos del paquete

- **Application ID / Package**: `com.vectorfall.game`
- **Versión**: `1.0.0` (`versionCode = 1`)
- **minSdk**: `26` (Android 8.0+)
- **targetSdk / compileSdk**: `35` (Android 15)
- **Permisos**: Únicamente `android.permission.VIBRATE` (permiso normal para háptica opcional). Sin acceso a red ni recolección de datos.

---

## Controles

### Controles táctiles (Multitáctil)
- **Mitad izquierda de la pantalla**: Stick virtual flotante de movimiento.
- **Mitad derecha de la pantalla**: Stick virtual flotante de apuntado y disparo automático al superar la dead zone.
- **Botón `DASH` (inferior derecha)**: Impulso rápido con invulnerabilidad breve, estela fantasma y arco radial de cooldown.
- **Botón `EMP` (sobre Dash)**: Detona una bomba radial que elimina balas enemigas, minas y daña masivamente enemigos.
- **Botón `||` (superior derecha)**: Pausa.

### Mando físico (Xbox / DualSense / 8BitDo / Backbone)
- **Stick analógico izquierdo**: Movimiento (con dead zone radial configurable, por defecto `0.16`).
- **Stick analógico derecho**: Apuntar y disparar (soporta `AXIS_Z/AXIS_RZ` y `AXIS_RX/AXIS_RY`).
- **Dash**: `R1`, `A` o gatillo `L2`.
- **Bomba EMP**: `L1`, `B`, `X` o gatillo `R2`.
- **Pausa**: `Start` / `Select`.
- **Menús y selección de mejoras**: D-Pad / Stick izquierdo + `A` para confirmar + `B` para volver.

---

## Reglas, Enemigos y Mejoras Roguelite

- **Oleadas escalables**: El `WaveDirector` aumenta el presupuesto de enemigos, su vida y cadencia de aparición en cada oleada, utilizando portales con telegrafiado para evitar apariciones injustas.
- **6 tipos de enemigos + Jefe cada 5 oleadas**:
  1. **Perseguidor (Chaser)**: Rombo magenta que persigue al jugador.
  2. **Errante (Wanderer)**: Hexágono verde con trayectoria sinusoidal y rebote en bordes.
  3. **Divisor (Splitter)**: Cuadrado naranja que al morir se fragmenta en 2 perseguidores rápidos.
  4. **Cargador (Charger)**: Flecha roja que telegrafía una línea láser antes de embestir a gran velocidad.
  5. **Orbitador (Orbiter)**: Anillo violeta que orbita al jugador disparando plasma y bloquea disparos frontales con un escudo direccional.
  6. **Minero (Bomber)**: Octógono amarillo que siembra minas de proximidad y detona en área al morir.
  7. **Jefe (Arconte Vectorial — cada 5 oleadas)**: 3 fases/patrones de ataque (espiral radial, abanico dirigido e invocación de fragmentos) con barra de vida en el HUD.
- **Combo y Power-ups**: Cada baja aumenta el multiplicador (hasta `x16`) con barra de decaimiento. Los enemigos sueltan gemas de puntos, Cadencia Turbo, Disparo Triple, Overdrive, Escudo, Bomba EMP y Kit de Vida.
- **10 Mejoras Roguelite (1 a elegir entre 3 al superar cada oleada, acumulables)**:
  - Cadencia Turbo, Cañón en Abanico, Núcleo Sobrecargado, Perforación Láser, Rebote Vectorial, Impulso Fase, Propulsor Ágil, Barrera Reactiva, Pulso EMP+ y Atractor de Flujo.

---

## Arquitectura del Proyecto

```
app/src/main/java/com/vectorfall/game/
├── MainActivity.kt              # Ciclo de vida inmersivo, foco, soporte de mando y botón atrás
├── GameView.kt                  # SurfaceView puente entre Android y el motor
├── math/
│   ├── Vec2.kt                  # Operaciones vectoriales 2D sin alocaciones en el hot loop
│   └── Collisions.kt            # Colisiones círculo-círculo, segmento, arco de escudo y bordes
├── engine/
│   ├── GameConfig.kt            # Constantes de balance, arena, 60 FPS y capacidades de pools
│   ├── GameState.kt             # Estados de pantalla
│   ├── ObjectPool.kt            # Pool genérico pre-alocado para evitar GC durante la partida
│   ├── GameLoop.kt              # Hilo dedicado con timestep fijo (1/60s) y lockHardwareCanvas
│   └── GameEngine.kt            # Orquestador de simulación, IA, combates, cámara y UI
├── entities/
│   ├── Player.kt, Enemy.kt, Projectile.kt, Pickup.kt, Mine.kt, Particle.kt
├── waves/
│   ├── WaveDirector.kt          # Escalado de oleadas, desbloqueo progresivo y jefes cada 5
│   ├── ComboSystem.kt           # Racha, multiplicador y decaimiento
│   └── Cooldown.kt              # Temporizador determinista de habilidades
├── upgrades/
│   └── Upgrade.kt               # Catálogo de 10 mejoras roguelite y gestor de draft 1-de-3
├── input/
│   ├── InputState.kt, TouchController.kt, GamepadController.kt
├── render/
│   ├── NeonGrid.kt              # Rejilla vectorial masa-muelle deformable por explosiones
│   └── NeonRenderer.kt          # Render neón por capas, HUD, viñeta, flashes y menús
├── audio/
│   ├── AudioSynthEngine.kt      # Síntesis PCM local (SFX + música synthwave procedural a 124 BPM)
│   └── HapticsManager.kt        # Vibración opcional vía VibrationEffect
└── persistence/
    └── PersistenceManager.kt    # SharedPreferences local (récord, estadísticas y ajustes)
```

---

## Compilar y colaborar

- [Compilación, dependencias y CI](docs/BUILD.md)
- [Instrucciones para colaboradores y asistentes de IA](AGENTS.md)
- [Instrucciones para Gemini](GEMINI.md)

`./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug` ejecuta las pruebas y genera `app/build/outputs/apk/debug/app-debug.apk` una vez preparado el SDK.

--- 

## Tests Unitarios Incluidos (`app/src/test/java/com/vectorfall/game/`)

- `Vec2Test.kt`: suma, resta, escalado, normalización, vector cero, clamp y diferencia angular.
- `CollisionsTest.kt`: colisión círculo-círculo, círculo-segmento (anti-tunneling), clamping de arena y arco de escudo del Orbitador.
- `WaveDirectorTest.kt`: escalado de presupuesto/vida/intervalo, desbloqueo de los 6 tipos de enemigo y spawn de jefe cada 5 oleadas.
- `ComboSystemTest.kt`: escalado de multiplicador, decaimiento por tiempo y penalización al recibir daño.
- `UpgradeManagerTest.kt`: catálogo >= 8 mejoras, draft de 3 opciones únicas y acumulación de estadísticas.
- `CooldownTest.kt`: disparo, progreso, expiración y reinicio de cooldowns.

---

## Límites de la verificación

El objetivo del motor es 60 FPS. Que compile o pasen las pruebas JVM no confirma rendimiento, controles ni compatibilidad de mandos en un Galaxy S25 físico. La app solo declara el permiso normal de vibración.
