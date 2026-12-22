# VECTORFALL — Operación Ceniza

Juego de supervivencia zombi con cámara cenital para Android. Controla a CENIZA-1, un operador enviado a contener el brote en tres instalaciones. Lucha por rondas, abre compuertas y activa el generador para mejorar tus armas. Kotlin nativo, horizontal, sin anuncios, cuentas, red ni telemetría.

En la rama experimental, entra en **Laboratorio 3D** desde el menú principal. [Controles, vistas y regeneración con Blender](tools/blender/README.md). El APK de esta prueba está en el artefacto `vectorfall-debug` del PR.

![Operación Ceniza](docs/screens/bunker.png)

## Descargar para Android

Para probar una rama en revisión, abre su PR, entra en **Android debug** y descarga el artefacto `vectorfall-debug` de la ejecución que corresponda a su último commit. El enlace siguiente siempre apunta a la versión publicada desde `main`.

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
- **Botón contextual inferior central**: Aparece automáticamente al acercarte a compuertas, suministros, generador, banco de armas, dispensadores, expositores, trampas o plataformas.
- **Botón `ARMA` (inferior derecha, junto a EVADIR)**: Muestra el arma activa (y estrella si está mejorada en el banco de armas) y permite alternar entre tus 2 armas.
- **Botón `EVADIR` (inferior derecha)**: Impulso rápido con invulnerabilidad breve, polvo y arco radial de cooldown.
- **Contador de munición**. Tócalo para recargar. Al vaciar el cargador se inicia la recarga automática.
- **GRANADA**. Toca para lanzar hacia la mira o mantén pulsado, arrastra para apuntar y suelta. Explota a los 1,2 s.
- **Botón `||` (superior derecha, junto al minimapa táctico)**: Pausa.

### Mando físico (Xbox / DualSense / 8BitDo / Backbone)
- **Stick analógico izquierdo**: Movimiento (con dead zone radial configurable, por defecto `0.16`).
- **Stick analógico derecho**: Apuntar y disparar (soporta `AXIS_Z/AXIS_RZ` y `AXIS_RX/AXIS_RY`).
- **Interactuar / Comprar / Activar**: `X` (o `E` / `F` en teclado).
- **Cambiar de arma**: `Y` (o `Q` en teclado).
- **Esquiva**: `R1`, `A` o gatillo `L2`.
- **Recarga** con el stick derecho (R3).
- **Granada de fragmentación**: `L1`, `B` o gatillo `R2`.
- **Pausa**: `Start` / `Select`.
- **Menús, selector de mapa y mejoras**: D-Pad / Stick izquierdo + `A` para confirmar + `B` para volver.

---

## Sectores y rutas

En **Pausa → Guía** toca una estación en el plano o recorre los puestos con la cruceta. El círculo ámbar señala tu selección. El punto blanco indica dónde estás.

| Mapa | Recorrido | Interacción propia |
|---|---|---|
| [Búnker 17](docs/screens/plano-bunker.png) | Hangar, patio de blindados y muelles. Diez puertas entre seis sectores. | Abre los alijos una vez por partida para recuperar una placa y hasta dos cargadores de reserva. |
| [Complejo Hélix](docs/screens/plano-helix.png) | Un anillo exterior y dos puentes permiten rodear el núcleo. | La purga cuesta 450 puntos y congela a los enemigos cercanos durante cuatro segundos. Los jefes se recuperan antes. |
| [Osario](docs/screens/plano-osario.png) | Los pasos entre criptas conectan el santuario, el panteón y el campanario. | Activa un brasero por 600 puntos para quemar a la horda cercana. |

Las purgas y los braseros necesitan 30 segundos para recargarse. Su efecto se detiene ante las paredes.

## Cómo sobrevivir

- Al pulsar Jugar por primera vez puedes entrenar en Búnker 17. Repite desde Cómo jugar o sal desde la pausa. El entrenamiento tiene su propio inventario y no guarda récords.
- Empiezas con 100 HP, sin blindaje, dos granadas y 500 puntos. Tras seis segundos sin recibir daño recuperas 15 HP por segundo. Compra o recoge hasta dos placas.
- Busca el signo + verde para comprar munición, placas y granadas. Si agotas ambas armas, apunta para usar el cuchillo.
- La llave inglesa naranja señala la mesa de accesorios del norte. Cada arma admite dos. Cuando está llena, el siguiente sustituye al más antiguo sin reembolso. Los dispensadores azules ofrecen parejas de ventajas, con un máximo de cuatro equipadas.
- Activa el generador para usar el banco violeta. Sus tres niveles cuestan 5000, 12 500 y 25 000 puntos. Cambiar de ranura conserva las mejoras, sustituir el arma las elimina.
- Entre rondas tienes 12 segundos para moverte y comprar. El catálogo detiene el reloj. En pausa, abre Guía para consultar las estaciones y los accesos.
- Los sabuesos llegan en las rondas 4, 9, 14 y sucesivas. Cada cinco rondas aparece un jefe.

[Ventajas](docs/screens/ventajas.png) · [Práctica de granadas](docs/screens/granada.png) · [Mesa de accesorios](docs/screens/accesorios.png) · [Reglas de Supervivencia 2.0](docs/SUPERVIVENCIA_2.md)

## Desarrollo

Lee [las instrucciones de colaboración](AGENTS.md), la [guía de compilación](docs/BUILD.md) y el [plan de Operación Ceniza](docs/OPERACION_CENIZA.md). La guía de [Gemini](GEMINI.md) enlaza el estado de las pruebas y el trabajo pendiente.

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. El objetivo de 60 FPS requiere verificación en el dispositivo.
