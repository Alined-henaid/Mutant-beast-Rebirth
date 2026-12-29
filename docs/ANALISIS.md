# Análisis de Mutant Monsters 21.1.1

Revisado con el código oficial (rama 1.21.1, commit 6557016) y contrastado con el jar. Rutas relativas a `referencia/mutantmonsters/Common/src/main/java/fuzs/mutantmonsters/`.

## Datos base

| Mutante | Vida | Daño | Velocidad | Rango | Clase |
|---|---|---|---|---|---|
| Zombie | 150 + 3 resurrecciones al 25 % | 12 | 0.26 | 35 | `world/entity/mutant/MutantZombie` |
| Esqueleto | 150 | 3 | 0.27 | 48 | `MutantSkeleton` |
| Creeper | 120 | 5 | 0.26 | por defecto | `MutantCreeper` |
| Enderman | 200 | 7 | 0.30 | 96 | `MutantEnderman` |
| Golem de nieve | 80 | proyectil | 0.26 | aliado | `MutantSnowGolem` |
| Cerdo araña | 40 | 3 | 0.25 | montura | `SpiderPig` |

Zombie, esqueleto, creeper y enderman heredan de `AbstractMutantMonster`: navegación propia, rompen hojas y saltan al chocar. Zombie y esqueleto se curan 2 de vida cada 5 s de noche.

## Ataques actuales

**Zombie**: golpe al suelo con onda sísmica (25 ticks, impacto en el 12, alcance 8), lanzar al aire y embestir (15), rugido que invoca zombies (120). Solo muere del todo si arde o agota sus vidas. No tiene respuesta a jugadores en torres o fuera de alcance.

**Esqueleto**: golpe (14, impacto en el 3), costillas (20, impacto en el 6, daño +6), disparo (32, sale en el 26), salto con ráfaga (30, dispara del 24 al 27). Al disparar se queda quieto; no mantiene distancia.

**Creeper**: salto explosivo, carga de 100 ticks que cura 30 si no se le interrumpe a golpes, invoca hasta 4 minions. Las explosiones lo curan. Al morir atrae entidades y explota a los 100 ticks. No usa `AnimatedEntity`.

**Enderman**: golpe con 4 brazos, robar y lanzar bloques, mirada, teletransporte, grito (165), clones (hasta 600), tele-golpe (30). Inmune a proyectiles y a casi todo durante teletransporte y grito.

El daño sísmico, de grito, de fragmentos y de esqueleto al morir **ignora por completo la armadura** (`data/minecraft/tags/damage_type/bypasses_armor.json`).

**Golem de nieve** (aliado): lanza bloques de hielo, huye de la lluvia y del daño, y se daña con calor y agua. El rework quita sus goals de prioridad 1 a 4 y pone los de `GolemGoals`.

## Bugs confirmados en el código

| # | Dónde | Problema | Efecto |
|---|---|---|---|
| 1 | `MutantEnderman` guardar/cargar | `Index` se escribe en la etiqueta padre y la lista se lee con tipo 9 en vez de 10 | Los bloques robados desaparecen al recargar. **Corregido en la base** |
| 2 | `MutantSkeleton$MultiShotGoal.tick` | Cada tick dispara la tanda anterior; la del tick 27 se borra en `stop()` | Salen 18 flechas de 24 |
| 3 | `MutantZombie` (onda, lanzar, rugido, golpe), `MutantEnderman.teleportAttack` y muerte, `MutantCreeper.tickDeath`, golpes de esqueleto y enderman | División por distancia sin comprobar cero | Velocidad NaN si coinciden las posiciones. La 21.1.1 solo lo arregló en el golpe del creeper. En `teleportAttack` basta con coincidir en X **o** en Z |
| 4 | `MutantEnderman$ScreamGoal.tick` | Los efectos negativos solo se aplican si `entity instanceof Mob` | A los jugadores solo les hace 4 de daño y les mueve la cámara |
| 5 | `MutantEnderman$ScreamGoal.tick` | `setRaining(false)` | Cada grito cambia el clima del mundo |
| 6 | `MutantArrow` y `MutantSkeleton` | `setBaseDamage` comentado | Las flechas usan el daño base vanilla (2) |
| 7 | `handler/SpawningPreventionHandler` | Recorre **todas** las entidades del nivel por cada parte o fragmento creado | Tirones: 18 recorridos al morir el esqueleto y muchos más con el enderman |

El 4, el 5 y el 6 podrían ser decisiones del autor; se tratan como cambios de equilibrio con interruptor.

## Puntos de enganche útiles
- `AnimatedEntity.sendAnimationPacket(mob, anim)`: inicia una animación y la sincroniza.
- `SeismicWave.createWaves(level, lista, x1, z1, x2, z2, y)`: onda en línea recta. La lista `seismicWaveList` del zombie es privada (`@Shadow`).
- `EntityUtil`: `disableShield`, `sendPlayerVelocityPacket`, `sendParticlePacket`, `teleportTo`, `getHeadAngle`.
- `MutatedExplosionHelper.explode(...)`: explosión que respeta a los mutantes y castiga escudos.
- `ThrowableBlock`: bloque lanzable. El constructor público `(x, y, z, LivingEntity)` sirve para la roca del zombie, pero `blockState` es privado (hace falta accessor).
- Tag `mutantmonsters:mutants`: los cinco mutantes principales.
- `goalSelector` es público en NeoForge, pero es mejor `registerGoals` para no duplicar goals.
- Loot en `data/mutantmonsters/loot_table/entities/`. El creeper no suelta objetos sino una entidad huevo, y el esqueleto suelta sus partes por separado.
