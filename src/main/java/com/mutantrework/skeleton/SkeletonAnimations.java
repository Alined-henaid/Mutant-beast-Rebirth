package com.mutantrework.skeleton;

import fuzs.mutantmonsters.world.entity.EntityAnimation;
import org.apache.commons.lang3.ArrayUtils;

/** Animaciones anadidas al esqueleto mutante. Las poses estan en client.skeleton.SkeletonPoses. */
public final class SkeletonAnimations {
    // Cada duracion debe ser unica, tambien frente a las del original (14, 20, 32 y 30): ver ZombieAnimations
    public static final EntityAnimation DETECT = new EntityAnimation(40);
    public static final EntityAnimation PLACE = new EntityAnimation(24);
    public static final EntityAnimation SHOT = new EntityAnimation(34);
    public static final EntityAnimation EXPLOSIVE = new EntityAnimation(36);
    public static final EntityAnimation BARRAGE = new EntityAnimation(92);
    public static final EntityAnimation GRENADE = new EntityAnimation(44);
    public static final EntityAnimation STRIKE = new EntityAnimation(22);
    public static final EntityAnimation NET = new EntityAnimation(46);
    public static final EntityAnimation HARPOON = new EntityAnimation(70);
    public static final EntityAnimation STOMP = new EntityAnimation(28);
    public static final EntityAnimation SCULK = new EntityAnimation(66);
    public static final EntityAnimation VANISH = new EntityAnimation(26);
    public static final EntityAnimation HOP = new EntityAnimation(302);
    public static final EntityAnimation CLING = new EntityAnimation(301);
    public static final EntityAnimation CLING_SHOT = new EntityAnimation(35);
    public static final EntityAnimation DROP = new EntityAnimation(21);
    public static final EntityAnimation ARM_RIP = new EntityAnimation(45);
    public static final EntityAnimation REATTACH = new EntityAnimation(42);

    public static final EntityAnimation DASH = new EntityAnimation(19);
    public static final EntityAnimation LEAP = new EntityAnimation(33);

    public static final EntityAnimation CATCH = new EntityAnimation(48);
    public static final EntityAnimation HOWL = new EntityAnimation(43);

    /** Ultima etapa: los mismos disparos, acelerados. */
    public static final EntityAnimation SHOT_FAST = new EntityAnimation(25);
    public static final EntityAnimation EXPLOSIVE_FAST = new EntityAnimation(27);
    public static final EntityAnimation BARRAGE_FAST = new EntityAnimation(68);

    /** Con un zombie mutante: sus golpes con el hacha prestada y el ancla. */
    public static final EntityAnimation AXE_CHOP = new EntityAnimation(38);
    public static final EntityAnimation AXE_TOSS = new EntityAnimation(39);
    public static final EntityAnimation ANCHOR = new EntityAnimation(41);

    // Momentos que comparten el ataque (servidor) y el dibujo (cliente)
    /** Tick de VANISH en que el camuflaje empieza a cubrirlo, y ticks que tarda. */
    public static final int CAMO_START = 9;
    public static final int CAMO_TICKS = 14;
    /** Lo mismo entre disparos del acecho, sin arrodillarse. */
    public static final int CAMO_QUICK_TICKS = 7;
    public static final int REVEAL_TICKS = 11;
    /** Tick en que el ojo se enciende solo en el aire, antes de reaparecer. */
    public static final int EYE_IN_CLING = 26;
    public static final int EYE_IN_REATTACH = 10;

    private static EntityAnimation[] all;
    private static int originals;

    private SkeletonAnimations() {
    }

    /** Las del original seguidas de las nuevas. El servidor manda el indice: no cambiar el orden. */
    public static EntityAnimation[] extend(EntityAnimation[] original) {
        if (all == null) {
            originals = original.length;
            all = ArrayUtils.addAll(original, DETECT, PLACE, SHOT, EXPLOSIVE, BARRAGE, GRENADE, STRIKE, NET, HARPOON,
                    STOMP, SCULK, VANISH, HOP, CLING, CLING_SHOT, DROP, ARM_RIP, REATTACH, DASH, LEAP, CATCH, HOWL,
                    SHOT_FAST, EXPLOSIVE_FAST, BARRAGE_FAST, AXE_CHOP, AXE_TOSS, ANCHOR);
        }
        return all;
    }

    public static boolean isNew(EntityAnimation animation) {
        return all != null && ArrayUtils.indexOf(all, animation) >= originals;
    }
}
