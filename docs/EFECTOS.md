# Motor de efectos propio

Referencia visual: **Fancy VFX 1.2.7** (Fabric 1.20.1, licencia ARR: todos los derechos reservados). Da la idea, no el código.

## Qué se puede y qué no
- **No** descompilar, abrir ni traducir sus clases, ni copiar sus texturas o sonidos. Tampoco poner su jar en `libs/`.
- **Sí** lograr efectos del mismo tipo (humo, ondas, estelas, temblor) con código y recursos propios, a partir de este documento.
- Nombres, estructura, tiempos y colores: los de aquí.
- Todo va dentro de Mutant Rebirth, sin librerías añadidas y sin ser requisito aparte.
- Analizado una vez a petición del usuario: solo estructura, opciones y API que usa. De ahí salen las ideas de capas por explosión, cinta con posiciones pasadas, temblor que decae y variante bajo el agua. No se copió código ni recursos.
- Solo afecta a los mutantes y sus armas. No cambia explosiones, rayos ni flechas vanilla.

## Estructura (`com.mutantrework`)

| Pieza | Función |
|---|---|
| `vfx/VfxType` | Enum: `WARNING, WARNING_LANE, SHOCKWAVE, CRACK, BLAST, IMPLOSION, SMOKE_BURST, TRAIL, SHAKE, FIRE_CRACK, SLASH, FORGE, ROAR, MUZZLE, CLOAK, STUN, SONIC, BURROW, DASH, ELECTRIC` y los de creeper, enderman y cerdo araña, explicados en el propio enum |
| `vfx/VfxPayload` | Paquete único servidor > cliente: tipo, posición, dirección, tamaño, color, duración, id de entidad (-1 si no hay) |
| `vfx/Vfx` | Lado servidor. `Vfx.send(level, tipo, pos, ...)` a jugadores a menos de 64 bloques. Atajos: `Vfx.warning`, `Vfx.slam` |
| `vfx/VfxEvents` | Explosión del creeper mutante y comando de prueba |
| `client/vfx/GroundMap` | Pinta marcas casilla a casilla sobre la altura real del terreno: suben escalones y bajan a hoyos |
| `client/vfx/VfxManager` | Lista de efectos activos: tick, dibujo y límite. Se vacía al cambiar de mundo |
| `client/vfx/GroundEffects`, `BurstEffects`, `FireEffects`, `HunterEffects`, `TrailEffect` | Los efectos del catálogo |
| `client/vfx/CreeperEffects`, `EndermanEffects`, `PigEffects` | Efectos propios de cada mutante |
| `client/vfx/*Ambience` | Efectos continuos que el cliente saca del estado de la entidad, sin paquetes |
| `client/vfx/Shapes` | Formas sueltas: haz, rayo, disco, esfera, malla, agujero, caja y aro. Posiciones relativas a la cámara |
| `client/vfx/ShaderCompat` | Avisa si Iris está dibujando sombras |
| `client/vfx/VfxDraw` | `RenderType`, color y vértices |
| `client/vfx/ScreenShake` | Temblor acumulado, con tope |
| `client/vfx/particle/*` | Partículas: humo, resplandor, chispa, escombro |

Un ataque manda **un** paquete y el cliente genera todo lo demás. No enviar partículas una a una.

## Cómo se hace en NeoForge 1.21.1
- Red: `RegisterPayloadHandlersEvent` y `PacketDistributor.sendToPlayersNear`. Las clases de cliente no se cargan en el servidor dedicado.
- Partículas: `DeferredRegister` de `PARTICLE_TYPE` + `RegisterParticleProvidersEvent` + `assets/mutantrework/particles/*.json`. Crear cada json junto con su registro.
- Ondas, avisos, grietas y estelas: geometría propia en `RenderLevelStageEvent`, etapa `AFTER_PARTICLES`, restando la posición de la cámara.
- Temblor: `ViewportEvent.ComputeCameraAngles`. Solo gira la cámara; nunca mueve al jugador.
- Explosión del creeper mutante: `ExplosionEvent.Detonate` cuando el origen es `MutantCreeper`.
- Confirmar todas las firmas en `referencia/minecraft/`.

