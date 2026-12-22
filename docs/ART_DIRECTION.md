# Dirección artística

La silueta del operador, la dirección del arma y el aviso de un ataque tienen prioridad sobre la decoración. El referente de perspectiva y ritmo es el arcade militar de vista elevada. Mantén diseños originales y legibles en una pantalla horizontal.

![Sectores](screens/sectores.png)

| Sector | Material | Elementos sólidos | Luz |
|---|---|---|---|
| Búnker 17 | Hormigón, rodadas y señalización amarilla | Blindados y carretillas | Rojo de emergencia y ámbar |
| Complejo Hélix | Losetas de laboratorio y rejillas | Cápsulas y consolas clínicas | Azul frío |
| Osario | Losas partidas, tierra y musgo | Sarcófagos, estatuas y restos óseos | Luz cálida y niebla baja |

![Combate en Hélix](screens/helix.png)

## Identidad de las estaciones

La mesa naranja lleva una llave inglesa y el banco de potencia tiene tres chevrones violetas. El cajón aleatorio lleva una interrogación, el suministro enseña cartuchos y los alijos llevan una insignia. Los dispensadores muestran la primera ventaja y rotulan ambas. El catálogo y el HUD comparten los emblemas. Los pictogramas de las cuatro parejas son escudo y corazón, cargador y mochila, dos balas y cruz sanitaria, bota y granada.

![Ventajas](screens/ventajas.png)

Los planos de [Búnker](screens/plano-bunker.png), [Hélix](screens/plano-helix.png) y [Osario](screens/plano-osario.png) se dibujan a partir de la geometría de colisión. Los recursos de suelo son decorativos. Evita representar peligros activos con ellos.

## Producción

- Cámara ortográfica superior, texturas con volumen pintado, sombras de contacto y ligera compresión vertical. Evita alterar la escala física al cambiar los sprites.
- El casco y la cinta blanca distinguen al operador. El movimiento de las botas sigue la velocidad. El torso y la boca de fuego siguen la puntería. La carga muestra su trayectoria antes del ataque. El escudo físico mira al jugador.
- Conserva las siluetas de los nueve cuerpos de amenaza, incluidos los parásitos. Los tres jefes cuentan con cuerpos separados. La placa ámbar rayada identifica a los élites.
- Mantén los colores de señalización en blanco envejecido, ámbar, carmesí, azul frío y verde. Los botiquines, las municiones especiales y las zonas de impacto deben distinguirse también por su forma o texto.
- Los objetos que bloquean movimiento coinciden con las paredes y los pilares de ZombieMap. La ilustración de una estación permite acercamiento al centro para activar su acción.
- El atlas de actores tiene ocho columnas de 128 px. Las filas 0–1 son botas y torso, 2–13 son enemigos y jefes, 14 es armamento y 15 corresponde a estaciones y accesos. Los cuerpos miran hacia la derecha en reposo. El motor calcula la rotación continua.
- En calidad baja se usan superficies ligeras y menos partículas. Calidad media añade materiales, sombras, luces de estaciones y cuerpos caídos. Alta incorpora balizas, polvo ambiental, niebla y casquillos. Se conservan las amenazas en todos los niveles.

![Combate en Osario](screens/osario.png)
