# Plan de Mutant Rebirth

Idea: que cada mutante tenga identidad, fases y ataques con aviso claro. Más difícil por ser variado, no por tener más vida. Los números son punto de partida; todo es configurable.

## Fase 0: base y correcciones
- [x] Proyecto, configuración y dependencias
- [x] Bug 1: bloques del Enderman (escrito; falta compilar y probar)
- [ ] Compilar, arrancar con los tres mods y comprobar el bug 1 recargando el mundo
- [ ] Bug 2: última tanda de flechas
- [ ] Bug 3: proteger todas las divisiones por cero
- [ ] Bug 7: contar solo cerca de la entidad, o llevar un contador

## Fase 1: ajustes generales
- [x] Aparición, vida, daño, velocidad y espera entre ataques por mutante, en porcentaje: `config/mutantrework-mutantes.toml` (`MutantsConfig`, `MutantTuning`)
- [x] Los pesos de aparición de `mutantmonsters-common.toml` no se aplican (`ownSpawns`)
- [ ] Probar en juego que, con el peso original a 0, los mutantes siguen apareciendo
- [ ] Interruptor para que la armadura cuente contra las ondas sísmicas (con 50 % de penetración)
- [ ] El grito del Enderman afecta a jugadores y no toca el clima (bugs 4 y 5)
- [ ] Daño de flechas configurable (bug 6)
- [ ] Barra de jefe opcional, apagada por defecto, solo para quien pelea cerca

## Fase 1.5: motor de efectos propio (ver EFECTOS.md)
Va antes de los jefes porque los avisos de sus ataques dependen de él.
- [x] Texturas originales
- [x] Paquete único, `VfxManager` y configuración de cliente
- [x] Aviso, onda, grieta y temblor
- [x] Partículas: humo, resplandor, chispa y escombro
- [x] Estallido y estela
- [x] Aplicarlo a los ataques que ya existen: golpe del zombie, salto y muerte del creeper, flechas mutantes
- [x] Probar con y sin shaders
- [ ] Probar en partida real: Hulk Hammer, calidad baja, partículas reducidas y servidor con varios jugadores

## Fase 2: Zombie, el caudillo con armadura
Diseño pedido por el usuario; sustituye a los ataques del original. Código en `zombie/`, `entity/` y `client/zombie/`.
- [x] 200 de vida, 3 resurrecciones, armadura de hierro (15) que conserva al revivir
- [x] Rugido de entrada: portadores inmortales le traen casco, pechera, grebas, botas y hacha
- [x] Modelo 3D de la armadura y el hacha al rojo vivo; poses propias por código
- [x] Puño al suelo con grieta, hachazo con grieta en llamas, corte doble
- [x] Escombro del suelo que pisa; tras 3 sin que se acerquen, lanza el hacha y forja otra
- [x] Salto con hachazo y combo aéreo (levanta, lanza el hacha, remata)
- [x] Rompe paredes y suelo si ya descubrió al jugador (respeta mobGriefing; no obsidiana ni bedrock)
- [x] Horda de todos los tipos con armadura y arma al azar (máximo 8)
- [x] Escudo inutilizado 100 ticks al bloquear
- [ ] Probar en partida real: equilibrio del daño, servidor con varios jugadores y terreno irregular

## Fase 3: Esqueleto, el cazador
Diseño pedido por el usuario; sustituye a los ataques del original. Código en `skeleton/`, `entity/` y `client/skeleton/`.
- [x] 180 de vida, 25 % de desviar proyectiles, capucha, ropa, carcaj, ballesta y ojo con llama al detectar
- [x] Trampas mientras no ha visto a nadie: minas con cable, para osos y de aturdimiento; vuelven a él al detectar
- [x] Flecha grande con estela, flecha explosiva que queda como mina, ráfaga con los pies enterrados, granadas
- [x] Acecho invisible por paredes y techo (máximo 3 disparos); un golpe lo cancela
- [x] Tres golpes de mano, agarre y red con forcejeo WASD
- [x] Arpón que arranca y parte el escudo; flecha de sculk contra quien se esconde
- [x] Brazo arrancado con vida propia y reincorporación
- [x] Flechas al triple de velocidad (6,6 bloques por tick la grande)
- [x] Dash y saltos: a veces mientras se mueve; para alejarse, solo si el jugador lleva 5 segundos cerca
- [x] Trampas entre 8 y 20 bloques de él, y patrulla más larga mientras no ve a nadie
- [x] Red eléctrica: descarga que ignora la armadura si el jugador no se suelta
- [ ] Probar en partida real: equilibrio del daño, servidor con varios jugadores, cuevas y terreno irregular

