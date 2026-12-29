package com.mutantrework.golem;

import net.minecraft.util.Mth;

/** Lo que lleva puesto el golem de nieve. {@code color}: tono de su armadura de hielo. */
public enum GolemGear {
    NONE(6, 0xCDEBFF), AXE(14, 0x35589C), SKELETON(10, 0x9FE6FF), CREEPER(6, 0xFFD9B0), ENDER(6, 0xB9A0FF);

    public final int armor;
    public final int color;

    GolemGear(int armor, int color) {
        this.armor = armor;
        this.color = color;
    }

    public static GolemGear byId(int id) {
        return values()[Mth.clamp(id, 0, values().length - 1)];
    }
}
