# Compatibilidad: pack "owo"

Pack de referencia: instancia `owo` de Prism Launcher (`mods_dir` en `gradle.properties`). Minecraft 1.21.1, NeoForge 21.1.268. Lo que se haga debe funcionar con estos mods.

- `./gradlew runPack`: abre el juego de desarrollo con los mods y shaders de la instancia, copiados a `run/pack`. No modifica la instancia.
- `./gradlew instalar`: copia el mod a la instancia como `mutantrework.jar`.

"Visto" sale de revisar los jars (nombres de mixins y etiquetas de datos). "Precaución" es lo que hay que probar; no son fallos confirmados.

| Mod | Visto | Precaución |
|---|---|---|
| **Iris 1.8.14 + Sodium 0.8.15** (Complementary Reimagined r5.10.1, Euphoria) | Mixins en `LevelRenderer`, `GameRenderer` y `ParticleEngine` | Solo `RenderType` vanilla. Probar con y sin shaders |
| **ImmediatelyFast** | Mixins en `GameRenderer` y agrupado de dibujo | Cerrar siempre los lotes propios (`endBatch`) |
| **EntityCulling** | Oculta entidades tapadas y se salta su tick de cliente | No contar tiempo de un efecto en el tick de cliente del mob. No dibujar avisos dentro del renderer del mob: usar `RenderLevelStageEvent` |
| **Sable / Aeronautics** | Mixins en cámara, `Entity`, `LivingEntity`, `clip` y flechas | Temblor de cámara a bordo de una nave; ondas, avisos y embestida sobre naves |
| **Create 6.0.10** | Mixins en `Camera`, `Entity` y `ProjectileUtil` | Temblor de cámara montado en un tren |
| **TaCZ 1.2.0** | Sus balas no están en `is_projectile` | El Enderman mutante es inmune a proyectiles, pero no por esa vía a las balas. El portal que devuelve proyectiles tampoco las devuelve. Tenerlo en cuenta al equilibrar |
| **Lithium** | Mixins en rutas, navegación y colisiones | Goals nuevos: usar la navegación normal, sin tocar sus campos internos |
| **C2ME** | Generación de mundo en varios hilos | No tocar entidades ni el nivel fuera del hilo del servidor |
| **Dynamic Waters** | Mixins en `Entity`, `LivingEntity` y partículas de agua | Efectos bajo el agua del creeper |
| **mutanthunter 0.1.0** | También convierte al esqueleto mutante en cazador | Incompatible: duplica ataques y equipo. Desactivado en "owo" (`.jar.disabled`) por decisión del usuario |
| **modSyncer** | Descarga lo que pide el servidor | Para jugar en el servidor, este mod, Mutant Monsters y Puzzles Lib deben estar también allí |

`SoundEngineMixin` baja el volumen cerca del agujero negro y durante el rugido del Enderman: es lo primero que mirar si otro mod de sonido falla.

