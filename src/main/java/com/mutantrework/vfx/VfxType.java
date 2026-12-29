package com.mutantrework.vfx;

/** Tipos de efecto que el servidor puede pedir. Cada uno es un solo paquete; el cliente genera el resto. */
public enum VfxType {
    /** Circulo en el suelo que se llena durante {@code duration}. */
    WARNING,
    /** Franja delante de una entidad: la sigue hasta que fija la direccion y luego queda quieta. */
    WARNING_LANE,
    /** Anillo, grieta, polvo y temblor. Con direccion, ademas un frente que avanza por el suelo. */
    SHOCKWAVE,
    CRACK,
    /** Explosion completa; bajo el agua cambia fuego por burbujas. */
    BLAST,
    /** Luz que se concentra en una entidad que va a estallar. */
    IMPLOSION,
    SMOKE_BURST,
    /** Estela que sigue a una entidad. */
    TRAIL,
    SHAKE,
    /** Grieta en llamas que avanza {@code size} bloques hacia {@code dir} y arde durante {@code duration}. */
    FIRE_CRACK,
    /** Arco de un corte horizontal hacia {@code dir}. Con tamano negativo va de izquierda a derecha. */
    SLASH,
    /** Estallido de chispas de metal al rojo. */
    FORGE,
    /** Rugido: anillos que se abren y temblor. */
    ROAR,
    /** Fogonazo de un disparo hacia {@code dir}. */
    MUZZLE,
    /** Humo oscuro y chispas al aparecer o desaparecer. */
    CLOAK,
    /** Destello y anillos de la mina de aturdimiento. */
    STUN,
    /** Anillos que recorren {@code dir} entera, como el rugido sonico del warden. */
    SONIC,
    /** Bloques levantados alrededor de unos pies que se entierran. */
    BURROW,
    /** Estela de cuerpo entero y polvo durante el salto de una entidad. */
    DASH,
    /** Rayos que recorren una entidad. Desde tamano 1 es una descarga, con destello y anillo. */
    ELECTRIC,
    // --- Creeper mutante ---
    /** Circulo de peligro que se cierra del borde al centro. */
    MARK,
    /** Igual, con lineas de circuito y una luz en medio. */
    CIRCUIT,
    /** Mira que se cierra mientras cae una bomba. */
    CROSSHAIR,
    /** Franja con flechas en movimiento a lo largo de {@code dir} entera. {@code size}: media anchura. */
    LINE,
    /** Esfera que crece y se apaga. */
    SHELL,
    /** Onda hexagonal donde una placa para un golpe. */
    PLATE_HIT,
    /** Pieza de modelo que sale volando. {@code size}: cual, ver client.vfx.PartEffect. */
    PART,
    /** Anillo al rojo donde un taladro entra o sale de un bloque. */
    PIERCE,
    /** Chispas azules y humo negro de un aparato que se apaga. */
    FIZZLE,
    /** Linea que se ve a traves de las paredes, de una entidad hasta {@code dir}. */
    SIGHT_LINE,
    /** Marca cuadrada en el suelo. */
    SCORCH,
    /** Salpicadura de slime. */
    SPLAT,
    /** Explosion en cono hacia {@code dir}. */
    CONE,
    /** Trampilla que se abre con fuego y anillo de humo. */
    LAUNCH,
    /** Rayo suelto de {@code pos} a {@code pos + dir}. */
    ARC,
    /** La esfera de energia se rompe como cristal. */
    SHATTER,
    /** Destello en cruz de un golpe de metal. */
    CLASH,
    /** Explosion final del creeper mutante. */
    NOVA,
    // --- Enderman mutante ---
    /** Ovalo con estrellas que mira hacia {@code dir}. */
    PORTAL,
    /** Disco que devuelve un proyectil. Los golpes cercanos comparten el mismo. */
    RETURN_PORTAL,
    /** Salpicadura de lava morada. */
    LAVA_SPLASH,
    /** Fisuras negras con luz morada sobre la superficie de normal {@code dir}. */
    VOID_CRACK,
    /** Cuadros de pixeles que saltan. {@code duration}: cuantos. */
    PIXELS,
    /** Corte vertical de un teletransporte. */
    CUT,
    /** Grietas moradas en el escudo de una entidad mientras no puede usarlo. */
    SHIELD_CRACK,
    /** Onda plana que mira hacia {@code dir}. */
    RIPPLE,
    /** Carga de la enderquinesis. {@code dir.x}: a quien apunta. */
    KINESIS_CHARGE,
    /** Rayo con dos espirales a lo largo de {@code dir} entera. */
    KINESIS_BEAM,
    /** Anillos que se rompen hacia fuera. */
    KINESIS_FREE,
    /** Malla que se abre desde la boca. */
    ROAR_WAVE,
    /** Tunel de estrellas en la pantalla de una entidad. */
    TUNNEL,
    /** El agujero negro se cierra. */
    RIFT_CLOSE,
    /** Pulso de fuerza alrededor de quien muere. */
    FORCE,
    /** La replica de cristal se hace pedazos. */
    CRYSTAL,
    // --- Cerdo arana cazador ---
    /** Tres garras naranjas y gotas sobre la presa herida. */
    CLAWS,
    /** Mira de caza que gira sobre una entidad. */
    HUNT_MARK,
    /** Hilos de seda de una entidad a la de id {@code dir.x}. Con {@code dir.y} 1 es la senal de luz entre jinetes. */
    THREADS,
    /** Los hilos de la caceria se queman desde una entidad. */
    THREADS_BURN,
    /** Un hilo de largo {@code dir} se corta y se enrolla. */
    SILK_CUT,
    /** Cinta trenzada de una entidad a la de id {@code dir.x}, mientras dure el tiron. */
    SILK,
    /** Estaca de hueso que sale del suelo. */
    SPIKE,
    /** Cinta circular y anillo de polvo. */
    SWEEP,
    /** Corte hacia arriba en forma de gancho. */
    HOOK,
    /** Piedritas que caen del techo y un hilo hasta {@code dir}. */
    PEBBLES,
    /** Estrellas que giran sobre una entidad. */
    DIZZY,
    /** Correas y silla hechas pedazos hacia {@code dir}. */
    SADDLE_BREAK,
    /** Tierra removida donde algo se enterro. */
    MOUND,
    /** Curacion que sube en espiral por una entidad. */
    SPIRAL,
    /** Corazones de malla. */
    HEARTS,
    /** Luz sobre un objeto valioso hasta que lo recogen. */
    LOOT_BEAM,
    /** Charco con burbujas. */
    VENOM,
    /** Chispas de un rebote y linea corta con la direccion siguiente. */
    BOUNCE,
    /** Chispas hacia {@code dir}. */
    SPARKS,
    /** Astillas. */
    CHIPS,
    /** Destello en estrella y sacudida larga de una coz. */
    KICK,
    /** La bengala estalla. */
    FLARE_BURST,
    /** Humo que rodea una mano invisible. {@code dir}: hacia el hombro. */
    FLARE_GRIP,
    /** El haz de una baliza se corta de arriba abajo. */
    BEACON_CUT,
    /** Rugido del esqueleto mutante. {@code dir}: de la boca a los pies. */
    HOWL,
    // --- Golem de nieve mutante ---
    /** Pinchos de hielo hasta {@code size} bloques: en abanico hacia {@code dir}, o en anillo si es nula. */
    ICE_SPIKES,
    /** Aliento helado de {@code size} bloques de largo. */
    FROST_BREATH,
    /** Trozos de hielo y escarcha. */
    ICE_SHATTER
}
