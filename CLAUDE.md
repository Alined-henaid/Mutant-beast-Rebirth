# Mutant Rebirth

Mod complemento (NeoForge 1.21.1, Java 21) que mejora los jefes de **Mutant Monsters 21.1.1**. El mod original queda intacto: solo se cambia mediante mixins, eventos y datos desde este proyecto.

## Trato con el usuario
- Responder en español, breve y directo.
- Si una tarea lleva más de 2 puntos de código: primero decir en pocas líneas qué se entendió y esperar su OK. Después, ejecutar sin más preguntas.
- No usa Blender. Las animaciones se hacen por código (ver abajo).
- PC: CachyOS, shell fish, i3-12100F, RTX 3050, 32 GB, 1366x768. Usa Iris con Complementary: los efectos deben verse bien con shaders.

## Dónde está cada cosa
- `docs/ANALISIS.md`: cómo funciona cada mutante por dentro y bugs confirmados. Leer antes de tocar un mutante.
- `docs/EFECTOS.md`: motor de efectos propio y sus reglas. Leer antes de cualquier efecto visual.
- `docs/COMPATIBILIDAD.md`: pack "owo" (Prism Launcher), los mods con los que debe funcionar todo. Leer antes de tocar cámara, render, daño o rutas.
- `docs/PLAN.md`: fases y su estado. Marcar lo terminado.
- `referencia/mutantmonsters/Common/src/main/java/fuzs/mutantmonsters/`: código del original (solo lectura).
- `referencia/minecraft/`: código de Minecraft y NeoForge (solo lectura). Verificar aquí las firmas; no adivinarlas.
- Si falta `referencia/`: `bash scripts/preparar.sh`.

## Comandos
- `./gradlew build`: compila; el jar queda en `build/libs/`.
- `./gradlew runClient`: abre el juego con los tres mods.
- `./gradlew runPack`: abre el juego con todos los mods de la instancia "owo".
- `./gradlew runServer`: servidor dedicado. La primera vez pide aceptar el EULA en `run/eula.txt`; eso lo hace el usuario.
- `./gradlew instalar`: copia a la instancia (requiere `mods_dir` en `local.properties`, que no se sube).

## Reglas técnicas
1. **Nunca** modificar `libs/` ni copiar clases del original. Extender con mixins.
2. Orden de preferencia: datos (tags, loot) > evento de NeoForge > `@Inject`/MixinExtras > `@Redirect`. `@Overwrite` prohibido.
3. Todo miembro añadido por mixin lleva prefijo `mutantrework$`.
4. Nombres Mojang en compilación y en ejecución: no hace falta refmap ni remap.
5. Goals internos (`MutantSkeleton$MultiShotGoal`, etc.) son package-private: usar `@Mixin(targets = "...")`. `AnimationGoal.mob` tiene descriptor `net/minecraft/world/entity/Mob`; hay que castear.
6. Goals nuevos: `@Inject` en TAIL de `registerGoals`. Los de ataque extienden `AnimationGoal` y van en prioridad 0 (Enderman: 1).
7. Cliente y servidor separados: todo lo de render va en `client` del json de mixins o en una clase `Dist.CLIENT`.
8. Cada fix y cada ataque tiene interruptor en `ReworkConfig`, con comentario en español y clave en `es_es.json` y `en_us.json`.
9. Antes de normalizar un vector comprobar que su longitud sea > 1e-4. El original no lo hace y produce NaN.
10. Rendimiento: nada de recorrer todas las entidades del nivel ni buscar caminos cada tick. Búsquedas de área cada 5-10 ticks.
11. No romper bloques sin comprobar mobGriefing.
12. Texturas y sonidos del original son "All Rights Reserved": referenciarlos por su id, no copiarlos al proyecto.
13. **Los VFX se logran con código propio**, escrito desde cero dentro de este mod (partículas, geometría, temblor de cámara) según `docs/EFECTOS.md`. Sin librerías de efectos ni código o recursos de otros mods. Fancy VFX es solo inspiración visual (ARR): no abrir, descompilar ni traducir su jar, aunque esté en el PC.

## Animaciones sin Blender
Los modelos se mueven por código. `EntityAnimation(duracion)` define cada ataque; el servidor manda su **índice** dentro de `getAnimations()`.
- Añadir una animación: `@ModifyReturnValue` en `getAnimations()` devolviendo el arreglo original con las nuevas **al final**. Nunca reordenar. El arreglo debe crearse una sola vez (static) y ser igual en cliente y servidor.
- Poses: mixin de cliente al `setupAnim` del modelo, en TAIL, con `@Shadow` de los `ModelPart`. Interpolar con `partialTick`.
- `MutantSkeletonModel` tiene un `Animator` de fotogramas clave reutilizable: `startPhase`, `rotate`, `move`, `endPhase`, `resetPhase`.
- `MutantCreeper` no implementa `AnimatedEntity`: usa banderas sincronizadas (`isCharging`, `isJumpAttacking`).

## Verificación
- Tras cada cambio: `./gradlew build` sin errores.
- Un mixin mal apuntado compila igual y falla al ejecutar. Los de entidades fallan al iniciar; los de goals internos, al aparecer el mob. Hay que arrancar el juego y hacer `/summon`.
- No decir que algo funciona si solo compiló: indicar qué se probó y qué falta probar en juego.

## Licencia
AGPL-3.0, igual que el original. Si se publica el jar, publicar también el código.
