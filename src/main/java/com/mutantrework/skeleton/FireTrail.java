package com.mutantrework.skeleton;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Linea de fuego que dejan las botas al hacer un dash. Es solo un efecto con dano: no pone fuego ni quema bloques. */
final class FireTrail {
    private static final int TICKS = 80;
    private static final double WIDTH = 0.9;

    private final MutantSkeleton mob;
    private final Vec3[] points;
    private int length;
    private int age;

    private FireTrail(MutantSkeleton mob, Vec3 start, Vec3 dir, int blocks) {
        this.mob = mob;
        this.points = new Vec3[blocks + 1];
        this.points[0] = start;
        // Sube un bloque y baja hasta tres, como la grieta que se dibuja
        while (this.length < blocks) {
            Vec3 last = this.points[this.length];
            Vec3 next = last.add(dir);
            double y = ZombieCombat.ground(mob.level(), next.x, last.y, next.z, 2, 3);
            if (Double.isNaN(y) || y - last.y > 1.1) break;
            this.points[++this.length] = new Vec3(next.x, y, next.z);
        }
    }

    /** @return nulo si el recorrido es demasiado corto */
    @org.jetbrains.annotations.Nullable
    static FireTrail start(ServerLevel level, MutantSkeleton mob, Vec3 goal) {
        Vec3 from = mob.position();
        Vec3 way = goal.subtract(from).multiply(1.0, 0.0, 1.0);
        double distance = way.length();
        if (distance < 1.5) return null;
        Vec3 dir = way.scale(1.0 / distance);
        double y = ZombieCombat.ground(level, from.x, from.y, from.z, 1, 3);
        FireTrail trail = new FireTrail(mob, new Vec3(from.x, Double.isNaN(y) ? from.y : y, from.z), dir, Mth.ceil(distance));
        if (trail.length == 0) return null;
        Vfx.send(level, VfxType.FIRE_CRACK, trail.points[0], dir.scale(trail.length), 1.1F, Vfx.LAVA, TICKS, null);
        return trail;
    }

    /** @return false cuando ya se apago */
    boolean tick(ServerLevel level) {
        this.age++;
        if (this.age % 5 != 0) return this.age < TICKS;
        int reached = Math.min(this.age, this.length);
        AABB area = new AABB(this.points[0], this.points[reached]).inflate(WIDTH + 1.0, 4.0, WIDTH + 1.0);
        Set<Integer> burnt = new HashSet<>();
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, area, other -> SkeletonCombat.canHarm(this.mob, other))) {
            if (living.fireImmune() || living.invulnerableTime > 10) continue;
            AABB box = living.getBoundingBox();
            for (int i = 0; i <= reached; i++) {
                Vec3 point = this.points[i];
                if (box.minY > point.y + 0.7 || box.maxY < point.y || !box.inflate(WIDTH, 1.0, WIDTH).contains(point)) continue;
                if (burnt.add(living.getId())) {
                    living.igniteForSeconds(3.0F);
                    living.hurt(this.mob.damageSources().inFire(), ReworkConfig.DASH_FIRE.damage(1.0));
                }
                break;
            }
        }
        return this.age < TICKS;
    }
}
