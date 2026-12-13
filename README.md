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
