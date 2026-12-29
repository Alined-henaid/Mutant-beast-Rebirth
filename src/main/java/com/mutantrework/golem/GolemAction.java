package com.mutantrework.golem;

import net.minecraft.util.Mth;

/** Ataques del golem de nieve y sus ticks. Las poses estan en client.golem.GolemPoses y usan los mismos tiempos. */
public enum GolemAction {
    NONE(0), THROW(20), THROW_LEFT(20), SPIKES(24), CLEAVE(26), BREATH(56), VOLLEY(24), RAIN(52), NET(18),
    PLANT(46), MINI(18), KINESIS(22), CHAINS(22);

    public final int ticks;

    GolemAction(int ticks) {
        this.ticks = ticks;
    }

    public static GolemAction byId(int id) {
        return values()[Mth.clamp(id, 0, values().length - 1)];
    }
}
