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

## Novedades (v2)
- **Sacrificio:** el jugador se arrodilla mirando al cielo con los brazos abiertos. Cámara grupal: todos ven la escena desde 7 bloques con una cámara que orbita despacio (sin HUD). Al morir deja una silueta de **ceniza** (bloque `ruletas:ceniza`, 5 etapas) que se va deshaciendo sola, ~1 etapa por día de Minecraft.
- **Meteoritos:** meteoritos de roca con grietas de lava y núcleo fundido (texturas propias, `tools/blocksgen.py`), cola naranja, y sonidos propios sincronizados: `meteor_fly` crece durante los 3 s de caída y llega a su máximo justo al impactar, `nuke_boom` suena en el impacto (`tools/synth2.py`). La onda expansiva hace daño letal casi en todo su alcance: los tótems se activan sí o sí. El cielo y la niebla se tiñen poco a poco de rojo anaranjado (~75 % del evento).
- **Ruleta 6:** el rayo dura 0,3 s y la cabeza del capibara aparece de inmediato. El mensaje del chat (y los comandos) salen al terminar la animación de la cabeza.
- Ahora el mod añade bloques, así que **servidor y jugadores deben tener el mod**.

## Novedades (v3)
- **Sacrificio:** `evento sacrificio <jugador> [x y z]` (acepta `~`): si das coordenadas, el elegido se teletransporta ahí antes de empezar. Cámara **fija** a 7 bloques por delante de él.
- **Explosión real:** cada impacto crea una entidad (`NukeEntity`) que se dibuja con geometría 3D y texturas propias (`tools/nukegen.py`): destello, bola de fuego, tallo, hongo de fuego/humo y la onda expansiva (anillo + muro de polvo) de **200 bloques**, sin partículas. El daño de la onda es lo bastante alto para que los tótems se activen.
- **Meteoritos a tu control:** `evento meteoritos manual` no deja caer ninguno solo. Durante la lluvia (solo operadores): `/evento meteorito` (cerca de un jugador al azar), `/evento meteorito jugador <jugador>`, `/evento meteorito <x> <z>`, y `/evento automatico true|false` para activar o apagar los automáticos.
- **Cielo rojizo sin lluvia:** el cielo se dibuja con niebla; al acortarla y teñirla de naranja el cielo se va cubriendo desde el horizonte. Ya no se usa el clima.
- **Vacío:** `Level.getHeight` devolvía el fondo del mundo en chunks sin cargar y te teletransportaba bajo el suelo. Ahora el chunk se carga antes (`surfaceY`).

## Correcciones (v4)
- **Crash `Not building!`** en `NukeRenderer`: se pedían dos buffers de dibujo a la vez; ahora se pide uno justo antes de cada malla.
- **Audio, video y juego sincronizados:** el mp3 de 30 s es el audio del video extendido (sus primeros 16 s coinciden: golpe en el 3,0 s y destello final en el 12,2 s). Cada tramo de animación arranca en el momento del video que cae en un golpe del audio (3,0 -> impacto, 14,5 -> impacto, 23,0 -> destello final en el 26,0). El servidor y los clientes esperan 3 s de preparación (para cargar el video) y el audio arranca exactamente en t = 0; los rayos terminan en el 29,0 y la muerte llega al 30,0. En cada golpe del audio salen chispas en el juego.
- **Cámara:** una entidad viva toma la dirección de `yHeadRot`; antes solo se fijaba `yRot` y por eso no apuntaba al jugador.
- **Cuerpo de ceniza:** al morir queda una entidad (`ruletas:cuerpo_ceniza`) con el modelo del jugador arrodillado, de ceniza. Se guarda con el mundo y se vuelve más transparente y se deshace en **5 días de Minecraft** (cuenta el tiempo del día, así que dormir también la deshace); suelta ceniza mientras tanto. Debajo queda una capa de ceniza 3x3 que también se deshace.

## Calidad (v5)
- **Rayo del sacrificado sin partículas:** entidad `rayo_sacrificio` dibujada por `BeamRenderer`: dos haces (uno por ojo) con resplandor rojo, haz y núcleo blanco, textura propia (`beam.png`) que fluye hacia arriba, halo sobre el jugador y un latido (ensanchamiento) en cada golpe del audio.
- **Meteorito con cola real:** entidad `meteoro` dibujada por `MeteorRenderer`: roca irregular que gira con grietas de lava, núcleo fundido, halo y una cola de llamas naranjas + humo (`meteor_tail.png`, `nuke_smoke.png`) que apunta contra su velocidad. Ya no hay bloques que caen ni partículas.
- **Explosión rediseñada** (`NukeRenderer`): pilar de luz, destello, bola de fuego con núcleo blanco y bultos, tallo con vórtices, hongo de bolsas de humo y fuego, falda de polvo a ras de suelo, 28 escombros de roca en parábola (al rojo vivo al salir), brillo de magma en el cráter y onda de doble frente hasta 200 bloques.
- **Daño progresivo:** cada víctima recibe el daño crudo que, tras sus reducciones reales (atributos de armadura y dureza con la fórmula de Minecraft, peor caso de encantamientos al 80 % y su Resistencia), supera su vida + absorción + 6. Al empezar, 10 % de ese valor (y menos con la distancia); sube suavizado y a los **3 minutos** es el 100 % en todo el alcance: revienta un tótem sí o sí. Daño crudo necesario: sin armadura 26; netherite completa 46; netherite + Protección contra explosiones IV 155; con 8 de absorción 202; con 16, 250. Resistencia V (inmunidad total) no se puede vencer. Ajuste: `FULL_LETHAL_AFTER` en `EventManager.java`.

## Rediseño según el video de referencia (v6)
- **Pose:** arrodillado, torso recto, brazos abajo y un poco abiertos, cabeza echada hacia atrás (`KneelPose`). La dirección del cuerpo es fija (`SacrificeFx.poseYaw`), igual que la del rayo y la cámara.
- **Rayo:** una masa cegadora blanco-amarilla que sale del punto medio entre los ojos y se abre hacia el cielo, con llamas naranjas y corona roja turbulenta, anillos de calor que suben, humo oscuro a los lados, fuego en el suelo y destello en los ojos. La posición de los ojos se calcula girando el punto del ojo del modelo con la inclinación real de la cabeza (`KneelPose.eye`), y el haz sigue la mirada (~72° sobre el horizonte).
- **Explosión sin cilindros:** el tallo es una columna de bolsas de fuego y humo apiladas y ondulantes; se quitó el pilar de luz y la pared vertical de la onda (ahora es un domo bajo de polvo con anillo plano y frente brillante).
- **Daño por minutos** (el minuto cuenta como la cuenta atrás de la barra de acción): con más de 3 minutos por delante, 2 de daño crudo el primer minuto y +2 por minuto, algo menos con la distancia, reducido por armadura como siempre. En los últimos 3 minutos (quedan 3, 2 y 1) el daño es el justo para vencer vida + absorción + 6 tras las reducciones de la víctima: revienta un tótem sí o sí. Tras reventar un tótem hay 3 s de gracia, solo en esos 3 minutos.
- **Crecimiento:** el primer cráter tiene 18 bloques de radio y cada 2 minutos se suman siempre 9 (el 50 % de 18): 18, 27, 36, 45 y 54. El meteorito y la explosión visual crecen en la misma proporción (x1, x1,5, x2, x2,5, x3). El cavado se reparte en más ticks cuanto mayor es el cráter, y el cuenco es menos profundo que ancho. Constantes `BASE_CRATER`, `CRATER_STEP` y `STEP_MINUTES` en `EventManager.java`.
