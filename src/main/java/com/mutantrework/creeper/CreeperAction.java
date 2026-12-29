package com.mutantrework.creeper;

/** Lo que esta haciendo. Se sincroniza por su posicion; las poses estan en client.creeper.CreeperPoses. */
public enum CreeperAction {
    NONE(0),
    SILO(44),
    STICKY(30),
    DRILL(66),
    DRONES(44),
    /** Cabezazo sin espada, mientras parece un creeper militar. */
    HEADBUTT(20),
    /** Cabezazo con el piston y la espada. */
    PISTON(28),
    DIZZY(28),
    CROUCH(18),
    AIRBORNE(100),
    LAND(16),
    ROLL(46),
    TORCHES(30),
    /** 75 % de vida: se rasga la piel. */
    REVEAL(46),
    /** 40 % de vida: pierde lo que le queda. */
    OVERLOAD(46),
    /** Cuatro ametralladoras, en las patas delanteras y en los hombros: 20 segundos. */
    GUNS(444),
    /** Se arranca la cabeza y la lanza. */
    HEAD_OFF(40);

    // Momentos que comparten el ataque (servidor) y la pose (cliente)
    public static final int HEADBUTT_HIT = 9;
    public static final int PISTON_HIT = 12;
    public static final int ROLL_RELEASE = 28;
    public static final int HEAD_RELEASE = 24;
    public static final int GUNS_FIRE = 24;
    public static final int GUNS_END = GUNS_FIRE + 400;
    /** Tick en que la piel empieza a quemarse, y ticks que tarda. */
    public static final int TEAR_START = 10;
    public static final int TEAR_TICKS = 28;

    private static final CreeperAction[] ALL = values();

    public final int duration;

    CreeperAction(int duration) {
        this.duration = duration;
    }

    public static CreeperAction byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
