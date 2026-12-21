# Operación Ceniza

El operador CENIZA-1 responde a un brote en un refugio militar, un laboratorio y un osario. La cámara elevada permite anticipar una carga desde cualquier dirección mientras los dos sticks separan movimiento y disparo. Las siluetas y el terreno deben seguir siendo reconocibles en un teléfono.

![Portada](screens/menu.png)

## Recorrido de una partida

1. Elige sector. Búnker 17 sirve de referencia de legibilidad y dificultad inicial.
2. Usa la pistola y compra acceso a nuevos sectores. Los rótulos indican coste, energía y estado. Activa el generador, consigue ventajas y mejora el arma en el banco.
3. Alterna dos armas, esquiva embestidas y reserva granadas de pulso para abrir una ruta de salida. Las ventajas Fortaleza, Manos rápidas, Doble impacto y Resistencia duran hasta la derrota.
4. Escoge una mejora al final de cada ronda. Supera manadas, jefes y grupos coordinados. Los suministros sustituyen a las mejoras agotadas.

## Responsabilidades del código

- La simulación funciona a 60 pasos por segundo. GameEngine controla compras, tiempo, colisiones y oleadas. Player concentra salud, placas e invulnerabilidad.
- WaveDirector solicita entradas y solo gasta presupuesto cuando la simulación acepta la petición. FlowField comparte rutas hacia la celda del jugador y recalcula obstáculos al abrir puertas.
- GameRenderer compone terreno, rastros, iluminación, actores, combate y HUD. La orientación del cuerpo es independiente del reloj angular de los patrones de disparo. El operador se dibuja encima del grupo.
- AudioSynthEngine mantiene la música adaptativa. FieldAudio limita los efectos locales a diez voces. Los archivos de audio se incluyen en el APK.
- El orden de MapId enlaza el arte de cada sector con las estadísticas locales. Mantén el paquete, la firma y las preferencias existentes al distribuir actualizaciones.

Consulta [arte](ART_DIRECTION.md), [balance](BALANCE.md), [recursos](ASSET_LICENSES.md) y [estado](IMPLEMENTATION_STATUS.md). La siguiente revisión debe contrastar el control y el ritmo de combate con jugadores reales antes de fijar el balance.
