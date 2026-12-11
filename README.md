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
Ruletas 1-5: caída y giro (9 s, el audio de cada vídeo suena sincronizado) -> mensaje a los 7,7 s -> termina a los 12 s.
Ruleta 6: igual, pero a los 11 s empieza el capibara (18 s): rayos 2D, cabeza que cae con rebote, rayos de fondo y la canción desde el segundo 40.
Todos los tiempos están al principio de `ClientFx.java`.

## Recursos
`tools/key.py` convierte los .webm (quita el fondo blanco y crea los atlas de 216 fotogramas); `tools/synth.py` genera los sonidos sintéticos.
