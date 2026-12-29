package com.mutantrework.skeleton;

import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Boon;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.Set;

/**
 * Botas propulsoras: flota a cuatro bloques del suelo y a ratos sube a siete. Su posicion sigue en el suelo, porque en el aire
 * no sabria buscar camino ni subir escalones; lo que sube es el modelo, los ojos, lo que dispara y la caja en la que se le
 * da. Solo durante su propio tick la caja vuelve abajo, para que choque y ande como siempre: ver MutantSkeletonMixin.
 */
public final class Hover {
    /** A ras de suelo: para los ataques que tocan al jugador. */
    public static final float LOW = 0.85F;
    public static final float HEIGHT = 4.0F;
    public static final float HIGH = 7.0F;
    /** Bloques por tick. Baja deprisa para llegar a tiempo al golpe. */
    public static final float RISE = 0.12F;
    public static final float SINK = 0.4F;
    private static final float SWAY = 0.17F;
    /** Alturas que prueba si no cabe donde quiere. */
    private static final float[] STEPS = {HIGH, 5.5F, HEIGHT, 2.4F, LOW, 0.25F};
    /** Aire libre que deja sobre la cabeza, y ticks por delante que mira. */
    private static final double HEADROOM = 0.25;
    private static final double AHEAD = 8.0;

    private static final Set<EntityAnimation> GROUNDED = Set.of(SkeletonAnimations.BARRAGE, SkeletonAnimations.BARRAGE_FAST,
            SkeletonAnimations.STOMP, SkeletonAnimations.REATTACH);
    private static final Set<EntityAnimation> MELEE = Set.of(SkeletonAnimations.STRIKE, SkeletonAnimations.NET, SkeletonAnimations.AXE_CHOP);

    private Hover() {
    }

    public static boolean hasBoots(MutantSkeleton mob) {
        return Boon.BOOTS.in(mob) && ReworkConfig.THRUSTER_BOOTS.enabled().get();
    }

    /** Si ahora flota. Plantado para la rafaga, agarrado a una pared o en el agua, no. */
    public static boolean isOn(MutantSkeleton mob) {
        if (!hasBoots(mob) || !mob.isAlive() || mob.isInWater() || mob.isPassenger()) return false;
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(mob);
        return skeleton.mutantrework$flag(ReworkedSkeleton.REWORKED) && !skeleton.mutantrework$flag(ReworkedSkeleton.ON_WALL)
                && !skeleton.mutantrework$flag(ReworkedSkeleton.ON_CEILING) && !GROUNDED.contains(mob.getAnimation());
    }

    static boolean isMelee(MutantSkeleton mob) {
        return MELEE.contains(mob.getAnimation());
    }

    /** Cuanto esta elevado ahora, en ambos lados. 0 si no es un esqueleto con botas. */
    public static double lift(Entity entity) {
        return entity instanceof MutantSkeleton mob ? ReworkedSkeleton.of(mob).mutantrework$lift(1.0F) : 0.0;
    }

    /** Lo mas alto que cabe sin pasar de {@code want}, mirando tambien hacia donde va. {@code ground}: su caja en el suelo. */
    public static float fit(MutantSkeleton mob, AABB ground, float want) {
        AABB above = new AABB(ground.minX, ground.maxY, ground.minZ, ground.maxX, ground.maxY + HEADROOM, ground.maxZ).deflate(0.1, 0.0, 0.1)
                .expandTowards(mob.getDeltaMovement().multiply(AHEAD, 0.0, AHEAD));
        for (float step : STEPS) {
            if (step <= want && mob.level().noCollision(mob, above.expandTowards(0.0, step, 0.0))) return step;
        }
        return 0.0F;
    }

    /** Vaiven suave, en bloques. */
    public static float sway(float age) {
        return Mth.sin(age * 0.1F) * SWAY;
    }
}
