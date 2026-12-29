package com.mutantrework.enderman;

/** Lo que esta haciendo. Se sincroniza por su posicion; las poses estan en client.enderman.EndermanPoses. */
public enum EndermanAction {
    NONE(0),
    /** Sale del agujero negro. */
    EMERGE(40),
    FIST(26),
    PORTALS(84),
    DECOYS(30),
    CHAINS(194),
    KINESIS(134),
    ROAR(123),
    KIDNAP(56),
    BLOCKS(60),
    IMPOSTOR(36);

    // Momentos que comparten el ataque (servidor) y la pose (cliente)
    public static final int FIST_HIT = 14;
    /** Primera cadena y ticks entre una y otra. */
    public static final int CHAINS_START = 8;
    public static final int CHAINS_EVERY = 44;
    public static final int KINESIS_FIRE = 32;
    /** Rugido: coge aire, corte, grito y cierre. */
    public static final int ROAR_CUT = 20;
    public static final int ROAR_SCREAM = 23;
    public static final int ROAR_END = 103;
    public static final int ROAR_WAVE = 26;
    public static final double ROAR_REACH = 20.0;
    public static final int KIDNAP_GRAB = 24;
    public static final int BLOCKS_FIRST = 18;
    public static final int BLOCKS_EVERY = 12;

    private static final EndermanAction[] ALL = values();

    public final int duration;

    EndermanAction(int duration) {
        this.duration = duration;
    }

    public static EndermanAction byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
