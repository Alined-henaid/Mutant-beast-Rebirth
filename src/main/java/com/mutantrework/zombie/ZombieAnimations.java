package com.mutantrework.zombie;

import fuzs.mutantmonsters.world.entity.EntityAnimation;
import org.apache.commons.lang3.ArrayUtils;

/** Animaciones anadidas al zombie mutante. Las poses estan en client.zombie.ZombiePoses. */
public final class ZombieAnimations {
    // EntityAnimation es un record: dos con la misma duracion serian iguales y el indice enviado seria otro.
    // Cada duracion debe ser unica, tambien frente a las del original (25, 15 y 120).
    public static final EntityAnimation FIST_SLAM = new EntityAnimation(34);
    public static final EntityAnimation AXE_SLAM = new EntityAnimation(54);
    public static final EntityAnimation CLEAVE = new EntityAnimation(42);
    public static final EntityAnimation ROCK = new EntityAnimation(44);
    public static final EntityAnimation AXE_THROW = new EntityAnimation(62);
    public static final EntityAnimation LEAP = new EntityAnimation(100);
    public static final EntityAnimation LAND = new EntityAnimation(31);
    public static final EntityAnimation GRAB = new EntityAnimation(30);
    public static final EntityAnimation GRAB_THROW = new EntityAnimation(20);
    public static final EntityAnimation GRAB_AIR = new EntityAnimation(60);
    public static final EntityAnimation GRAB_STRIKE = new EntityAnimation(61);
    public static final EntityAnimation GRAB_LAND = new EntityAnimation(21);
    public static final EntityAnimation PUNCH = new EntityAnimation(18);
    /** Hachazo desde la segunda etapa: un 15 % mas rapido. */
    public static final EntityAnimation AXE_SLAM_FAST = new EntityAnimation(47);
    public static final EntityAnimation SNATCH = new EntityAnimation(28);
    /** Dura lo que diga la configuracion, hasta 220. */
    public static final EntityAnimation HOLD = new EntityAnimation(240);
    public static final EntityAnimation SMASH = new EntityAnimation(64);
    public static final EntityAnimation STAGGER = new EntityAnimation(26);
    /** Ocho vueltas con el hacha. */
    public static final EntityAnimation SPIN = new EntityAnimation(90);

    /** El canon sale del antebrazo izquierdo, carga y dispara. */
    public static final EntityAnimation BUSTER = new EntityAnimation(45);

    private static EntityAnimation[] all;
    private static int originals;

    private ZombieAnimations() {
    }

    /** Las del original seguidas de las nuevas. El servidor manda el indice: no cambiar el orden. */
    public static EntityAnimation[] extend(EntityAnimation[] original) {
        if (all == null) {
            originals = original.length;
            all = ArrayUtils.addAll(original, FIST_SLAM, AXE_SLAM, CLEAVE, ROCK, AXE_THROW, LEAP, LAND, GRAB,
                    GRAB_THROW, GRAB_AIR, GRAB_STRIKE, GRAB_LAND, PUNCH,
                    AXE_SLAM_FAST, SNATCH, HOLD, SMASH, STAGGER, SPIN, BUSTER);
        }
        return all;
    }

    public static boolean isNew(EntityAnimation animation) {
        return all != null && ArrayUtils.indexOf(all, animation) >= originals;
    }
}