## Fase 4: Enderman, el vacío
Diseño de `habilidades_mutantes_definitivo.txt`; sustituye a los ataques del original. Código en `enderman/`, `entity/` y `client/enderman/`.
- [x] 250 de vida; al aparecer de forma natural sale de un agujero negro o con el huevo del Nether (con químico X, los otros huevos o `/summon`, de una vez)
- [x] Puño, puños por portales, cadenas, enderquinesis, rugido que invierte controles y cámara, secuestro, bloques robados
- [x] Señuelos que lo hacen invulnerable, copia del jugador, imágenes al moverse y portal que devuelve proyectiles
- [x] Probado en "owo" con shaders: todos los ataques
- [ ] Probar: aparición natural, de noche, sin shaders, servidor con varios jugadores y equilibrio
- Simplificado respecto al txt: sin silueta en la segunda onda del rugido, sin curvatura de lente ni hierba doblada, la copia solo brilla al atacar y el secuestrado no lleva contorno de mano

## Fase 5: Creeper, la bomba robot
Diseño del mismo txt; sustituye a los ataques del original. Código en `creeper/`, `entity/` y `client/creeper/`.
- [x] 200 de vida; al 75 % se rasga la piel y aparece el robot con 4 placas de blindaje
- [x] Silo, TNT pegajosa, taladros, drones, cabezazo, salto, esfera de energía, TNT rodante, antorchas que reparan y muerte
- [x] Probado en "owo": todos los ataques, y recreado desde sus datos guardados
- [ ] Probar: equilibrio, placas según el lado, servidor con varios jugadores y rendimiento

## Fase 5.5: Cerdo araña y jinetes
Diseño del mismo txt (sección 3 y mecánicas 4.1 a 4.3 del esqueleto). Código en `pig/`, `entity/` y `client/pig/`. Para verlos: `/mutantrework cazadores`.
- [x] Trío de tirador, trampero y embestidor: 100 de vida compartida entre cerdo y jinete; aparece poco, de noche y en cuevas
- [x] Se esconde colgado del techo; anda por paredes y techos, también montado por el jugador
- [x] 11 ataques de jinete, 5 de cerdo y cacería de los tres juntos
- [x] Baliza, bengala y llegada del esqueleto mutante con rugido (uno por pelea)
- [x] Ballesta con arpón: botín del esqueleto; arranca al jinete si al cerdo le queda poca vida
- [x] Cerdo sin jinete o salvaje: una chuleta cruda o un ojo de araña lo doma, y al domado le cura 5 corazones (`pigFeed`). La silla solo hace falta para montar
- [x] Shift y clic derecho de su dueño: se queda quieto, también en pared y techo, sin seguir ni atacar (`pigStay`, `StayGoal`). Otra vez, o al montarlo, se suelta
- [ ] Probar en juego las dos anteriores (las prueba el usuario)
- [x] Baliza como objeto (`call_beacon`, `BeaconItem`) en la pestaña del mod. Puesta a mano no depende de ninguna pelea y el esqueleto llega también ante alguien en creativo; en la etapa inicial llega el del Nether, porque el original no sabe atrapar la bengala
- [x] Baliza como objeto probada en juego por el usuario
- [x] Probado en "owo" con shaders
- [ ] Probar: aparición natural, de noche, susto a distancia, dos jugadores, datos guardados, teclas reales al montar y equilibrio

