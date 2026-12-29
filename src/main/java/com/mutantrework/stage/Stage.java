package com.mutantrework.stage;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Etapa de un mutante. La del mundo sube para todos cuando alguien entra al Nether o al End. */
public enum Stage {
    START, NETHER, END;

    public static Stage byId(int id) {
        return values()[Mth.clamp(id, 0, 2)];
    }

    /** Sirve en ambos lados. Lo que no es un mutante cuenta como NETHER. */
    public static Stage of(Entity entity) {
        return entity instanceof Staged staged ? byId(staged.mutantrework$traits() & 3) : NETHER;
    }

    public static boolean isStart(Entity entity) {
        return of(entity) == START;
    }

    public static boolean isEnd(Entity entity) {
        return of(entity) == END;
    }
}
