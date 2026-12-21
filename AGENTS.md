# Instrucciones de trabajo para VECTORFALL

- **Antes de trabajar:** lee `README.md` y `docs/BUILD.md`. Identifica la versión y el sistema de compilación en los archivos reales. Si solo hay documentación, explica que no hay código y no lo sustituyas por una implementación improvisada ni uses un APK como código fuente. La base autorizada es la versión de Gemini.
- **Alcance:** no cambies el identificador de la app, la firma, las versiones de SDK ni el sistema de compilación sin explicar por qué y pedir aprobación cuando el cambio afecte instalaciones o distribución. Mantén la opción de jugar offline; no añadas cuentas, telemetría ni permisos sin aprobación.
- **Git:** parte de `main` en la revisión acordada. Usa ramas como `codex/<tarea>` o `gemini/<tarea>` para los cambios; no hagas push directo a `main` ni fusiones tú el PR. En una auditoría, no edites ni publiques nada.
- **Validación:** ejecuta los tests y una compilación limpia si el entorno lo permite. Si falla, indica el comando, el mensaje, la dependencia que falta y qué sí pudiste validar. No presentes simulación, emulador o compilación como prueba en un teléfono físico.
- **Entrega:** resume qué cambió y por qué, incluye comandos y resultados reales, indica limitaciones y enlaza al PR o al artefacto si existe. No declares una versión lista por el mero hecho de generar un APK.
- **Seguridad:** usa la conexión de GitHub que te autorizó el dueño. No busques ni copies tokens, claves de firma, almacenes de credenciales o datos privados. No publiques assets o código procedente de otra versión sin aprobación.
