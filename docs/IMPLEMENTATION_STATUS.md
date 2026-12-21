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