## Iris y Complementary
- Usar solo `RenderType` vanilla (`entityTranslucentEmissive`). `eyes` no sirve: ignora la transparencia y nuestras texturas son blancas con alfa. **Sin shaders propios**: los packs los ignoran o los rompen.
- Luz completa (`LightTexture.FULL_BRIGHT`) en lo que brilla; luz del mundo en humo y escombro.
- Lo emisivo suma luz con shaders: el negro desaparece y los colores claros se van a blanco. Para eso, `VfxDraw.DARK` (opaco) o `SHADOW` (transparente). `HALO` es luz redonda y suave.
- Pedir otro `RenderType` cierra el lote anterior: terminar una forma antes de pedir el siguiente.
- Lo invisible y los adornos no se dibujan si `ShaderCompat.isShadowPass()`: proyectarían sombra.
- Dibujar los planos del suelo a 0.02 de altura para que no parpadeen.
- Las partículas brillantes usan un `ParticleRenderType` aditivo con el shader vanilla.
- Los destellos van por encima del centro: a ras de suelo, el terreno los corta por la mitad.
- Probar siempre con shaders y sin ellos.

## Modelo de armadura del zombie
- `client/zombie/ZombieGearModel`: un modelo por pieza con el esqueleto del zombie mutante; `ZombieGearLayer` le copia la postura. El brillo va en una segunda pasada `RenderType.eyes` con textura negra opaca salvo el metal caliente.
- El comentario tras cada `box(...)` es su material. Tras cambiar un cubo: `python3 scripts/texturas_zombie.py` (reparte las UV en el propio Java y pinta).
- Poses en `ZombiePoses`: pares tick, valor que se suman a la pose base. Los momentos de golpe deben coincidir con los del ataque.

- Cuatro aspectos (`Gear.look`): uno por etapa y el robótico, que añade las piezas `robotic` y quita los pinchos. El hacha también; en manos del esqueleto lo decide el bit `ROBOT_AXE` de sus rasgos.
- Escudo de energía: capa `SHIELD`, cajas algo mayores que la armadura robótica con `VfxDraw.HEX`. Si crece la armadura, agrandarlas.

- Copias del hacha bumerán: `ThrownAxe.echo` guarda por dónde pasó en ambos lados; `AxeRenderer` las dibuja translúcidas y no en la pasada de sombras.
- Llamaradas de la espalda: `BackFire`, planos que miran a la cámara, con `RenderType.eyes` y `zombie_flame.png` (fondo negro, 8 cuadros), que pinta el mismo script. Con la armadura robótica no salen.

## Objetos en 3D
`client/item/GearItemRenderer` dibuja hacha, ballesta y huevo con el modelo de los mobs. Tamaño y giro de cada vista: `display` de `models/item/*.json`.

## Modelo del esqueleto cazador
- `client/skeleton/ClothesModel` (ropa), `CrossbowModel`, `ArmModel` (brazo suelto) y `SkeletonGearLayer`. Tras cambiar un cubo: `python3 scripts/texturas_esqueleto.py`.
- `SkeletonRig` recibe el hueso **base**: el constructor del original reasigna su parámetro y en TAIL ya no es la raíz.
- La altura de la ballesta está en `SkeletonAttack.SHOULDER`; debe coincidir con las poses de `SkeletonPoses`.
- Invisible (`camo` 1): `Camouflage` cancela el dibujo entero. Ni silueta, ropa, ojo, partículas ni sombra; no añadir nada que lo delate.
- Con las botas (`skeleton/Hover`) `getY()` sigue en el suelo para poder buscar camino; suben el modelo, los ojos y la caja de golpes. La caja solo baja durante su propio `tick()`. Lo que salga de su mano o lo siga debe sumar `Hover.lift(mob)`, en ambos lados.
- `HoverPart`: el juego busca a quién da un proyectil por tramos de 16 bloques, hasta 4 por debajo. Con el esqueleto muy alto esta parte recibe el golpe por él; al mirar `hit.getEntity()` usar `HoverPart.whole(...)`.

