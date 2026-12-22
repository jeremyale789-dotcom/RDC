# Ruletas (Forge 1.21.1)

Ruletas animadas estilo DEDsafio. Compila igual que tu otro mod: sube la carpeta a GitHub y la Action `Build jar` genera el `.jar` (o `gradle build` con Java 21).

## Comandos (necesitan permiso de operador / trucos activados)
| Comando | Qué hace |
|---|---|
| `/ruleta` | Abre el panel: ruleta 1-6, mensaje, color (16) y hasta 3 comandos que se ejecutan al terminar |
| `/ruleta jugar <1-6> <color o #hex> <mensaje>` | Lanza una ruleta directamente (útil con command blocks) |
| `/ruleta parar` | Corta ruleta, sonidos y cronómetro en todos los jugadores |
| `/cronometro <segundos>` / `subir` / `parar` | Cronómetro en pantalla para todos (pitidos en los últimos 5 s) |

En los comandos del panel puedes usar `{mensaje}` y `{jugador}`; por ejemplo `title @a title {"text":"{mensaje}"}`.
Se ejecutan con los permisos de quien lanzó la ruleta, en el momento en que aparece el mensaje (7,7 s).

## Línea de tiempo
La ruleta (9 s) ocupa casi toda la pantalla (es lo único que puede), con un sonido propio por ruleta (`tools/spinsynth.py`): swoosh de entrada, un "toc" por cada clavija que pasa, golpe al parar y N campanitas al revelar el número N. A los 7,7 s suena la campanilla y el **mensaje sale en el chat** (con su color) y se ejecutan los comandos.
Ruletas 1-5 terminan a los 9,3 s. Ruleta 6: a los 9,4 s empieza el capibara 3D (18 s): rayos 2D en el centro, cabeza que aparece con rebote y efecto glitch rojo/cian, rayos de fondo pequeños y la canción desde el segundo 40.
El modelo es tu CapibaraModel (`CapibaraFxModel.java`); `HEAD_ONLY = false` en `ClientFx.java` lo muestra entero. Tamaños, posiciones y tiempos están al inicio de `ClientFx.java`.
Los sonidos se reproducen desde el tick del cliente, así que suenan aunque el dibujo falle.

## Recursos
`tools/key.py` convierte los .webm (quita el fondo blanco y crea los atlas de 216 fotogramas); `tools/synth.py` genera los sonidos sintéticos.

## Eventos (solo ruleta 6)
Se escriben como comandos en las casillas del panel (en la ruleta 6 salen dos botones que los rellenan). El servidor **rechaza** `/evento ...` si no lo ejecuta una ruleta 6, y los inicia cuando termina la animación del capibara (~27 s).
- `evento sacrificio <jugador>` (`{jugador}` = quien lanza la ruleta): 30 s. El elegido queda inmóvil, flotando, mirando al cielo con los brazos abiertos y lanzando rayos por los ojos; la pantalla alterna entre el juego y la animación de la Tierra a pantalla completa (sin el audio del video; suena `rayo_30s_final.mp3`). Al final muere.
- `evento meteoritos`: 10 min. Todos van al centro de una zona de **1000x1000 bloques** a 1000-2000 bloques de la cama de un jugador al azar (o del spawn), y la zona **nunca queda a menos de 500 bloques del lobby (0, 0)**. El borde del mundo hace de barrera. Bolas de fuego con cola naranja caen por toda la zona; cada impacto es tipo bomba nuclear: destello, cráter enorme (18-24 bloques de radio con forro de magma y obsidiana), fuego, hongo de humo y una onda expansiva de 130 bloques que daña, empuja y quema. Al terminar vuelven a su posición y se restaura el borde.
- `/evento parar` (operadores) cancela el evento en curso.
Ajustes al principio de `EventManager.java` (duraciones, tamaño de la barrera, distancias) y `SacrificeFx.java` (cortes y tiempos).