## Fase 5.7: etapas del mundo y cooperación
Diseño pedido por el usuario. Código en `stage/`, `coop/` y los paquetes de cada mutante. Cambia lo dicho arriba: la vida es el doble (zombie 400, esqueleto 360, creeper 400, enderman 500).
- [x] Tres etapas: inicio, primer viaje al Nether y primera entrada al End. Suben para todo el mundo; cada mutante conserva la suya. Se apagan con `stages`. Cada subida muestra un mensaje a todos, una sola vez por mundo y en inglés también con el juego en español (textos del usuario)
- [x] 12 huevos (mutante y etapa) y el del cerdo araña domado
- [x] Tregua (`truce`, en `coop/Truce`): los ataques de un mutante, de lo que lanza y de lo que invoca no dañan, empujan ni dan efectos a otros mutantes, en ninguna etapa. Única excepción: la explosión con la que muere el creeper. Tampoco dañan ni persiguen a otros mobs (`spareMobs`), salvo las peleas de la fase 5.12; la explosión final del creeper sí los daña, pero no los atrae. Todo ataque nuevo debe filtrar con `canHarm(atacante, víctima)` o `Truce.spares(atacante, víctima)`
- [x] Etapa 1: aspecto sencillo, ataques originales y unos pocos nuevos; sin cazadores
- [x] Etapa 2: rocas en marcha, agarre con forcejeo, piezas que se caen, cadenas en los portales, más movilidad
- [x] Etapa 3: netherite y fuego morado, giro con hacha, esqueleto wither con acero, ametralladoras, enderman reforzado
- [x] Zombie y esqueleto: hacha bumerán, mensajeros con mejoras, ancla, brazo en la espalda
- [x] Enderman y creeper: TNT por portales, traslado del creeper, antorchas moradas, enderquinesis eléctrica
- [x] Creeper y esqueleto: capa mejorada, ballestas dron, botas, salto invisible, cabeza que lanza TNT
- [x] Creeper y zombie: núcleo y armadura robótica, escudo de 75, visión térmica, cañón, casco y rodilleras, cubrirse detrás
- [x] Persecución sin límite (`endlessChase`, `coop/Hunt`): no olvidan al jugador marcado hasta que muere; en otra dimensión lo esperan. El despawn normal no cambia
- [x] Zombie: sin bebés, hacha siempre bumerán, cañón de tres disparos en abanico y hacha robótica
- [x] Esqueleto: ballesta con el hacha en la otra mano, arpón a los mensajeros que tardan más de 7 segundos, invisibilidad total, flota con las botas (alturas en la fase 5.10) y su dash deja fuego
- [x] Creeper: misiles menos precisos en el Nether y cuatro escudos orbitales (100 de vida extra) con las ametralladoras
- [x] Servidor dedicado: arranca y los cuatro mutantes pelean sin errores
- [ ] Probar en partida real: equilibrio, varios jugadores, terreno irregular, aparición natural y los cuatro mutantes a la vez

## Fase 5.8: golem de nieve mutante
- [x] Base (`golem/`, `golemRework`): armadura de hielo de 6, inmune a lluvia, calor y Nether (el magma sí daña), sin rastro de nieve, cura lenta y extra si le nieva encima
- [x] Ataques de área: bloques de hielo, pinchos y anillo. Nunca dañan al dueño, jugadores, aldeanos ni mascotas (`GolemCombat.canHarm`): todo ataque nuevo del golem debe pasar por ahí
- [x] Equipo con clic derecho: hacha de zombie (14), armadura de esqueleto y arpón (10), huevo mecanizado (6), mano de enderman (6)
- [x] Diez niveles por matar o con objetos de mutantes; se guardan con el mundo
- [x] Derribado un minuto: bloque de hielo y Chemical X lo levantan; si no, muere y pierde el equipo
- [x] Órdenes con la mano vacía: clic, seguir o no; agachado, quieto
- [x] Botín desde la etapa Nether: hacha lanzable y encantable, huevo mecanizado, mano y arpón
- [ ] Probar en partida real: equilibrio contra mutantes, varios jugadores y terreno irregular

## Fase 5.9: forja helada, rivales y objetos en 3D
- [x] Golem con hacha: armadura de metal con escarcha y calor (`golemForge`); sustituye a los picos de hielo. Los demás equipos no cambian
- [x] El golem gana la mitad de experiencia por matar (`golemKillXp`, 0.5). La de los objetos no cambia
- [x] Warden y Wither (`bossFeud`, `coop/Feud`): si golpean a un mutante, ese mutante los toma de objetivo y sus ataques los dañan. Tras 30 segundos sin golpes o al morir el jefe, vuelve a por el jugador. Nunca empiezan los mutantes
- [x] Zombie en el End: llamaradas moradas en la espalda del peto (`zombieBackFire`); se apagan si se le cae
- [x] Hacha, ballesta con arpón y huevo mecanizado en la pestaña de Mutant Monsters y con modelo 3D
- [x] Sonido propio del cañón del zombie (`buster_shot`)
- [x] Licencia de `buster_shot.ogg`: uso libre, confirmado por el usuario
- [x] Licencia de `minigun_shooting.ogg` y `minigun_finish.ogg`: uso libre, confirmado por el usuario
- [ ] Probar en partida real: Warden y Wither con su propia IA

