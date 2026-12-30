package com.mutantrework;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/mutantrework-common.toml. Cada fix y cada ataque nuevo lleva su interruptor aqui. */
public final class ReworkConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.push("fixes");
    }

    public static final ModConfigSpec.BooleanValue ENDERMAN_HELD_BLOCKS = BUILDER
            .comment("El Enderman mutante conserva los bloques que carga al guardar y recargar el mundo.")
            .define("endermanHeldBlocks", true);
    public static final ModConfigSpec.BooleanValue OWN_SPAWNS = BUILDER
            .comment("La aparicion de los mutantes depende solo de mutantrework-mutantes.toml: no cuentan los pesos de mutantmonsters-common.toml.",
                    "Apagado, los dos ajustes se multiplican. Se aplica al volver a abrir el mundo.")
            .define("ownSpawns", true);

    static {
        BUILDER.pop();
        BUILDER.push("stages");
    }

    public static final ModConfigSpec.BooleanValue STAGES = BUILDER
            .comment("Los mutantes empiezan mas simples y mejoran cuando alguien entra por primera vez al Nether y al End.",
                    "Solo afecta a los que aparezcan despues. Apagado, todos aparecen como en la segunda etapa.")
            .define("stages", true);
    public static final ModConfigSpec.DoubleValue HEALTH_MULTIPLIER = BUILDER
            .comment("Multiplica la vida de los cuatro mutantes, en todas las etapas.")
            .defineInRange("healthMultiplier", 2.0, 0.1, 10.0);
    public static final ModConfigSpec.BooleanValue STAGE_ARMOR = BUILDER
            .comment("El esqueleto (8 y 14 puntos) y el creeper robot (10 y 16) ganan armadura con la etapa.",
                    "La del creeper baja con cada placa rota.")
            .define("stageArmor", true);

    static {
        BUILDER.pop();
        BUILDER.push("zombie");
    }

    public static final ModConfigSpec.BooleanValue ZOMBIE_REWORK = BUILDER
            .comment("Activa el rework del zombie mutante. Apagado, pelea como en el mod original.",
                    "Afecta a los que aparezcan o se carguen despues del cambio.")
            .define("zombieRework", true);
    public static final ModConfigSpec.DoubleValue ZOMBIE_HEALTH = BUILDER
            .comment("Vida maxima del zombie mutante (original: 150).")
            .defineInRange("zombieHealth", 200.0, 1.0, 1024.0);
    public static final ModConfigSpec.BooleanValue ZOMBIE_GEAR = BUILDER
            .comment("Al descubrir a un jugador ruge y sus zombies le traen la armadura y el hacha.",
                    "Apagado, pelea sin armadura y sin los ataques de hacha.")
            .define("zombieGear", true);
    public static final ModConfigSpec.DoubleValue ZOMBIE_MAX_HARDNESS = BUILDER
            .comment("Dureza maxima de los bloques que rompe a punetazos (piedra 1.5, hierro 5, obsidiana 50).")
            .defineInRange("zombieMaxHardness", 25.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue ZOMBIE_SHIELD_TICKS = BUILDER
            .comment("Ticks que queda inutilizado un escudo al bloquear sus golpes (20 = 1 segundo).")
            .defineInRange("zombieShieldTicks", 100, 0, 1200);
    public static final ModConfigSpec.IntValue ZOMBIE_ROCKS_BEFORE_AXE = BUILDER
            .comment("Rocas que lanza sin que el jugador se acerque antes de enojarse y lanzar el hacha.")
            .defineInRange("zombieRocksBeforeAxe", 3, 1, 20);
    public static final ModConfigSpec.IntValue ZOMBIE_HORDE_MAX = BUILDER
            .comment("Zombies invocados que puede tener vivos a la vez.")
            .defineInRange("zombieHordeMax", 8, 0, 40);
    public static final ModConfigSpec.BooleanValue ZOMBIE_LOSE_ARMOR = BUILDER
            .comment("Cada vez que lo derriban pierde a la vista una pieza de armadura. No pierde proteccion.")
            .define("zombieLoseArmor", true);
    public static final ModConfigSpec.BooleanValue ZOMBIE_BACK_FIRE = BUILDER
            .comment("Ultima etapa: llamaradas moradas en la espalda de la armadura. Se apagan si pierde el peto y no salen con la armadura de robot.")
            .define("zombieBackFire", true);
    public static final ModConfigSpec.BooleanValue ZOMBIE_AXE_ECHOES = BUILDER
            .comment("Con la Hulkbuster, el hacha bumeran deja cuatro copias que siguen su recorrido. Cada una hace el 25 % del dano;",
                    "a la misma victima la hieren como mucho dos a la ida y dos a la vuelta.")
            .define("zombieAxeEchoes", true);
    public static final ModConfigSpec.IntValue ZOMBIE_GRAB_TICKS = BUILDER
            .comment("Ticks que tiene el jugador para soltarse del agarre (20 = 1 segundo).")
            .defineInRange("zombieGrabTicks", 70, 20, 220);
    public static final ModConfigSpec.IntValue ZOMBIE_GRAB_PRESSES = BUILDER
            .comment("Pulsaciones alternas de las teclas de movimiento para soltarse del agarre.")
            .defineInRange("zombieGrabPresses", 14, 1, 100);

    public static final ModConfigSpec.BooleanValue ZOMBIE_NO_BABIES = BUILDER
            .comment("Ningun zombie que invoque sale bebe.")
            .define("zombieNoBabies", true);
    public static final Attack FIST_SLAM = attack("fistSlam", 10.0, 50,
            "Puno izquierdo al suelo con grieta hacia el objetivo. La grieta hace el 70 % del dano.");
    public static final Attack AXE_SLAM = attack("axeSlam", 20.0, 120,
            "Hachazo al suelo con grieta en llamas. La grieta hace el 60 % del dano y quema.");
    public static final Attack CLEAVE = attack("cleave", 12.0, 60,
            "Corte horizontal a derecha e izquierda. Dano de cada corte.");
    public static final Attack SPIN = attack("spin", 8.0, 260,
            "Ultima etapa: gira ocho veces con el hacha mientras avanza hacia el objetivo. Dano de cada vuelta.");
    public static final Attack ROCK = attack("rock", 15.0, 40,
            "Arranca un escombro del suelo y lo lanza al objetivo lejano.");
    public static final Attack AXE_THROW = attack("axeThrow", 32.0, 100,
            "Hacha lanzada al enojarse: vuela como un bumeran y vuelve a su mano. De vuelta hace el 50 % del dano.");
    public static final Attack LEAP = attack("leap", 22.0, 160,
            "Salto con hachazo al caer.");
    public static final Attack COMBO = attack("combo", 18.0, 400,
            "Levanta al objetivo, le lanza el hacha y lo remata en el aire. Dano del remate;",
            "el golpe que levanta hace un tercio y el hacha la mitad.");
    public static final Attack GRAB = attack("grab", 14.0, 320,
            "Atrapa a un jugador y lo estruja; si no se suelta, lo estampa y lo remata con el hacha.",
            "Dano del hachazo; estamparlo hace el 40 % y cada apreton el 10 %.");
    public static final Attack PUNCH = attack("punch", 8.0, 0,
            "Rompe a punetazos lo que lo separa de un jugador ya descubierto. Respeta mobGriefing.",
            "Dano a quien este detras.");
    public static final Attack HORDE = attack("horde", 3.0, 900,
            "Rugido que invoca zombies de todos los tipos con armadura y arma al azar. Dano del rugido.");

    static {
        BUILDER.pop();
        BUILDER.push("skeleton");
    }

    public static final ModConfigSpec.BooleanValue SKELETON_REWORK = BUILDER
            .comment("Activa el rework del esqueleto mutante. Apagado, pelea y se ve como en el mod original.",
                    "Afecta a los que aparezcan o se carguen despues del cambio.")
            .define("skeletonRework", true);
    public static final ModConfigSpec.DoubleValue SKELETON_HEALTH = BUILDER
            .comment("Vida maxima del esqueleto mutante (original: 150).")
            .defineInRange("skeletonHealth", 180.0, 1.0, 1024.0);
    public static final ModConfigSpec.IntValue SKELETON_BLOCK_CHANCE = BUILDER
            .comment("Probabilidad (%) de desviar una flecha u otro proyectil.")
            .defineInRange("skeletonBlockChance", 25, 0, 100);
    public static final ModConfigSpec.IntValue SKELETON_SHIELD_PATIENCE = BUILDER
            .comment("Ticks que aguanta viendo el escudo en alto antes de lanzar el arpon (20 = 1 segundo).")
            .defineInRange("skeletonShieldPatience", 80, 10, 1200);
    public static final ModConfigSpec.BooleanValue SKELETON_BREAK_SHIELD = BUILDER
            .comment("El escudo robado con el arpon se rompe para siempre de un pisoton.",
                    "Apagado, el pisoton solo lo deja tirado en el suelo.")
            .define("skeletonBreakShield", true);
    public static final ModConfigSpec.IntValue SKELETON_NET_TICKS = BUILDER
            .comment("Ticks que dura la red si el jugador no se suelta antes.")
            .defineInRange("skeletonNetTicks", 100, 20, 600);
    public static final ModConfigSpec.IntValue SKELETON_NET_PRESSES = BUILDER
            .comment("Pulsaciones alternas de las teclas de movimiento para soltarse de la red.")
            .defineInRange("skeletonNetPresses", 14, 1, 100);
    public static final ModConfigSpec.DoubleValue SKELETON_ARM_HEALTH = BUILDER
            .comment("Vida del brazo arrancado.")
            .defineInRange("skeletonArmHealth", 40.0, 1.0, 1024.0);

    public static final ModConfigSpec.BooleanValue SKELETON_NET_SHOCK = BUILDER
            .comment("La red electrocuta al jugador que no se suelta a tiempo. Ignora la armadura.")
            .define("skeletonNetShock", true);
    public static final ModConfigSpec.DoubleValue SKELETON_NET_SHOCK_DAMAGE = BUILDER
            .comment("Dano de la descarga de la red (2 = un corazon).")
            .defineInRange("skeletonNetShockDamage", 10.0, 0.0, 1000.0);
    public static final ModConfigSpec.BooleanValue SKELETON_DASH = BUILDER
            .comment("Se desplaza de golpe y da saltos largos entre ataques.")
            .define("skeletonDash", true);
    public static final ModConfigSpec.IntValue SKELETON_DASH_COOLDOWN = BUILDER
            .comment("Ticks minimos entre un desplazamiento y el siguiente (20 = 1 segundo).")
            .defineInRange("skeletonDashCooldown", 40, 0, 1200);
    public static final ModConfigSpec.IntValue SKELETON_RETREAT_TICKS = BUILDER
            .comment("Ticks que tolera al jugador cerca antes de alejarse.")
            .defineInRange("skeletonRetreatTicks", 100, 0, 1200);
    public static final ModConfigSpec.IntValue SKELETON_TRAP_RANGE = BUILDER
            .comment("Distancia maxima, en bloques, a la que lanza sus trampas.")
            .defineInRange("skeletonTrapRange", 20, 4, 40);

    public static final Attack MINE = attack("mine", 14.0, 160,
            "Dos minas explosivas unidas por un cable de hasta 10 bloques. Hasta 3 pares.",
            "Solo las pone mientras no ha descubierto a un jugador. No rompen bloques.");
    public static final Attack BEAR_TRAP = attack("bearTrap", 6.0, 160,
            "Trampa para osos enterrada: dana pero no atrapa. Hasta 3.");
    public static final Attack STUN_MINE = attack("stunMine", 2.0, 160,
            "Mina de aturdimiento: oscuridad, nausea y lentitud. Hasta 3.");
    public static final Attack HEAVY_SHOT = attack("heavyShot", 9.0, 30,
            "Flecha grande con estela.");
    public static final Attack EXPLOSIVE_SHOT = attack("explosiveShot", 13.0, 140,
            "Flecha explosiva. Si falla queda clavada como mina de proximidad 20 segundos.");
    public static final Attack BARRAGE = attack("barrage", 3.0, 260,
            "Entierra los pies y dispara una rafaga. Dano de cada flecha.");
    public static final Attack GRENADE = attack("grenade", 12.0, 160,
            "Tres granadas que rebotan y explotan. No rompen bloques.");
    public static final Attack STALK = attack("stalk", 12.0, 500,
            "Se vuelve invisible, se agarra a paredes o techos y dispara hasta 3 veces. Dano de cada disparo.");
    public static final Attack HAND_STRIKE = attack("handStrike", 6.0, 16,
            "Golpe de mano. Al tercero que acierta agarra al jugador.");
    public static final Attack NET = attack("net", 4.0, 100,
            "Tras tres golpes lanza al jugador contra el piso o una pared y lo atrapa con una red.");
    public static final Attack HARPOON = attack("harpoon", 4.0, 300,
            "Arpon con cable que arranca el escudo de quien se cubre demasiado tiempo.");
    public static final Attack SCULK_SHOT = attack("sculkShot", 16.0, 200,
            "Flecha de sculk contra un jugador escondido. Atraviesa paredes y armadura.");
    public static final Attack ARM_THROW = attack("armThrow", 10.0, 900,
            "Por debajo del 60 % de vida se arranca un brazo y lo lanza. Clavado, dispara por su cuenta con la mitad del dano.");

    static {
        BUILDER.pop();
        BUILDER.push("creeper");
    }

    public static final ModConfigSpec.BooleanValue CREEPER_REWORK = BUILDER
            .comment("Activa el rework del creeper mutante. Apagado, pelea y se ve como en el mod original.",
                    "Afecta a los que aparezcan o se carguen despues del cambio.")
            .define("creeperRework", true);
    public static final ModConfigSpec.DoubleValue CREEPER_HEALTH = BUILDER
            .comment("Vida maxima del creeper mutante (original: 120).")
            .defineInRange("creeperHealth", 200.0, 1.0, 1024.0);
    public static final ModConfigSpec.DoubleValue CREEPER_PLATE_REDUCTION = BUILDER
            .comment("Dano (%) que quitan las placas de blindaje. Aparecen al 75 % de vida, cuando se revela el robot.")
            .defineInRange("creeperPlateReduction", 40.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue CREEPER_PLATE_HEALTH = BUILDER
            .comment("Dano que aguanta cada una de las 4 placas. 0: sin blindaje.")
            .defineInRange("creeperPlateHealth", 18.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue CREEPER_WEAK_POINT = BUILDER
            .comment("Dano extra (%) al golpear donde ya no hay placa.")
            .defineInRange("creeperWeakPoint", 25.0, 0.0, 300.0);
    public static final ModConfigSpec.IntValue CREEPER_BLOCKED_BLASTS = BUILDER
            .comment("Explosiones que se pueden bloquear con el escudo sin que responda con la TNT pegajosa.")
            .defineInRange("creeperBlockedBlasts", 3, 0, 100);
    public static final ModConfigSpec.BooleanValue CREEPER_DESTROY_SHIELD = BUILDER
            .comment("La TNT pegajosa destruye el escudo al que se pega.")
            .define("creeperDestroyShield", true);

    public static final ModConfigSpec.BooleanValue CLUMSY_MISSILES = BUILDER
            .comment("Antes de la etapa End, los misiles creeper del silo corrigen menos el rumbo.")
            .define("clumsyMissiles", true);
    public static final Attack SILO = attack("silo", 9.0, 350,
            "Entierra mini creepers que despegan como cohetes. Dano de cada uno. No rompen bloques.");
    public static final Attack STICKY = attack("sticky", 32.0, 200,
            "TNT pegajosa contra quien abusa del escudo. Dano si no lo suelta a tiempo. No rompe bloques.");
    public static final Attack DRILL = attack("drill", 10.0, 240,
            "Tres taladros que atraviesan paredes contra un jugador escondido. Dano de cada uno. No rompen bloques.");
    public static final Attack DRONES = attack("drones", 8.0, 600,
            "Drones que sueltan TNT y mini creepers. Dano de cada TNT. No rompen bloques.");
    public static final Attack HEADBUTT = attack("headbutt", 9.0, 30,
            "Cabezazo. Convertido en robot usa el piston con la espada y hace un 60 % mas.");
    public static final Attack CREEPER_LEAP = attack("creeperLeap", 16.0, 260,
            "Salto con explosion que rompe bloques.");
    public static final Attack CREEPER_HOP = attack("creeperHop", 0.0, 140,
            "Salto sin explosion a otro sitio alrededor del jugador. Metido en un agujero no espera la recarga. El dano no se usa.");
    public static final Attack SPHERE = attack("sphere", 2.0, 0,
            "Esfera de energia que deja el salto en modo robot: atrae y dana cada medio segundo durante 6 segundos.");
    public static final Attack ROLLING_TNT = attack("rollingTnt", 18.0, 280,
            "Bloque de TNT que rueda en linea recta y se divide en 4 (la mitad de dano cada una). Rompe bloques.");
    public static final Attack TORCHES = attack("torches", 1.0, 900,
            "Tres antorchas que lo reparan durante 8 segundos. Aqui el dano es la vida que cura cada una cada medio segundo.");
    public static final ModConfigSpec.DoubleValue ORBIT_SHIELDS = BUILDER
            .comment("Vida extra de los cuatro escudos que rodean al creeper mientras dispara las ametralladoras. Cada cuarto que pierde cae uno. 0 los quita.")
            .defineInRange("orbitShields", 100.0, 0.0, 10000.0);
    public static final Attack GUNS = attack("guns", 1.2, 600,
            "Etapa End: se planta y dispara 20 segundos con cuatro ametralladoras. Dano de cada bala.");
    public static final ModConfigSpec.IntValue GUN_WOOD_HITS = BUILDER
            .comment("Balas que aguanta un bloque de madera antes de romperse. 0: no los rompe. Respeta mobGriefing.")
            .defineInRange("gunWoodHits", 8, 0, 1000);
    public static final Attack DEATH_DRAG = attack("deathDrag", 4.0, 5,
            "Bloques que arranca y arrastra al morir. No toca los que guardan algo. La espera es entre bloque y bloque.");

    static {
        BUILDER.pop();
        BUILDER.push("enderman");
    }

    public static final ModConfigSpec.BooleanValue ENDERMAN_REWORK = BUILDER
            .comment("Activa el rework del Enderman mutante. Apagado, pelea como en el mod original.",
                    "Afecta a los que aparezcan o se carguen despues del cambio.")
            .define("endermanRework", true);
    public static final ModConfigSpec.DoubleValue ENDERMAN_HEALTH = BUILDER
            .comment("Vida maxima del Enderman mutante (original: 200).")
            .defineInRange("endermanHealth", 250.0, 1.0, 1024.0);
    public static final ModConfigSpec.BooleanValue ENDERMAN_RIFT = BUILDER
            .comment("Al aparecer de forma natural sale de un agujero negro con un ojo. Con quimico X o huevo aparece de una vez.")
            .define("endermanRift", true);
    public static final ModConfigSpec.IntValue ENDERMAN_GAZE_TICKS = BUILDER
            .comment("Ticks que hay que mirar el agujero negro para que salga provocado (20 = 1 segundo).")
            .defineInRange("endermanGazeTicks", 100, 40, 1200);
    public static final ModConfigSpec.IntValue ENDERMAN_SHIELD_TICKS = BUILDER
            .comment("Ticks que queda inutilizado un escudo al bloquear sus golpes.")
            .defineInRange("endermanShieldTicks", 100, 0, 1200);
    public static final ModConfigSpec.BooleanValue ENDERMAN_RETURN = BUILDER
            .comment("Un portal delante de el devuelve todos los proyectiles.")
            .define("endermanReturn", true);
    public static final ModConfigSpec.IntValue ENDERMAN_FLEE_TICKS = BUILDER
            .comment("Ticks huyendo, o a mas de 16 bloques, antes de castigar con la enderquinesis.")
            .defineInRange("endermanFleeTicks", 160, 20, 1200);
    public static final ModConfigSpec.IntValue ENDERMAN_HIDE_TICKS = BUILDER
            .comment("Ticks tras un muro, enterrado o en el agua antes de secuestrarte por un portal.")
            .defineInRange("endermanHideTicks", 60, 20, 1200);
    public static final ModConfigSpec.IntValue ENDERMAN_KINESIS_PRESSES = BUILDER
            .comment("Pulsaciones de las teclas de movimiento para soltarse de la enderquinesis.")
            .defineInRange("endermanKinesisPresses", 12, 1, 60);
    public static final ModConfigSpec.IntValue ENDERMAN_KINESIS_TICKS = BUILDER
            .comment("Ticks hasta que la enderquinesis suelta sola.")
            .defineInRange("endermanKinesisTicks", 80, 20, 400);
    public static final ModConfigSpec.IntValue ENDERMAN_DECOYS = BUILDER
            .comment("Enderman senuelo de cada invocacion. Mientras quede uno, el jefe es invulnerable.")
            .defineInRange("endermanDecoys", 4, 1, 8);
    public static final ModConfigSpec.IntValue ENDERMAN_DECOY_TICKS = BUILDER
            .comment("Ticks que dura un senuelo si nadie lo destruye.")
            .defineInRange("endermanDecoyTicks", 600, 40, 6000);
    public static final ModConfigSpec.BooleanValue ENDERMAN_MIRAGE = BUILDER
            .comment("De vez en cuando deja imagenes de si mismo al moverse. Solo confunden.")
            .define("endermanMirage", true);

    public static final Attack VOID_FIST = attack("voidFist", 11.0, 25,
            "Punetazo con la mano encendida como lava morada.");
    public static final Attack PORTAL_FISTS = attack("portalFists", 8.0, 200,
            "Punetazos desde portales y grietas alrededor del jugador. Dano de cada uno.");
    public static final Attack DECOYS = attack("decoys", 0.0, 1200,
            "Senuelos que lo hacen invulnerable. No hacen dano.");
    public static final Attack VOID_CHAINS = attack("voidChains", 20.0, 400,
            "Cadenas bajo el jugador, hasta 4 veces. Si una atrapa, las demas se cancelan.");
    public static final Attack KINESIS = attack("kinesis", 4.0, 300,
            "Enderquinesis: rayo que inmoviliza a quien huye. Dano del rayo.");
    public static final Attack VOID_ROAR = attack("voidRoar", 2.0, 600,
            "Rugido que invierte los controles y la camara. Dano de cada onda a menos de 10 bloques.");
    public static final Attack KIDNAP = attack("kidnap", 4.0, 200,
            "Saca por un portal a quien se esconde.");
    public static final Attack STOLEN_BLOCKS = attack("stolenBlocks", 10.0, 180,
            "Lanza grupos de bloques de otras dimensiones. Dano de cada grupo. No rompen ni colocan nada.");
    public static final Attack IMPOSTOR = attack("impostor", 1.0, 900,
            "Copia del jugador durante 20 segundos. Dano sin contar su arma.");

    static {
        BUILDER.pop();
        BUILDER.push("spiderPig");
    }

    public static final ModConfigSpec.BooleanValue PIG_REWORK = BUILDER
            .comment("Activa los cerdos arana cazadores con jinete. El que se crea con Chemical X sigue siendo normal.")
            .define("pigRework", true);
    public static final ModConfigSpec.DoubleValue PIG_HEALTH = BUILDER
            .comment("Vida que comparten cada cerdo cazador y su jinete.")
            .defineInRange("pigHealth", 100.0, 1.0, 1024.0);
    public static final ModConfigSpec.DoubleValue PIG_SPAWN_CHANCE = BUILDER
            .comment("Probabilidad (%) de que un esqueleto que aparece de noche o en una cueva sea un trio de cazadores. 0: nunca.")
            .defineInRange("pigSpawnChance", 0.4, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue PIG_CLIMB = BUILDER
            .comment("Los cerdos cazadores y los domados andan por paredes y techos.")
            .define("pigClimb", true);
    public static final ModConfigSpec.DoubleValue PIG_JUMP = BUILDER
            .comment("Bloques que sube el salto cargado al maximo del cerdo que montas. 0: el salto original.")
            .defineInRange("pigJump", 4.0, 0.0, 16.0);
    public static final ModConfigSpec.BooleanValue PIG_FEED = BUILDER
            .comment("Una chuleta cruda o un ojo de arana doma al cerdo arana sin jinete, y al domado le cura 5 corazones.",
                    "Apagado: solo como en el original, y a los cazadores no se les puede domar.")
            .define("pigFeed", true);
    public static final ModConfigSpec.BooleanValue PIG_STAY = BUILDER
            .comment("Agachado y con clic derecho, su dueno deja quieto al cerdo arana o lo suelta. Montarlo tambien lo suelta.")
            .define("pigStay", true);
    public static final ModConfigSpec.IntValue PIG_BEACON_TICKS = BUILDER
            .comment("Ticks que tarda la baliza en lanzar la bengala.")
            .defineInRange("pigBeaconTicks", 200, 20, 12000);
    public static final ModConfigSpec.DoubleValue PIG_WOUND = BUILDER
            .comment("Dano extra (%) que recibe quien tiene la Presa herida.")
            .defineInRange("pigWound", 20.0, 0.0, 300.0);
    public static final ModConfigSpec.IntValue PIG_WOUND_TICKS = BUILDER
            .comment("Duracion de la Presa herida. No se acumula y la leche la quita.")
            .defineInRange("pigWoundTicks", 120, 0, 12000);
    public static final ModConfigSpec.DoubleValue PIG_HARPOON_LIFE = BUILDER
            .comment("Vida (%) por debajo de la que el arpon puede arrancar al jinete.")
            .defineInRange("pigHarpoonLife", 15.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue PIG_HARPOON_PRESSES = BUILDER
            .comment("Clics necesarios para arrancar al jinete en 5 segundos.")
            .defineInRange("pigHarpoonPresses", 25, 1, 200);
    public static final ModConfigSpec.BooleanValue PIG_MASTER = BUILDER
            .comment("La bengala llama a un esqueleto mutante. Solo uno por pelea.")
            .define("pigMaster", true);
    public static final ModConfigSpec.DoubleValue PIG_ARMOR_DROP = BUILDER
            .comment("Probabilidad (%) de que cada jinete de la etapa End suelte al morir la armadura del cerdo arana. 0: nunca.")
            .defineInRange("pigArmorDrop", 10.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue HARPOON_DROP = BUILDER
            .comment("El esqueleto mutante suelta la ballesta con arpon al morir.")
            .define("harpoonDrop", true);
    public static final ModConfigSpec.IntValue HARPOON_COOLDOWN = BUILDER
            .comment("Ticks de recarga de la ballesta con arpon.")
            .defineInRange("harpoonCooldown", 200, 0, 72000);

    public static final Attack PIG_MARK = attack("pigMark", 5.0, 140,
            "Tirador: virote que marca al jugador. Los otros dos corren mas hacia el.");
    public static final Attack PIG_RAIN = attack("pigRain", 7.0, 260,
            "Tirador: lluvia de virotes. Dano de cada uno.");
    public static final Attack PIG_CHARGED = attack("pigCharged", 18.0, 240,
            "Tirador: disparo cargado con una linea roja de 1,5 segundos.");
    public static final Attack PIG_EXPLOSIVE = attack("pigExplosive", 12.0, 200,
            "Tirador: virote que explota a los 2 segundos. No rompe bloques.");
    public static final Attack PIG_BOUNCE = attack("pigBounce", 7.0, 100,
            "Tirador: virote que rebota hasta 3 veces.");
    public static final Attack PIG_TRAP = attack("pigTrap", 6.0, 160,
            "Trampero: cepos de hueso.");
    public static final Attack PIG_LOG = attack("pigLog", 12.0, 300,
            "Trampero: hilo que suelta un tronco con puas.");
    public static final Attack PIG_CAGE = attack("pigCage", 9.0, 140,
            "Trampero: fila de estacas de hueso.");
    public static final Attack PIG_LANCE = attack("pigLance", 15.0, 160,
            "Embestidor: carga con lanza. Contra una pared queda aturdido 3 segundos.");
    public static final Attack PIG_SWEEP = attack("pigSweep", 8.0, 90,
            "Embestidor: barrido a su alrededor.");
    public static final Attack PIG_RELAY = attack("pigRelay", 14.0, 220,
            "Embestidor: salta del cerdo y golpea desde el aire.");
    public static final Attack PIG_SPIT = attack("pigSpit", 4.0, 160,
            "Cerdo: escupitajo que deja un charco de veneno 6 segundos.");
    public static final Attack PIG_STOMP = attack("pigStomp", 11.0, 200,
            "Cerdo: salto aplastante.");
    public static final Attack PIG_AMBUSH = attack("pigAmbush", 14.0, 320,
            "Cerdo: sube al techo y se deja caer. Un proyectil lo tumba.");
    public static final Attack PIG_TUSK = attack("pigTusk", 8.0, 50,
            "Cerdo: colmillazo hacia arriba.");
    public static final Attack PIG_SILK = attack("pigSilk", 1.0, 180,
            "Cerdo: hilo que acerca al jugador. Se corta golpeando con una espada o un hacha.");
    public static final Attack PIG_HUNT = attack("pigHunt", 5.0, 800,
            "Caceria de los tres juntos. Dano de cruzar un hilo.");
    public static final Attack PIG_KICK = attack("pigKick", 16.0, 0,
            "Patada del cerdo cuando falla el arpon.");

    static {
        BUILDER.pop();
        BUILDER.push("coop");
    }

    public static final ModConfigSpec.BooleanValue TRUCE = BUILDER
            .comment("Los ataques de un mutante no afectan a otros mutantes, en ninguna etapa.",
                    "Dos excepciones: la explosion del creeper al morir y las peleas que fuerce otro mod.")
            .define("truce", true);
    public static final ModConfigSpec.BooleanValue SPARE_MOBS = BUILDER
            .comment("Los ataques de los mutantes no tocan a ningun otro mob, ni los eligen como objetivo. Excepciones: la explosion con la",
                    "que muere el creeper y los mobs con los que esten peleando (bossFeud, defenderFeud y forcedFights).")
            .define("spareMobs", true);
    public static final ModConfigSpec.BooleanValue BOSS_FEUD = BUILDER
            .comment("Si el Warden o el Wither le pega a un mutante, va a por el hasta que muera o se aleje, y despues vuelve a por el jugador.",
                    "Los mutantes nunca empiezan la pelea.")
            .define("bossFeud", true);
    public static final ModConfigSpec.BooleanValue BOSS_FEUD_HELP = BUILDER
            .comment("En esa pelea entran tambien todos los mutantes a 48 bloques, y se ayudan como contra un jugador.")
            .define("bossFeudHelp", true);
    public static final ModConfigSpec.BooleanValue DEFENDER_FEUD = BUILDER
            .comment("Lo mismo con los que defienden aldeas o jugadores: golems de hierro y de nieve (mutantes o no), lobos, zorros y todo lo que",
                    "tenga dueno. Solo responde el mutante golpeado. La lista se amplia con la etiqueta mutantrework:defenders.")
            .define("defenderFeud", true);
    public static final ModConfigSpec.BooleanValue BOUNCE_MOBS = BUILDER
            .comment("Los ataques, empujones y efectos de los demas mobs rebotan en los mutantes.")
            .define("bounceMobs", true);
    public static final ModConfigSpec.BooleanValue FORCED_FIGHTS = BUILDER
            .comment("Si otro mod (una varita de pelea, por ejemplo) enfrenta a un mutante con otro mutante o con cualquier mob, pelean y se danan.")
            .define("forcedFights", true);
    public static final ModConfigSpec.BooleanValue ENDLESS_CHASE = BUILDER
            .comment("Un mutante que ha marcado a un jugador no lo pierde por la distancia ni por el tiempo: solo lo olvida si ese jugador muere.")
            .define("endlessChase", true);
    public static final ModConfigSpec.BooleanValue COOP = BUILDER
            .comment("Los mutantes de la ultima etapa se ayudan. Apagado, ninguna ayuda funciona.")
            .define("coop", true);
    public static final Attack AXE_PASS = attack("axePass", 24.0, 500,
            "Zombie y esqueleto: el zombie le lanza su hacha como un bumeran, el esqueleto pelea con ella y la devuelve.",
            "Dano de cada paso del hacha y de cada hachazo del esqueleto.");
    public static final Attack ANCHOR = attack("anchor", 26.0, 500,
            "Zombie y esqueleto: con el jugador lejos, el esqueleto engancha al zombie con un ancla y lo lanza sobre el. Dano de la caida.");
    public static final ModConfigSpec.BooleanValue HARPOON_FETCH = BUILDER
            .comment("Si un mensajero lleva mas de 7 segundos andando, el esqueleto lo atrae con el arpon y se pone la pieza al instante.")
            .define("harpoonFetch", true);
    public static final ModConfigSpec.BooleanValue COURIERS = BUILDER
            .comment("Zombie y esqueleto: zombies que le llevan hombreras, rodilleras y flechas de netherite. Se les puede matar antes.")
            .define("couriers", true);
    public static final ModConfigSpec.BooleanValue CREEPER_COURIERS = BUILDER
            .comment("Zombie y creeper: zombies que le llevan rodilleras y casco. Cada pieza le da 50 de vida y algo de armadura.")
            .define("creeperCouriers", true);
    public static final ModConfigSpec.BooleanValue BACK_TURRET = BUILDER
            .comment("Zombie y esqueleto: el zombie recoge el brazo clavado del esqueleto y lo lleva en la espalda hasta morir.",
                    "Mientras tanto el esqueleto no recupera el brazo.")
            .define("backTurret", true);
    public static final ModConfigSpec.BooleanValue TNT_PORTALS = BUILDER
            .comment("Enderman y creeper: la TNT rodante que falla cruza un portal y vuelve a intentarlo, hasta dos veces.")
            .define("tntPortals", true);
    public static final ModConfigSpec.BooleanValue CREEPER_TELEPORT = BUILDER
            .comment("Enderman y creeper: el Enderman teletransporta de vez en cuando al creeper a la espalda del jugador.")
            .define("creeperTeleport", true);
    public static final Attack FRIEND_TORCHES = attack("friendTorches", 2.0, 300,
            "Enderman y creeper: antorchas moradas que curan al Enderman mientras es invulnerable.",
            "El dano es aqui la vida que devuelve cada antorcha cada medio segundo.");
    public static final Attack ELECTRIC_KINESIS = attack("electricKinesis", 3.0, 500,
            "Enderman y creeper: una esfera de energia electrifica la siguiente enderquinesis. Dano de cada descarga.");
    public static final ModConfigSpec.BooleanValue CLOAK_CHIP = BUILDER
            .comment("Creeper y esqueleto: un aparato mejora su camuflaje para siempre y disparar ya no lo descubre.")
            .define("cloakChip", true);
    public static final Attack THRUSTER_BOOTS = attack("thrusterBoots", 0.0, 420,
            "Creeper y esqueleto: botas propulsoras con las que el esqueleto flota a 4 bloques del suelo. El dano y la espera no se usan.");
    public static final ModConfigSpec.BooleanValue BOOTS_SOAR = BUILDER
            .comment("Con las botas, cada 15 segundos de pelea sube a 7 bloques durante 5 segundos.")
            .define("bootsSoar", true);
    public static final ModConfigSpec.BooleanValue BOOTS_DASH = BUILDER
            .comment("Con las botas, el dash y el salto llegan un 50 % mas lejos, van casi al doble de velocidad y empujan a quien este en medio o debajo.")
            .define("bootsDash", true);
    public static final Attack DASH_FIRE = attack("dashFire", 3.0, 0,
            "Con las botas, el dash del esqueleto deja una linea de fuego. Dano de cada quemadura. La espera no se usa.");
    public static final Attack CROSSBOW_DRONES = attack("crossbowDrones", 3.0, 500,
            "Creeper y esqueleto: dos ballestas voladoras que disparan cuando el esqueleto se planta. Dano de cada flecha.");
    public static final ModConfigSpec.BooleanValue CREEPER_CLOAK = BUILDER
            .comment("Creeper y esqueleto: el creeper copia el camuflaje y es invisible mientras salta para explotar.")
            .define("creeperCloak", true);
    public static final Attack HEAD_THROW = attack("headThrow", 9.0, 900,
            "Creeper y esqueleto: el creeper lanza su cabeza, que se clava en el suelo y dispara TNT. Dano de cada TNT.");
    public static final ModConfigSpec.BooleanValue ENERGY_CORE = BUILDER
            .comment("Creeper y zombie: un nucleo de energia convierte la armadura del zombie en la de un robot.")
            .define("energyCore", true);
    public static final ModConfigSpec.IntValue ENERGY_SHIELD = BUILDER
            .comment("Creeper y zombie: vida del escudo de energia que da el nucleo. 0 lo quita.")
            .defineInRange("energyShield", 75, 0, 1000);
    public static final ModConfigSpec.IntValue ENERGY_SHIELD_WAIT = BUILDER
            .comment("Ticks que tarda en volver el escudo de energia tras romperse. No cuentan mientras el zombie esta derribado.")
            .defineInRange("energyShieldWait", 1000, 20, 12000);
    public static final Attack HEAT_VISION = attack("heatVision", 14.0, 20,
            "Creeper y zombie: si el jugador se esconde tras una pared, el zombie le lanza el hacha a traves de ella hasta que salga.");
    public static final Attack BUSTER = attack("buster", 16.0, 40,
            "Creeper y zombie: canon en la mano izquierda que sustituye a las rocas y atraviesa a todas las entidades.");
    public static final ModConfigSpec.BooleanValue BUSTER_SPREAD = BUILDER
            .comment("Creeper y zombie: el canon dispara tres a la vez en abanico y solo el del medio va hacia el jugador.")
            .define("busterSpread", true);
    public static final Attack COVER = attack("cover", 0.0, 400,
            "Creeper y zombie: el creeper malherido salta detras del zombie para cubrirse. El dano no se usa.");

    static {
        BUILDER.pop();
        BUILDER.push("golem");
    }

    public static final ModConfigSpec.BooleanValue GOLEM_REWORK = BUILDER
            .comment("Activa el rework del golem de nieve mutante: armadura de hielo, inmune a la lluvia y al calor, y sin dejar nieve al andar.",
                    "Apagado, es como en el mod original. Afecta a los que aparezcan o se carguen despues del cambio.")
            .define("golemRework", true);
    public static final ModConfigSpec.IntValue GOLEM_REGEN = BUILDER
            .comment("Ticks que tarda en curarse solo un punto de vida. 0 lo quita.")
            .defineInRange("golemRegen", 60, 0, 12000);
    public static final ModConfigSpec.DoubleValue GOLEM_SNOW_HEAL = BUILDER
            .comment("Vida extra por segundo mientras le nieva encima, sin techo. 0 lo quita.")
            .defineInRange("golemSnowHeal", 2.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue GOLEM_LEVELS = BUILDER
            .comment("Sube hasta 10 niveles matando mobs o con objetos de mutantes. Cada uno da 8 de vida y 5 % de dano.")
            .define("golemLevels", true);
    public static final ModConfigSpec.IntValue GOLEM_XP = BUILDER
            .comment("Experiencia para el primer nivel. Cada nivel siguiente pide la mitad mas de esta cantidad.")
            .defineInRange("golemXp", 100, 1, 100000);
    public static final ModConfigSpec.DoubleValue GOLEM_KILL_XP = BUILDER
            .comment("Parte de la vida maxima de cada mob que mata que cuenta como experiencia. 1 es toda. No afecta a la que dan los objetos.")
            .defineInRange("golemKillXp", 0.5, 0.0, 10.0);
    public static final ModConfigSpec.BooleanValue GOLEM_GEAR = BUILDER
            .comment("Su dueno, o cualquiera si no tiene, puede darle el hacha del zombie, la armadura y ballesta del esqueleto, el huevo mecanizado o la mano de enderman.")
            .define("golemGear", true);
    public static final ModConfigSpec.BooleanValue GOLEM_FORGE = BUILDER
            .comment("Con el hacha del zombie lleva una armadura de metal helado con un horno encendido dentro.",
                    "Apagado, usa la armadura de hielo con picos.")
            .define("golemForge", true);
    public static final ModConfigSpec.BooleanValue GOLEM_ORDERS = BUILDER
            .comment("Su dueno le dice que lo siga, que deje de seguirlo o que se quede quieto, con los botones de su inventario.",
                    "Agachado con la mano vacia: quedarse quieto. Sin inventario, la mano vacia cambia entre seguir y dejar de seguir.")
            .define("golemOrders", true);
    public static final ModConfigSpec.BooleanValue GOLEM_INVENTORY = BUILDER
            .comment("Clic derecho con la mano vacia: su dueno abre un inventario con un hueco para el arma y otro para una pocion Chemical X.",
                    "Si cae con la pocion puesta, la gasta y se levanta solo.")
            .define("golemInventory", true);
    public static final ModConfigSpec.BooleanValue GOLEM_DOWNED = BUILDER
            .comment("En vez de morir queda derribado. Se levanta con un bloque de hielo y una pocion Chemical X.",
                    "Si se acaba el tiempo muere y su equipo se pierde.")
            .define("golemDowned", true);
    public static final ModConfigSpec.IntValue GOLEM_DOWN_SECONDS = BUILDER
            .comment("Segundos que aguanta derribado.")
            .defineInRange("golemDownSeconds", 60, 5, 3600);
    public static final ModConfigSpec.IntValue GOLEM_ARMOR_WEAR = BUILDER
            .comment("Desgaste que hace cada estaca de hielo en la armadura del objetivo. A quien no lleva le quita puntos de armadura un rato. 0 lo quita.")
            .defineInRange("golemArmorWear", 6, 0, 1000);
    public static final Attack GOLEM_ICE = attack("golemIce", 7.0, 24,
            "Lanza dos bloques de hielo a la vez, tres desde el nivel 6. Con el hacha, uno menos y con la mano izquierda.");
    public static final Attack GOLEM_SPIKES = attack("golemSpikes", 9.0, 70,
            "Golpea el suelo y salen pinchos de hielo delante. Desde el nivel 3, en anillo.");
    public static final Attack GOLEM_AURA = attack("golemAura", 1.0, 40,
            "Nivel 10: aura de frio que frena a los mobs cercanos. La espera es cada cuanto dana.");
    public static final Attack GOLEM_CLEAVE = attack("golemCleave", 11.0, 10,
            "Con el hacha: dos hachazos horizontales. Dano de cada uno.");
    public static final Attack GOLEM_BREATH = attack("golemBreath", 1.5, 240,
            "Con el hacha: aliento que frena cada vez mas hasta congelar. Dano de cada soplo.");
    public static final Attack GOLEM_STAKES = attack("golemStakes", 5.0, 20,
            "Con el equipo del esqueleto: tres estacas de hielo seguidas que gastan la armadura. Dano de cada una.");
    public static final Attack GOLEM_RAIN = attack("golemRain", 3.5, 200,
            "Con el equipo del esqueleto: lluvia de estacas sobre el objetivo. Dano de cada una.");
    public static final Attack GOLEM_NET = attack("golemNet", 1.0, 260,
            "Con el equipo del esqueleto: red de hielo que atrapa hasta cuatro mobs. Dano por segundo.");
    public static final Attack GOLEM_ROCKETS = attack("golemRockets", 8.0, 60,
            "Con el huevo mecanizado: se planta y dispara cuatro calabazas cohete que persiguen. Dano de cada una. No rompen bloques.");
    public static final Attack GOLEM_MINI = attack("golemMini", 5.0, 460,
            "Con el huevo mecanizado: planta un mini golem que dispara cohetes durante 20 segundos. Dano de cada uno.");
    public static final Attack GOLEM_KINESIS = attack("golemKinesis", 5.0, 260,
            "Con la mano de enderman: levanta hasta tres mobs y los estampa contra el suelo. Dano por segundo.");
    public static final Attack GOLEM_CHAINS = attack("golemChains", 4.0, 220,
            "Con la mano de enderman: cadenas de hielo que salen del suelo y sujetan hasta cinco mobs. Dano por segundo.");
    public static final ModConfigSpec.BooleanValue ZOMBIE_AXE_DROP = BUILDER
            .comment("El zombie mutante suelta su hacha desde la etapa Nether.")
            .define("zombieAxeDrop", true);
    public static final ModConfigSpec.BooleanValue MECHANIZED_EGG_DROP = BUILDER
            .comment("El creeper mutante suelta el huevo mecanizado desde la etapa Nether.")
            .define("mechanizedEggDrop", true);
    public static final ModConfigSpec.BooleanValue ENDERSOUL_HAND_DROP = BUILDER
            .comment("El Enderman mutante suelta su mano desde la etapa Nether.")
            .define("endersoulHandDrop", true);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ReworkConfig() {
    }

    private static Attack attack(String name, double damage, int cooldown, String... comment) {
        BUILDER.comment(comment).push(name);
        Attack attack = new Attack(
                BUILDER.comment("Usa este ataque.").define("enabled", true),
                BUILDER.comment("Dano en dificultad Normal, antes de la armadura (2 = un corazon).")
                        .defineInRange("damage", damage, 0.0, 1000.0),
                BUILDER.comment("Ticks hasta poder repetirlo (20 = 1 segundo).")
                        .defineInRange("cooldown", cooldown, 0, 72000));
        BUILDER.pop();
        return attack;
    }

    /** Ajustes comunes de un ataque. */
    public record Attack(ModConfigSpec.BooleanValue enabled, ModConfigSpec.DoubleValue damage,
                         ModConfigSpec.IntValue cooldown) {
        public float damage(double share) {
            return (float) (this.damage.get() * share);
        }
    }
}
