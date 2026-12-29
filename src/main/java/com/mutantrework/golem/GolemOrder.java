package com.mutantrework.golem;

/** Orden del dueno: seguirle, quedarse por la zona o no moverse del sitio. */
public enum GolemOrder {
    FOLLOW, WANDER, STAY;

    public static GolemOrder byId(int id) {
        return values()[id >= 0 && id < 3 ? id : 0];
    }
}