## Fase 5.10: botas en alto, copias del hacha y minigun
- [x] Contra el Warden o el Wither el zombie pide armadura y hacha, como contra un jugador. Siguen siendo solo contra jugadores: impostor, agarre, red y bomba pegajosa
- [x] Botas propulsoras: flota a 4 bloques y a ratos sube a 7 (`bootsSoar`), también la caja donde se le pega. Baja a 0.85 para el golpe, la red y el hacha, y al suelo para la ráfaga
- [x] El huevo del Enderman del Nether abre un agujero negro del que sale
- [x] Golem de nieve sin dueño: cualquiera le da equipo y sigue sin dueño; subirlo de nivel es solo de su dueño
- [x] Con la armadura robótica no hay llamaradas en la espalda
- [x] Con la Hulkbuster, el hacha bumerán deja 4 copias que la siguen y hacen el 25 % del daño, máximo 2 golpes de copia por víctima a la ida y 2 a la vuelta (`zombieAxeEchoes`)
- [x] Minigun del creeper: sonido propio de disparo y de final

## Fase 5.11: todos contra el jefe e inventario del golem
- [x] Con las botas el dash y el salto llegan un 50 % más lejos, van casi al doble de velocidad y empujan sin daño a quien pillen en medio o debajo (`bootsDash`)
- [x] Torreta del creeper: 4 miniguns (patas y hombros), 20 s y balas de 1.2
- [x] Si el Warden o el Wither pega a un mutante, todos los que estén a 48 bloques van a por él y se ayudan (`bossFeudHelp`). Al acabar vuelven al jugador
- [x] Golem de nieve: un solo equipo a la vez. Dar otro devuelve el anterior; los guardados con varios se quedan el activo y sueltan el resto
- [x] Golem de nieve: inventario con la mano vacía (`golemInventory`), hueco de arma, hueco de Chemical X (máximo 1: si cae la gasta y se levanta solo) y botones de seguir / dejar de seguir y quedarse quieto
- [x] Huevo mecanizado: placas, cables y luces de redstone sobre la armadura del golem
- [x] Cada jinete de la etapa End tiene un 10 % de soltar la armadura del cerdo araña (`pigArmorDrop`). Su dueño se la pone con clic derecho y la quita con tijeras: 12 de armadura, 3 de dureza y 30 % de resistencia al empuje. Al morir el cerdo, cae
- [x] Creeper: salta a otros sitios alrededor del jugador sin explotar, en todas las etapas, y así sale de sus agujeros (`creeperHop`, `Hop`)
- [x] Cerdo araña montado: la cámara va sobre el lomo y derecha (solo se inclinan el cerdo y el jugador; `vfxPigCamera` hace que gire con ellos) y el salto sube según la carga, hasta 4 bloques (`pigJump`)
- [x] Cerdo araña montado: sube y baja solo los escalones de 1 bloque en suelo, pared y techo; WASD y ratón responden igual en cualquier superficie
- [x] Hacha: agarrada por el mango en el golem, el esqueleto y las manos del jugador

## Fase 5.12: peleas con otros mobs
- [x] Los golpes, proyectiles y efectos de los demás mobs rebotan en los mutantes, con chispas y sonido (`bounceMobs`)
- [x] Golems de hierro y de nieve (también el mutante), lobos, zorros, guardias y mobs con dueño (cerdo araña y minicreeper domados) sí los dañan, y el mutante responde (`defenderFeud`). Lista ampliable: tag `mutantrework:defenders`. No llaman a otros mutantes; eso solo pasa con Warden y Wither
- [x] Otro mod puede forzar con `setTarget` una pelea entre dos mutantes, o entre un mutante y cualquier mob, desde los dos lados (`forcedFights`). A los que miran no les afecta
- [x] Al morir el rival, o sin golpes entre ellos (30 s; 60 s si es forzada), vuelve a por el jugador
- [ ] Probar en partida real: con una vara de pelea de verdad, chispas del rebote con shaders y equilibrio

## Fase 6: recompensas
- [ ] Hulk Hammer: golpe cargado con onda según el tiempo de carga
- [ ] Endersoul Hand y Creeper Shard con un uso extra cada una
- [ ] Bono por llevar la armadura de esqueleto completa
- [ ] Botín extra por pelear bien (rematar al zombie con fuego, desactivar al creeper)

## Fase 7: pulido visual
- [ ] Capas brillantes en ojos y grietas del cuerpo, compatibles con Iris
- [ ] Arcos eléctricos del creeper cargado y estallido bajo el agua
- [ ] Muerte propia para cada jefe
- [ ] Medir FPS con cinco mutantes y ajustar límites

## Fase 8: secundarios
- [x] Golem de nieve: aura de frío que ralentiza enemigos (nivel 10, fase 5.8)
- [ ] Variantes raras o por bioma, solo si el resto está pulido
