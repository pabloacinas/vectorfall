# VECTORFALL 2.0 · Supervivencia

Encargo para Gemini Neon sobre la base ec440d3. Documento de diseño, pendiente de implementación. Mantener el arte de Operación Ceniza, juego offline, dos sticks, siete armas y los tres sectores. Crear una rama gemini/supervivencia-2 a partir de la versión que contenga este documento. Conservar AGENTS.md. Presentar cambios jugables en PR para revisión.

## 1. La ronda termina y el jugador sigue al mando

Suprimir la selección de cartas desde la primera ronda, incluidos los suministros alternativos al agotar mejoras. Conceder una vez el dinero y la puntuación del cierre. Mantener la recompensa consumible de sabuesos. Quitar la cura de fin de ronda. Eliminar el desvío a UPGRADE_SELECT y sus acciones táctiles y de mando. La siguiente ronda debe arrancar aunque el jugador ignore todas las tiendas.

Dar 12 segundos de tregua con cuenta atrás para desplazarse, recargar y comprar. El primer cierre muestra «Busca la llave inglesa en el mapa para mejorar tu arma». La tregua sustituye al intervalo entre rondas actual. Si queda un proyectil enemigo, una mina o un derrame, retirarlo al iniciar la tregua. Proteger la transición contra duplicados, pausa, derrota simultánea y reinicio.

## 2. El mapa es la tienda

| Elemento | Función | Acceso |
|---|---|---|
| Puesto de suministros | Munición, placas y granadas | Zona inicial de cada mapa, sin energía |
| Mesa de modificaciones | Dos accesorios por arma | Armería Norte, Pasarela Norte y Santuario Norte respectivamente, sin energía |
| Banco de armas actual | Tres niveles de potencia | Generadores, Cámara del Núcleo y Forja Subterránea, con energía |
| Dispensadores | Ventajas personales | Distribuidos por sectores, cuatro equipadas como máximo |

Mostrar iconos distintos en el minimapa, precio, saldo tras la compra y requisito incumplido. Una estación sin descubrir en un sector bloqueado muestra el acceso que hay que abrir al seleccionarla en la guía. No permitir comprar a través de un muro. Abrir la lista al interactuar, confirmar en un segundo gesto y permitir volver sin coste. Pausar combate y cuenta atrás mientras se consulta el catálogo individual. Al cerrar, limpiar pulsaciones pendientes. Validar saldo, capacidad y compatibilidad al confirmar. Una pulsación sostenida nunca genera dos cargos.

- Accesorios iniciales en puntos. Empuñadura 1250 (−35 % dispersión), cargador 1500 (+30 % capacidad), mecanismo rápido 2500 (+12 % cadencia), perforación 2500 (+1 objetivo), incendiaria 3000, explosiva 4500, rebote 4000 y segundo proyectil 5000. Los tres últimos son mutuamente excluyentes y exclusivos de pistola y subfusil. Rebote único al 50 % de daño, proyectil extra al 40 %. Sin acumulación repetida. Mostrar cómo cambiará el arma. Sustituir un accesorio requiere confirmación, sin devolución.
- Banco I, II y III por 5000, 12 500 y 25 000. Daño total respecto al original ×1,40, ×1,90 y ×2,60. Sin proyectiles extra. Los accesorios y niveles pertenecen al arma, se conservan al alternar ranuras y se pierden al sustituirla o terminar la partida.
- Ventajas. Fortaleza 3000 (+50 HP), Manos rápidas 2500 (+35 % velocidad de recarga), Resistencia 2500 (+15 % movimiento), Doble impacto 4000 (+20 % daño). Añadir Última oportunidad 5000 (una reanimación por partida), Carroñero 3000 (más munición recogida), Médico 2500 (regeneración más rápida) y Artificiero 3000 (más radio de granada). Ofrecer parejas en los dispensadores existentes, con las ocho opciones accesibles en cada mapa. No regalar ventajas ni modificaciones al pasar de ronda.

## 3. Instrucción jugable en Búnker 17

Al pulsar Jugar por primera vez tras la actualización, ofrecer «Entrenar» y «Ir a la partida». La decisión se guarda localmente. Permitir repetir desde Cómo jugar y salir en cualquier momento. Objetivo de 90 a 120 segundos, sin límite obligatorio. Usar una sesión separada con enemigos de práctica, economía propia, sin récords, logros ni gasto real. Al terminar o saltar, abrir el selector normal con una partida nueva. Si se cierra la app a mitad, volver a ofrecer el entrenamiento.

Una indicación corta cada vez, resaltando el control real y el objetivo. Cambiar las indicaciones al usar mando. Avanzar al detectar el resultado correcto, nunca solo por tiempo. Repetir pista visual tras ocho segundos sin progreso. Sin castigo por fallar, reponer material de entrenamiento. Pausar y reanudar conservando el paso.

