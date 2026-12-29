package com.mutantrework.pig;

/** Lo que estan haciendo el cerdo y su jinete. Se sincroniza por su posicion. */
public enum PigAction {
    NONE(0),
    // Tirador
    MARK(24), RAIN(50), CHARGED(44), EXPLOSIVE(28), BOUNCE(26),
    // Trampero
    TRAP(24), LOG(34), CAGE(30),
    // Embestidor
    LANCE(60), SWEEP(26), RELAY(50),
    // Cerdo
    SPIT(24), STOMP(50), AMBUSH(130), TUSK(22), SILK(40),
    // Los tres juntos
    HUNT(160),
    STUNNED(60), KICK(24);

    private static final PigAction[] ALL = values();

    public final int duration;

    PigAction(int duration) {
        this.duration = duration;
    }

    public static PigAction byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
