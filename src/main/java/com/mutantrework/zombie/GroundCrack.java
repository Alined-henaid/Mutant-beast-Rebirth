package com.mutantrework.zombie;

import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Grieta que avanza un bloque por tick y golpea una vez a cada entidad. Si arde, sigue quemando un rato. */
public final class GroundCrack {
    public static final int BURN_TICKS = 80;
    private static final double WIDTH = 1.4;
    private static final float BURN_DAMAGE = 3.0F;

    private final MutantZombie mob;
    private final Vec3 dir;
    private final int length;
    private final float damage;
    private final boolean fire;
    /** Altura del suelo en cada bloque recorrido. */
    private final Vec3[] points;
    private final Set<Integer> struck;
    private int reached;
    private int age;
    private boolean stopped;

    /** @param struck a quienes ya alcanzo el golpe que la abre: quien lo bloqueo no recibe otro en el mismo instante */
    public GroundCrack(MutantZombie mob, Vec3 start, Vec3 dir, int length, float damage, boolean fire, Set<Integer> struck) {
        this.mob = mob;
        this.dir = dir;
        this.length = length;
        this.damage = damage;
        this.fire = fire;
        this.struck = struck;
        this.points = new Vec3[length + 1];
        this.points[0] = start;
    }

    /** @return false cuando ya no hace nada */
    boolean tick() {
        this.age++;
        if (!this.stopped) this.advance();
        if (!this.fire) return !this.stopped;
        if (this.age % 10 == 0) this.burn();
        return this.age < BURN_TICKS;
    }

    private void advance() {
        if (this.reached >= this.length) {
            this.stopped = true;
            return;
        }
        Vec3 last = this.points[this.reached];
        Vec3 next = last.add(this.dir);
        // Sube un bloque y baja hasta tres; una pared mas alta la detiene
        double y = ZombieCombat.ground(this.mob.level(), next.x, last.y, next.z, 2, 3);
        if (Double.isNaN(y) || y - last.y > 1.1) {
            this.stopped = true;
            return;
        }
        Vec3 point = new Vec3(next.x, y, next.z);
        this.points[++this.reached] = point;
        for (LivingEntity entity : ZombieCombat.around(this.mob, point, WIDTH, 1.0, 1.0)) {
            if (!this.struck.add(entity.getId())) continue;
            boolean hit = ZombieCombat.hit(this.mob, null, entity, this.damage, this.dir.scale(0.35).add(0.0, 0.45, 0.0));
            if (hit && this.fire) entity.igniteForSeconds(4.0F);
        }
    }

    private void burn() {
        Set<Integer> burnt = new HashSet<>();
        for (int i = 0; i <= this.reached; i += 2) {
            for (LivingEntity entity : ZombieCombat.around(this.mob, this.points[i], WIDTH, 0.6, 0.6)) {
                if (!burnt.add(entity.getId()) || entity.fireImmune()) continue;
                entity.igniteForSeconds(3.0F);
                entity.hurt(this.mob.damageSources().inFire(), BURN_DAMAGE);
            }
        }
    }

    /** Punto del suelo por delante de {@code from}, para nacer a la altura correcta. */
    static Vec3 startAt(MutantZombie mob, Vec3 dir, double distance) {
        Vec3 pos = mob.position().add(dir.scale(distance));
        double y = ZombieCombat.ground(mob.level(), pos.x, pos.y, pos.z, 2, 3);
        return new Vec3(pos.x, Double.isNaN(y) ? Mth.floor(mob.getY()) : y, pos.z);
    }
}
