# Compilar y verificar VECTORFALL

## Estado actual

La base elegida es la versión de Gemini. El único archivo recibido es un APK para instalar; **no está disponible el proyecto editable**, así que los comandos, versiones de herramientas y dependencias de esta base todavía no se conocen. Los requisitos de la variante anterior de Dot no se trasladan a la de Gemini.

## Cuando llegue el proyecto

1. **Identifica cómo se construye.** En Android con Gradle, busca `settings.gradle(.kts)`, `build.gradle(.kts)`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/libs.versions.toml` y el manifiesto Android. Si la tecnología es otra, localiza su manifiesto de dependencias, lockfile, versión de motor y receta de exportación. No cambies de herramienta solo para adaptar el proyecto a una IA.
2. **Fija las versiones.** Anota JDK, SDK de Android, herramientas de compilación, plugins y bibliotecas según los archivos y el build real. Conserva wrapper, manifiestos y lockfiles en Git cuando correspondan. Define una receta de preparación que pueda ejecutar un entorno limpio; no subas el SDK, cachés, carpetas de build, `local.properties`, credenciales o keystores.
3. **Prueba antes de documentar un comando como canónico.** Ejecuta los tests y un build debug desde un checkout limpio. Si usa Gradle, `./gradlew tasks --all` puede ayudar a identificar las tareas; `./gradlew assembleDebug` es un ejemplo, no un comando confirmado. Anota comando, versiones, resultado, ruta del APK y qué no se probó. Un APK compilado no demuestra que arranque o rinda bien en un dispositivo.
4. **Deja la receta en el repositorio.** Documenta preparación, tests y build en esta guía. Añade CI en GitHub después de validar la receta y publícale al PR los resultados y el APK debug como artefacto cuando proceda. Una IA con terminal puede usar la misma receta; una IA con solo lectura puede revisar el código y los resultados de CI, pero no se atribuirá haberlos ejecutado.
5. **Separa preparación y ejecución.** El primer build puede necesitar red para el SDK y las dependencias. Que el juego funcione offline no implica que su compilación desde una máquina vacía sea offline. Si hay un bloqueo de red o permisos, indica la dependencia, versión y mensaje exacto; no instales una versión distinta en silencio.

## Qué incluir en el ZIP del proyecto

El proyecto exportado en raíz, con archivos de configuración de build, wrapper o configuración de exportación, código, assets necesarios, pruebas y scripts. Si el build depende de otro repositorio o de una cuenta, documéntalo sin incluir secretos. No basta con el archivo `.apk`.
