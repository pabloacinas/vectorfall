# VECTORFALL: instrucciones para colaboradores y asistentes

Esta es la base Kotlin de Gemini elegida por Pablo. Lee README.md y docs/BUILD.md. No uses la variante anterior Java ni generes otra base. Los cambios iniciales de importación solo añadieron configuración y documentación; las mejoras al juego deben hacerse en una rama.

- Parte del commit base acordado. Usa `codex/<tarea>` o `gemini/<tarea>` y abre un PR para revisión. No escribas en `main` ni fusiones tú el PR. En una auditoría no edites ni publiques.
- Mantén el juego nativo, offline y sin telemetría ni cuentas. No añadas permisos, cambies el ID de aplicación o sustituyas la firma sin revisión. No subas SDK, cachés ni claves.
- Código: `app/src/main/java/com/vectorfall/game/`. Los cambios de mecánicas suelen estar en `engine`, `entities`, `waves` y `upgrades`; interfaz en `render` e `input`; audio en `audio`. Tests JVM: `app/src/test/java/com/vectorfall/game/`.
- Comprueba `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug` (Windows: `.\gradlew.bat`). Si falla, indica el comando, el mensaje, las dependencias y qué quedó sin verificar. No confundas una compilación con una prueba en hardware.
- Para comparar asistentes, usa el mismo commit, consigna cambios y resultados de tests. No combines las propuestas antes de revisarlas.
