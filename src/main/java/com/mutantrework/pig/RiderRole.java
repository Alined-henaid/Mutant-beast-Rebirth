package com.mutantrework.pig;

/** Oficio del jinete. Se sincroniza por su posicion. */
public enum RiderRole {
    /** Cerdo sin jinete cazador. */
    NONE,
    SHOOTER,
    TRAPPER,
    LANCER;

    private static final RiderRole[] ALL = values();

    public static RiderRole byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
