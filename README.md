# VECTORFALL — Modo Zombies Neon Twin-Stick Arcade para Android

**VECTORFALL** es un videojuego arcade nativo para Android (100% Kotlin, sin motores pesados, sin backend, sin cuentas, sin anuncios y 100% offline), que fusiona el frenesí neón twin-stick de *Geometry Wars* con la progresión clásica del **modo Zombies** (mapas multizona, puertas comprables con Esencia, interruptor de energía, Caja Misteriosa, Pack-a-Punch, máquinas de Perks, trampas, armas maravilla y rondas especiales). Diseñado en orientación horizontal (`sensorLandscape`) para pantallas AMOLED de alta densidad como el **Samsung Galaxy S25**.


## Descargar para Android

**[Descargar el último APK de main](https://github.com/pabloacinas/vectorfall/releases/latest/download/VECTORFALL.apk)**

Abre el enlace con tu sesión de GitHub iniciada. Descarga `VECTORFALL.apk` directamente, sin descomprimir. GitHub Actions lo actualiza cuando una compilación de `main` pasa los tests y la verificación de firma. Es un APK de pruebas. Si Android no puede actualizar tu instalación por una firma distinta, no la desinstales si quieres conservar el progreso.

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
- **Botón contextual inferior central**: Aparece automáticamente al acercarte a puertas láser, Caja Misteriosa, Interruptor de Energía, Pack-a-Punch, máquinas de Perks, armas de pared, trampas o teletransportadores.
- **Botón `ARMA` (inferior derecha, junto a Dash)**: Muestra el arma activa (y estrella si está mejorada con Pack-a-Punch) y permite alternar entre tus 2 armas.
- **Botón `DASH` (inferior derecha)**: Impulso rápido con invulnerabilidad breve, estela fantasma y arco radial de cooldown.
- **Botón `EMP` (sobre Dash)**: Detona una bomba radial que elimina balas enemigas, minas y daña masivamente enemigos.
- **Botón `||` (superior derecha, junto al minimapa táctico)**: Pausa.

### Mando físico (Xbox / DualSense / 8BitDo / Backbone)
- **Stick analógico izquierdo**: Movimiento (con dead zone radial configurable, por defecto `0.16`).
- **Stick analógico derecho**: Apuntar y disparar (soporta `AXIS_Z/AXIS_RZ` y `AXIS_RX/AXIS_RY`).
- **Interactuar / Comprar / Activar**: `X` (o `E` / `F` en teclado).
- **Cambiar de arma**: `Y` (o `Q` en teclado).
- **Dash**: `R1`, `A` o gatillo `L2`.
- **Bomba EMP**: `L1`, `B` o gatillo `R2`.
- **Pausa**: `Start` / `Select`.
- **Menús, selector de mapa y mejoras**: D-Pad / Stick izquierdo + `A` para confirmar + `B` para volver.

---

## Modo Zombies: Mapas, Armas, Perks y Enemigos

### 3 Mapas Multizona con Puertas, Trampas y Banda Sonora Propia
1. **BUNKER NEÓN** *(Clásico — 3200×1920)*: 4 alas conectadas por puertas láser (`750–1250 PTS`), pilares tácticos, Caja Misteriosa en Armería Norte, Pack-a-Punch en Reactor Sur, Interruptor de Energía en Bóveda Este y 2 trampas eléctricas.
2. **NÚCLEO HYPERION** *(Táctico — 3400×2040)*: Complejo industrial en anillo con cámara central del núcleo, teletransportadores cuánticos de emergencia con onda de choque, 6 puertas y 4 Perks.
3. **CATACUMBAS VECTOR** *(Extremo — 3600×2160)*: Cripta central rodeada de 4 cámaras abisales, pasillos estrechos, doble trampa de arco, teletransportador y Pack-a-Punch en la Forja Subterránea.

### Economía, Arsenal (7 Armas + Pack-a-Punch) y Perks
- **Esencia (`PTS`)**: Cada impacto otorga `+10 PTS` y cada baja otorga Esencia según enemigo y multiplicador (`x2` durante Doble Puntos) para abrir puertas y mejorar equipo.
- **7 Armas (2 ranuras equipables) + Pack-a-Punch (`3000 PTS`)**:
  - **Pulso MK-I** → *Solaris Omega*
  - **Subfusil Vortex** → *Tempestad Vector*
  - **Escopeta Fractal** → *Nova Disruptor*
  - **Cañón Railgun** → *Lanza Hyperion* (perforación masiva)
  - **Lanzaplasma** → *Supercolapso* (explosión en área)
  - **Arco Tesla** *(Arma Maravilla)* → *Wunderwaffe-V* (rayos eléctricos encadenados)
  - **Ray-Vector X** *(Arma Maravilla)* → *Ray-Vector MK-II* (anillos explosivos de alta potencia)
- **4 Máquinas Perk-a-Core** (se encienden con el Interruptor de Energía):
  - **Jugger-Core** (+2 Vidas máx, cura total y +1 Escudo máx)
  - **Speed-Flux** (+28% cadencia y recarga rápida de Dash)
  - **Double-Pulse** (+1 proyectil y +35% daño global)
  - **Stamin-Drive** (+22% velocidad y Dash extendido)
- **Drops icónicos de Zombies**: `INSTA-KILL`, `DOBLE PUNTOS x2`, `KABOOM (Nuke)` y `CARGA MÁXIMA`, junto a gemas, Overdrive, Escudo, EMP y Kit de Vida.
- **10 Mejoras Roguelite (1 a elegir entre 3 al superar cada ronda, acumulables)** combinables con las compras del mapa.

### Enemigos, Rondas de Sabuesos y 3 Jefes Rotativos
- **8 arquetipos de enemigos**: Zombi Vector (Perseguidor), Errante Tóxico, Divisor Parásito, Sabueso Láser (Cargador), Centinela Escudo (Orbitador), Necro-Minero, **Bruto Blindado** (desde ronda 6, con ondas de choque) y **Espectro Fase** (desde ronda 7, teletransporte lateral).
- **Rondas de Sabuesos** (rondas 4, 9, 14...): Emboscadas rápidas con niebla carmesí y premio garantizado de Carga Máxima.
- **3 Jefes rotativos cada 5 rondas**: **Arconte Vectorial**, **Coloso Necro-Núcleo** y **Leviatán Abisal**.

### Audio Procedural Adaptativo
- 3 bandas sonoras Dark Synthwave / Cyber-Industrial (una por mapa) con capas verticales dinámicas según la intensidad del combate (pad atmosférico → bajo octavado + bombo/caja/hi-hats → melodía lead → modo Jefe/Sabuesos), además de efectos sintetizados para rondas, puertas, Caja Misteriosa, Energía, Pack-a-Punch, arcos Tesla y confirmaciones de baja.

---

## Arquitectura del Proyecto

```
app/src/main/java/com/vectorfall/game/
├── MainActivity.kt              # Ciclo de vida inmersivo, foco, soporte de mando y botón atrás
├── GameView.kt                  # SurfaceView puente entre Android y el motor
├── math/
│   ├── Vec2.kt                  # Operaciones vectoriales 2D sin alocaciones en el hot loop
│   └── Collisions.kt            # Colisiones círculo-círculo, segmento, arco de escudo y muros AABB
├── maps/
│   └── ZombieMap.kt             # 3 mapas multizona, puertas, energía, estaciones interactivas y colisiones
├── weapons/
│   └── Weapon.kt                # Catálogo de 7 armas (incl. Wonder Weapons + Pack-a-Punch) y 4 Perks
├── engine/
│   ├── GameConfig.kt            # Constantes de balance, pools y parámetros base
│   ├── GameState.kt             # Estados de pantalla (incl. MAP_SELECT)
│   ├── ObjectPool.kt            # Pool genérico pre-alocado para evitar GC durante la partida
│   ├── GameLoop.kt              # Hilo dedicado con timestep fijo (1/60s) y lockHardwareCanvas
│   └── GameEngine.kt            # Orquestador de simulación Zombies, IA, economía, armas y UI
├── entities/
│   ├── Player.kt, Enemy.kt, Projectile.kt, Pickup.kt, Mine.kt, Particle.kt
├── waves/
│   ├── WaveDirector.kt          # Escalado de rondas, Sabuesos, Brutos/Espectros y 3 jefes rotativos
│   ├── ComboSystem.kt           # Racha, multiplicador y decaimiento
│   └── Cooldown.kt              # Temporizador determinista de habilidades
├── upgrades/
│   └── Upgrade.kt               # Catálogo de 10 mejoras roguelite y gestor de draft 1-de-3
├── input/
│   ├── InputState.kt, TouchController.kt, GamepadController.kt
├── render/
│   ├── NeonGrid.kt              # Rejilla vectorial masa-muelle deformable con culling y temas por mapa
│   └── NeonRenderer.kt          # Render neón, mapas, estaciones, rayos Tesla, hitmarkers, minimapa y menús
├── audio/
│   ├── AudioSynthEngine.kt      # Síntesis PCM local (SFX + 3 temas adaptativos Dark Synthwave/Industrial)
│   └── HapticsManager.kt        # Vibración opcional vía VibrationEffect
└── persistence/
    └── PersistenceManager.kt    # SharedPreferences local (récord global, mejor ronda por mapa y ajustes)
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
- `WaveDirectorTest.kt`: escalado de presupuesto/vida/intervalo, desbloqueo de los 6 tipos base y spawn de jefe cada 5 rondas.
- `ComboSystemTest.kt`: escalado de multiplicador, decaimiento por tiempo y penalización al recibir daño.
- `UpgradeManagerTest.kt`: catálogo >= 8 mejoras, draft de 3 opciones únicas y acumulación de estadísticas.
- `CooldownTest.kt`: disparo, progreso, expiración y reinicio de cooldowns.
- `ZombieMapTest.kt`: validación de los 3 mapas, estaciones obligatorias, spawn libre de colisiones, bloqueo de puertas/muros y activación de Energía para Pack-a-Punch.
- `WeaponsAndPerksTest.kt`: equipamiento/cambio de armas, escalado Pack-a-Punch, Caja Misteriosa, aplicación sin duplicados de los 4 Perks, rondas de Sabuesos, Brutos/Espectros y jefes rotativos.

---

## Límites de la verificación

El objetivo del motor es 60 FPS. Que compile o pasen las pruebas JVM no confirma rendimiento, controles ni compatibilidad de mandos en un Galaxy S25 físico. La app solo declara el permiso normal de vibración.
