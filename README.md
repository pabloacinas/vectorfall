# VECTORFALL

Proyecto de videojuego arcade para Android. **Estado: repositorio de preparación.** Pablo ha elegido la versión de Gemini. De momento solo se ha recibido su APK, que no está en este repositorio. Falta incorporar el proyecto original editable. No sustituyas la base por otra versión ni intentes reconstruirla a partir del binario.

## Entrar en el proyecto

Tanto una persona como una IA deben empezar por este README y [AGENTS.md](AGENTS.md). Si tu herramienta no lee esas instrucciones automáticamente, pídele explícitamente: «Lee README.md y AGENTS.md antes de trabajar». La conexión a GitHub es distinta en cada asistente: dale acceso solo a este repositorio; lectura para auditar, escritura en ramas si va a proponer cambios.

## Cómo se prepara la compilación

Consulta [docs/BUILD.md](docs/BUILD.md). Describe cómo identificar y fijar las dependencias de la versión elegida cuando llegue el código. Los comandos de la variante anterior no se aplican sin verificación.

## Flujo recomendado

1. Mantén `main` como referencia. Las propuestas van en ramas separadas y se revisan mediante PR.
2. Para comparar Codex y Gemini, parte del mismo commit, dales el mismo encargo y conserva el resultado de tests, la diferencia de código y lo que cada uno no pudo verificar. No mezcles sus cambios hasta comparar.
3. No subas credenciales, claves de firma ni archivos de compilación a Git. Si se comparte un APK de prueba, que sea un artefacto con su versión y sus verificaciones, no un binario en `main`.