| Paso | Indicación de ejemplo | Condición de avance |
|---|---|---|
| 1 | «Arrastra a la izquierda para moverte» | Alcanzar la marca del hangar |
| 2 | «Apunta con el stick derecho para disparar» | Derribar dos infectados lentos |
| 3 | «Recarga antes de quedarte sin balas» | Transferir balas de reserva al cargador parcialmente vacío |
| 4 | «Cuando veas la franja roja, esquiva» | Evitar una embestida con EVADIR. Mostrar HP y placa en una demostración controlada |
| 5 | «Mantén GRANADA, apunta y suelta» | Alcanzar un grupo de blancos. Mostrar trayectoria, cuenta atrás y cargas restantes |
| 6 | «Abre la Armería Norte» | Seguir el icono del minimapa y pagar la compuerta con puntos de práctica |
| 7 | «Busca la llave inglesa e instala el cargador» | Comprar la modificación y comprobar el nuevo máximo al recargar |
| 8 | «Cambia de arma y sobrevive» | Entregar un subfusil de práctica, cambiar a él y superar una minihorda. Mostrar la tregua y la ruta al puesto de suministros |

Acreditar antes del paso 6 el precio exacto de puerta y cargador más 300 puntos. Si el jugador usa los recursos fuera de orden, reponer el mínimo para continuar. En la primera partida real ofrecer pistas breves, una sola vez, al encontrar el generador, el banco apagado y una reserva baja. Conservar una guía de consulta rápida en pausa.

## 4. Combate y economía de la primera versión de prueba

| Arma | Cargador + reserva | Recarga | Uso |
|---|---|---|---|
| P-9 | 12 + 72 | 1,4 s | Precisión y movilidad |
| K-45 | 30 + 150 | 2,1 s | Dispersión creciente |
| R-12 | 6 + 42 | 0,55 s por cartucho | Caída de daño a distancia |
| Antimaterial | 5 + 35 | 3,2 s | Blindados y penetración |
| M-6 | 4 + 20 | 3,5 s | Área y riesgo propio |
| Tesla | 8 + 32 | 3,8 s | Saltos y aturdimiento |
| Proyector | 15 + 60 | 2,8 s | Explosiones con reserva escasa |

Recarga manual y automática en vacío. Cambiar de arma cancela la recarga sin duplicar balas. Mantener cartuchos ya insertados. Ofrecer cuchillo si se agotan ambas reservas. Mostrar cargador y reserva. En mando usar pulsación del stick derecho para recargar, conservar X para interactuar e Y para cambiar. En pantalla permitir tocar el contador de munición, separado del cambio de arma.

Reemplazar PULSO por granada de fragmentación. Dos iniciales y máximo cuatro. Toque rápido en dirección de mira, mantener para apuntar, soltar para lanzar, explosión tras 1,2 s desde el lanzamiento. L1, B y R2 equivalentes. Avisar sin cargas. Conservar una orden durante la pausa breve de impacto, consumirla una sola vez al reanudar y descartarla al abandonar la partida. La auditoría reprodujo la pérdida del pulso durante 55 ms de pausa.

- Salud inicial 100, sin placas iniciales. Comprar o recoger placas de 25, máximo dos. Recuperar 15 HP/s tras seis segundos sin daño. Invulnerabilidad por impacto 0,60 s. Daño base de mordisco 34, carga 45 y coloso 60. Revisar la escalada tardía con pruebas humanas.
- Empezar con 500 puntos. Dar 5 por impacto hasta 15 por enemigo, 45 por baja común, 90 por cuchillo en lugar del premio habitual, 75–160 por especial y 750 por jefe. Al cierre pagar el menor entre 400 y 100 + 15 × ronda. Retirar las gemas de dinero. Separar puntuación de saldo.
- Puertas iniciales 1000–1500 y avanzadas 2000–3000. Armas convencionales 500, 1500, 2000, 3500 y 4000 siguiendo el orden de la tabla. Cajón aleatorio 1250, trampa 1000, placa o granada 500. Munición convencional 300–900 y mejorada 1000–2000. Si ya se posee un arma, ofrecer munición indicando el precio y bloquear el cobro con reserva llena.
- Corregir el impacto repetido de una misma bala perforante sobre el mismo enemigo. Se reprodujeron 315 de daño y 30 puntos con un único proyectil de 105. Reiniciar el tiempo extra de combo al empezar otra partida. Evitar cadenas de bonificaciones globales introduciendo 30 segundos de espera entre apariciones aleatorias, respetando recompensas garantizadas.

## 5. Entrega y aceptación

1. Corregir impactos, compras repetidas, entrada durante daños y reinicio. Entregar la transición sin cartas junto a tiendas funcionales.
2. Integrar reservas, arsenal, salud, ventajas, granada y economía. Completar la instrucción con esos mismos controles y precios.
3. Probar los tres mapas, mando y pantalla en 16:9 y 20:9. Verificar que se puede llegar a la segunda ronda sin comprar, comprar solo cerca de la estación, no perder saldo al cancelar y terminar el tutorial tras fallar una granada o gastar toda la munición. Verificar que entrenar no modifica récords ni inventario. Sustituir los tests obsoletos de elección de cartas por pruebas del nuevo flujo.
4. Ejecutar la compilación y pruebas de AGENTS.md. Adjuntar APK del PR, capturas y resultados. Medir sin telemetría la primera compra importante (objetivo R2–3), la primera mejora de banco (R6–9) y si alguien nuevo consigue recargar, lanzar una granada y comprar sin ayuda externa. Ajustar precios y ritmo tras observar las partidas.

Dejar eventos, contratos, extracción y progresión permanente para 2.1 y 2.2. Los valores son puntos de partida para pruebas. El diseño visual de Operación Ceniza se conserva.