## Modelos del creeper, el enderman y el cerdo araña
- Creeper: `CreeperModels`; tras cambiar un cubo, `python3 scripts/texturas_creeper.py`.
- Escudos orbitales: `OrbitShields` (silueta repetida para dar grosor) con `creeper_shield.png`, que pinta el mismo script. El ángulo sale de la hora del mundo en `creeper/Orbit`, igual en ambos lados.
- Cerdo araña, jinetes y artilugios: `PigModels`; tras cambiar un cubo, `python3 scripts/texturas_cerdo.py` (quedan 18 filas libres de 128).
- El `setAngles` del cerdo original no recoloca el hueso base: `PigPoses` llama antes a `resetPose()`. Sin eso, una pose se queda pegada y pasa a los demás cerdos.

## Modelo del golem de nieve
- `GolemModels`; tras cambiar un cubo, `python3 scripts/texturas_golem.py`. Las poses están en `GolemPoses` y el equipo en `GolemGearLayer`.
- Con hacha lleva la capa `FORGE` en lugar de la armadura de hielo y los picos, y el hacha suma `AXE_FROST`. La escarcha, en manchas de 2x2: píxel a píxel parece ruido.
- Hielo: dibujarlo siempre con `IceShapes.frost`, que da dos pasadas, cuerpo translúcido y brillo suave. Solo con la primera, Complementary lo deja gris.

## Efectos atados a una entidad
El paquete lleva su id: mandarlo **después** de `addFreshEntity`. Si el cliente aún no la conoce, el efecto no sale. El botín se añade al mundo después de `LivingDropsEvent`, por eso su haz se manda un tick más tarde.

En `SHOCKWAVE`, la longitud de `dir` son los bloques que recorre la onda (1 o menos: 6).

## Probar sin pelear
`/mutantrework vfx <tipo> [tamaño 0.5-12]` (permiso 2) muestra el efecto donde se ejecuta.

## Predicciones que no se deben romper
- Salto del creeper: `MutantCreeperVfxMixin` repite la física del salto, incluido el giro hacia su ruta en el aire. Error medido: menos de 0.25 bloques en terreno plano. Otra explosión en pleno vuelo lo desvía.
- Flecha mutante: el modelo se dibuja lejos de su posición real; `TrailEffect.arrowTail` lo compensa.

## Catálogo

