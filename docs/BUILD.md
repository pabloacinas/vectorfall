# Compilar VECTORFALL de Gemini

| Componente | Versión del repositorio |
|---|---|
| JDK recomendado | 17 (Java y Kotlin generan bytecode para JVM 17) |
| Gradle | 8.7, mediante Wrapper incluido, con SHA-256 fijado |
| Android Gradle Plugin | 8.5.2, versión original del proyecto |
| Kotlin | 1.9.24 |
| Android SDK | Compile/target 35; minSdk 26 |
| Android Build Tools | 34.0.0, valor predeterminado de AGP 8.5 |
| Tests | JUnit 4.13.2 |

AGP 8.5 puede avisar de que su máximo oficialmente admitido es API 34 al compilar con API 35. Se conserva la configuración original; si se actualiza, hazlo en un PR separado y ejecuta de nuevo tests y build. El juego no necesita servicios remotos. El primer build sí requiere poder descargar el SDK, Gradle y las dependencias desde los repositorios declarados.

## Preparar el SDK en una máquina Linux/macOS o en la nube

Instala JDK 17 y las [herramientas de línea de comandos de Android](https://developer.android.com/tools/sdkmanager), configura `JAVA_HOME` y `ANDROID_HOME` y acepta las licencias desde un entorno autorizado:

```bash
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" 'platforms;android-35' 'build-tools;34.0.0'
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

En Windows puedes usar Android Studio para instalar los componentes y `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug`. No necesitas instalar Gradle por separado ni poner el SDK o sus rutas dentro del repo.

- Resultados JVM: `app/build/test-results/testDebugUnitTest/`.
- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- El APK debug se firma con una clave local al entorno. Una firma distinta no puede actualizar el APK de Gemini instalado: desinstalar borra sus datos. Conserva la instalación original hasta decidir cómo distribuirás las actualizaciones.
- Esta receta no mide FPS ni verifica un Galaxy S25 o un mando físico.

## Compilar sin PC

**[Descargar el último APK de main](https://github.com/pabloacinas/vectorfall/releases/latest/download/VECTORFALL.apk)**. GitHub Actions publica `VECTORFALL.apk` en Releases tras pasar los tests y verificar la firma y la alineación. Las compilaciones de PR no actualizan ese enlace. El repositorio es privado: debes iniciar sesión con una cuenta que tenga acceso.

En [Actions → Android debug](https://github.com/pabloacinas/vectorfall/actions/workflows/android.yml) se ejecutan los tests y el build al subir cambios a `main` y al abrir o actualizar un PR. También puedes pulsar **Run workflow** en esa página desde el navegador. Para descargar el APK de una ejecución concreta, ábrela y descarga `vectorfall-debug` en **Artifacts**. GitHub lo descarga como ZIP; dentro está `app-debug.apk`.

Para trabajar con una IA, comparte acceso a este repositorio y pídele que lea `AGENTS.md` y esta guía. Usa el mismo commit base para comparar asistentes. Una herramienta con solo lectura puede revisar el código y los resultados de Actions; necesita permisos de escritura si quieres que suba una rama o abra un PR.
