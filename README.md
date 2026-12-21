# VECTORFALL — Operación Ceniza

Juego de supervivencia zombi con cámara cenital para Android. Controla a CENIZA-1, un operador enviado a contener el brote en tres instalaciones. Lucha por rondas, abre compuertas y activa el generador para mejorar tus armas. Kotlin nativo, horizontal, sin anuncios, cuentas, red ni telemetría.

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
- **Botón `PULSO` (sobre EVADIR)**: Detona una bomba radial que elimina balas enemigas, minas y daña masivamente enemigos.
- **Botón `||` (superior derecha, junto al minimapa táctico)**: Pausa.

### Mando físico (Xbox / DualSense / 8BitDo / Backbone)
- **Stick analógico izquierdo**: Movimiento (con dead zone radial configurable, por defecto `0.16`).
- **Stick analógico derecho**: Apuntar y disparar (soporta `AXIS_Z/AXIS_RZ` y `AXIS_RX/AXIS_RY`).
- **Interactuar / Comprar / Activar**: `X` (o `E` / `F` en teclado).
- **Cambiar de arma**: `Y` (o `Q` en teclado).
- **Esquiva**: `R1`, `A` o gatillo `L2`.
- **Granada de pulso**: `L1`, `B` o gatillo `R2`.
- **Pausa**: `Start` / `Select`.
- **Menús, selector de mapa y mejoras**: D-Pad / Stick izquierdo + `A` para confirmar + `B` para volver.

---

## Cómo sobrevivir

- Empiezas con 100 HP y dos placas de 25. Una placa se recupera cada diez segundos sin daño. Busca botiquines para recuperar 35 HP. Cada ronda superada restaura 15 HP.
- Búnker 17 tiene cuatro alas. Complejo Hélix rodea un laboratorio central. En Osario, la cripta comunica cuatro sectores de pasillos estrechos.
- Conserva dos armas y cambia entre ellas. La munición es ilimitada. Invierte 950 puntos en suministros aleatorios o 3000 en mejorar el arma activa.
- Tras cada ronda, elige una mejora. Los sabuesos llegan en las rondas 4, 9, 14 y sucesivas. Cada cinco rondas aparece un jefe.
- En ajustes puedes elegir la calidad gráfica y ocultar las manchas de sangre. Los ajustes y récords se guardan en el dispositivo.

## Desarrollo

Lee [las instrucciones de colaboración](AGENTS.md), la [guía de compilación](docs/BUILD.md) y el [plan de Operación Ceniza](docs/OPERACION_CENIZA.md). La guía de [Gemini](GEMINI.md) enlaza el estado de las pruebas y el trabajo pendiente.

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. El objetivo de 60 FPS requiere verificación en el dispositivo.