| Efecto | Aspecto | Uso |
|---|---|---|
| **Onda** | Anillo en el suelo que crece rápido y frena: `1 - (1 - t)^3`; 12 ticks; se apaga al final | Golpe del zombie, caída del creeper, Hulk Hammer |
| **Aviso** | Círculo o franja en el suelo que se llena durante la preparación y parpadea en los últimos 4 ticks | Todo ataque de área |
| **Grieta** | Textura con giro al azar; aparece en 2 ticks y se desvanece en 60 | Impactos pesados |
| **Estallido** | Destello de 3 ticks, onda, chispas con gravedad, escombro del bloque pisado y humo que sube | Creeper y muerte de jefes |
| **Bajo el agua** | Cambia fuego por burbujas y columna de salpicadura | Creeper en agua |
| **Humo** | 8 cuadros, sube despacio, crece y se oscurece; 25 a 40 ticks | Embestida, caídas, última vida del zombie |
| **Estela** | Cinta con las últimas 10 posiciones, girada hacia la cámara y más fina en la cola | Flechas mutantes, rocas, embestida |
| **Implosión** | Chispas que se juntan en el centro antes de explotar | Muerte del creeper |
| **Grieta en llamas** (`FIRE_CRACK`) | Franja de lava de bordes rotos que avanza 1 bloque por tick, arde y se enfría. `dir` lleva la dirección por los bloques que recorre | Hachazo del zombie |
| **Corte** (`SLASH`) | Media luna en el aire. Tamaño negativo = de izquierda a derecha | Corte del zombie |
| **Forja** (`FORGE`) | Destello corto y lluvia de chispas | Ponerse una pieza, hacha nueva |
| **Rugido** (`ROAR`) | Anillos seguidos, aliento y temblor | Rugidos del zombie |
| **Fogonazo** (`MUZZLE`) | Destello corto hacia `dir` | Disparos del esqueleto |
| **Camuflaje** (`CLOAK`) | Humo oscuro y chispas | Aparecer y desaparecer en el acecho |
| **Aturdimiento** (`STUN`) | Destello y anillos | Mina de aturdimiento |
| **Sónico** (`SONIC`) | Anillos a lo largo de toda `dir` | Flecha de sculk |
| **Enterrarse** (`BURROW`) | Bloques levantados alrededor de los pies | Ráfaga del esqueleto |
| **Salto** (`DASH`) | Tres cintas a distinta altura del cuerpo y polvo al arrancar | Dash y saltos del esqueleto |
| **Rayos** (`ELECTRIC`) | Líneas quebradas de 6 tramos que se rehacen cada 2 ticks. Desde tamaño 1 añade destello y anillo | Red eléctrica |
| **Aura** (pendiente) | 2 o 3 resplandores suaves que laten | Tiro cargado, última vida |
| **Arcos** (pendiente) | Línea quebrada de 6 a 8 tramos que se rehace cada 2 ticks | Creeper cargado |
| **Pinchos** (`ICE_SPIKES`) | Cristales que brotan en filas y se hunden | Pinchos del golem |
| **Aliento** (`FROST_BREATH`) | Cono de escarcha y copos | Golem con hacha |
| **Hielo roto** (`ICE_SHATTER`) | Trozos de cristal que saltan y caen | Impactos y agarres del golem |
| **Temblor** | Decae según el cuadrado del tiempo y con la distancia; máximo 3 grados | Golpes grandes |

Colores: zombie `#7BC24A`, esqueleto `#E8E2CF`, enderman `#C45CFF`, creeper `#5CFF6B` y cargado `#6FD8FF`, peligro `#FF5A3C`.

## Texturas propias
Ya creadas en `assets/mutantrework/textures/`: `particle/` (glow, spark, debris_0 a 2, smoke_0 a 7) y `vfx/` (ring, trail, warning, crack, lane, fissure, slash, halo, hex, mesh, beam, solid y otras). Son blancas, salvo `stars` y `void_crack`, con transparencia; el color se da al dibujar. Para cambiarlas, editar `scripts/texturas.py` y ejecutarlo.
Sonidos: solo vanilla, variando tono y volumen. Excepciones pedidas por el usuario (`ModSounds`): `buster_shot`, el cañón del zombie, y `minigun_shooting` y `minigun_finish`, la minigun del creeper. En mono, o no se atenúan con la distancia. El usuario confirmó que puede usar los tres: los de la minigun, y `buster_shot`, que es de uso libre.

## Límites
- Máximo 64 efectos y 600 partículas propias a la vez; si se pasa, no crear más.
- Respetar el ajuste de partículas de Minecraft: la mitad en "Reducidas", solo avisos en "Mínimas".
- A más de 48 bloques, sin humo ni escombro.
- Los avisos de peligro siempre se ven: son parte del combate.
- Sin crear objetos en cada cuadro si se pueden reutilizar.

## Configuración (tipo CLIENT)
`vfxQuality` (LOW, MEDIUM, HIGH), `vfxShake` (0 a 100 %, por defecto 60), `vfxFlashes` (sí/no, por fotosensibilidad), `vfxTrails`, `vfxSmoke`.