## Probado
- 2026-12-25: `runPack` llega al menú con los 34 mods del pack y `MutantEndermanHeldBlocksMixin` se aplica. Sin probar dentro de un mundo ni con shaders activos.
- 2026-12-25: zombie mutante probado dentro de la instancia "owo" (34 mods), con y sin Complementary Reimagined: todos los ataques, pared, suelo, escudo, creativo y resurrección, sin errores y a unos 60 fps. Roca, lanzamiento del hacha, combo y excavación solo se han visto sin shaders.
- 2026-12-26: esqueleto cazador probado dentro de "owo" en un mundo plano: todos los ataques, trampas, red, escudo, brazo, muerte, creativo, objetivo que muere y objetivo en la misma posición, sin errores y a unos 60 fps. La recarga se probó recreando el mob desde sus datos guardados, no cerrando el mundo. Con Complementary: detección, flecha, sculk, red, brazo y una pelea de 75 segundos; el resto solo sin shaders.
- 2026-12-26: flechas rápidas, dash y saltos (también en una isla rodeada de lava y foso), trampas lejanas y descarga de la red probados en "owo" sin errores. Con Complementary: flecha, dash, trampas y red.
- 2026-12-26: creeper, enderman y cerdos cazadores probados en "owo" con Complementary, de día y en un mundo plano: todos los ataques, cacería, arpón ganado y perdido, baliza con llegada del esqueleto, doma, monta por pared y techo, y botín. Sin errores. Falta: aparición natural, de noche, sin shaders (enderman y cerdos), servidor dedicado, varios jugadores y equilibrio.
- 2026-12-28: etapas y cooperación probadas con `runClient` (sin shaders). Con `runPack` y Complementary: etapas 1 a 3, ametralladoras, cañón, escudo, armaduras, botas y cabeza del creeper; el resto de la cooperación solo sin shaders. `runServer`: los cuatro mutantes durante 20 segundos sin errores. No probado dentro de la instancia "owo" ni con varios jugadores.
- 2026-12-28: segunda tanda de la cooperación con `runClient`, mundo plano y sin shaders: botas y fuego del dash, ballesta con hacha, arpón al mensajero, invisibilidad, escudos orbitales, persecución a 90 bloques en las tres etapas y olvido al morir el jugador. Falta: con shaders y en "owo", otra dimensión, el abanico del cañón, los misiles y los zombies de la horda.
- 2026-12-29: golem de nieve probado en "owo", mundo plano: todos los ataques, equipo, niveles, órdenes, derribo, botín por etapas, nevada, magma y Nether, y cinco peleas libres junto a un aldeano y un lobo sin daño amigo. Con Complementary: armaduras, pinchos, estacas, freezequinesis y cadenas; el resto solo sin shaders. Falta: servidor dedicado, varios jugadores, terreno irregular y equilibrio.
- 2026-12-29: fase 5.9 probada en "owo", mundo plano. Los cuatro mutantes contra Warden y Wither (jefes quietos, el golpe lo daba la prueba): no empiezan, responden, hacen daño y vuelven a por el jugador. Con y sin Complementary: golem con hacha y objetos en 3D. Con Complementary: llamaradas, con y sin peto, y los interruptores apagados. Falta: Warden y Wither con su IA, varios jugadores y servidor dedicado.
- 2026-12-29: fase 5.10. En "owo" sin shaders: botas (alturas, techo, flechas), Warden, huevo del Nether y golem sin dueño. Con `runClient`: golpe a 0.85, impactos a 6 bloques entre tramos, Wither quieto y los dos sonidos de la minigun (que se lanzan; no escuchados). Con `runPack` y Complementary: copias del hacha y llamaradas. Falta: botas con shaders, bloques sueltos y cuevas, varios jugadores y servidor dedicado.
- 2026-12-29: fase 5.11. Con `runClient`: botas a 4 y 7 bloques, dash con empujón, copias del hacha solo con Hulkbuster y seis mutantes contra un Warden. Con `runPack` y Complementary: miniguns, inventario del golem, reanimación con la poción, guardado antiguo con varias armas y armadura de redstone. Falta: Wither con varios mutantes, varios jugadores y servidor dedicado.
- 2026-12-29: armadura del cerdo araña. Con `runPack` y Complementary: ponerla, quitarla, recargar, muerte del cerdo y probabilidad de los jinetes (300 por caso). Falta: varios jugadores y servidor dedicado.
- 2026-12-29: cámara del cerdo araña y hachas en "owo", con y sin Complementary: pared, techo, primera y tercera persona, golem en reposo y atacando. Salto (suelo y pared) solo con `runClient`. Falta: ver al esqueleto con el hacha (su posición sale del cálculo), teclas y ratón reales, segundo pasajero, varios jugadores y servidor dedicado.
- 2026-12-29: escalones de 1 bloque y controles del cerdo araña en "owo", con teclas simuladas (W, S, A, D, W+D) en suelo, pared, techo y esquina exterior; giro de ratón en la pared. Falta: teclado y ratón reales, varios jugadores y servidor dedicado.
- 2026-12-29: la cámara del cerdo araña ya no se inclina (sustituye a lo anterior). En "owo", sin shaders y con teclas simuladas: W, S, A y W+D por suelo, pared, techo y salientes, primera y tercera persona, y salto desde la pared. Falta: teclado y ratón reales, Complementary, varios jugadores y servidor dedicado.
- 2026-12-29: `vfxPigCamera` (la cámara gira con el cerdo araña) queda como opción apagada por defecto. El usuario la probó en juego: usable, pero aún con fallos sin detallar.
- 2026-12-30: fase 5.12 en servidor de pruebas (gametest), solo con Mutant Monsters y Puzzles Lib, mundo plano: 30 duelos forzados entre mutantes (etapas inicio y End), 50 peleas forzadas con zombie, esqueleto, creeper, saqueador y devastador desde los dos lados, defensores, mascotas, Warden y Wither con su IA, rebote de golpes y efectos, y vuelta al jugador (simulado). El golem de hierro no ataca por su cuenta al creeper mutante, y ningún golem al cerdo araña salvaje: es así en el original. Falta: verlo en el cliente, en "owo", con shaders, con una vara de pelea real y con varios jugadores.
