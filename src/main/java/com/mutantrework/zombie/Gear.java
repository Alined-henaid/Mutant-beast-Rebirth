package com.mutantrework.zombie;

import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.coop.Boon;
import com.mutantrework.stage.Stage;

/** Piezas que lleva el zombie mutante. La proteccion suma lo mismo que una armadura de hierro o, al principio, de cuero con casco de hierro. */
public enum Gear {
    HELMET(2, 2, 3, 0.92F),
    CHEST(3, 6, 8, 0.7F),
    LEGS(2, 5, 6, 0.35F),
    BOOTS(1, 2, 3, 0.08F),
    AXE(0, 0, 0, 0.55F);

    public static final int ALL = (1 << values().length) - 1;

    /** Por etapa: cuero, hierro y netherite. */
    private final int[] armor;
    /** Altura de la pieza en el cuerpo, de 0 (pies) a 1. */
    public final float height;

    Gear(int start, int nether, int end, float height) {
        this.armor = new int[]{start, nether, end};
        this.height = height;
    }

    /** Aspecto de la armadura con el nucleo de energia; los demas son el numero de su etapa. */
    public static final int ROBOT = 3;

    public static int look(MutantZombie mob) {
        return Boon.CORE.in(mob) ? ROBOT : Stage.of(mob).ordinal();
    }

    public int mask() {
        return 1 << this.ordinal();
    }

    public boolean in(int worn) {
        return (worn & this.mask()) != 0;
    }

    public static int armor(int worn, Stage stage) {
        int total = 0;
        for (Gear gear : values()) if (gear.in(worn)) total += gear.armor[stage.ordinal()];
        return total;
    }
}
