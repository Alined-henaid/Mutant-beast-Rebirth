package com.mutantrework.skeleton;

import com.mutantrework.coop.Hunt;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Movimiento entre ataques: rodea al jugador a distancia de tiro y de vez en cuando se lanza al cuerpo a cuerpo. */
public class HunterMoveGoal extends Goal {
    private static final double NEAR = 6.0;
    private static final double FAR = 15.0;

    private final MutantSkeleton mob;
    private final SkeletonBrain brain;
    private int repath;
    private int mood;

    public HunterMoveGoal(MutantSkeleton mob, SkeletonBrain brain) {
        this.mob = mob;
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.mob.getTarget() != null && this.mob.getTarget().isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.repath = 0;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) return;
        this.mob.getLookControl().setLookAt(target, 30.0F, 40.0F);
        if (this.mood-- <= 0) {
            this.brain.rushing = !this.brain.rushing && this.mob.getRandom().nextInt(3) != 0;
            this.mood = this.brain.rushing ? 140 : 160 + this.mob.getRandom().nextInt(120);
        }
        if (this.brain.rest > 0) {
            this.mob.getNavigation().stop();
            this.repath = 0;
            return;
        }
        if (--this.repath > 0) return;
        this.repath = 10;
        double distance = this.mob.distanceTo(target);
        boolean netted = this.brain.isNetting(target);
        if (!this.mob.hasLineOfSight(target) || distance > FAR || !netted && (this.brain.rushing || this.brain.wantsGrab()) && distance > 2.5) {
            Hunt.approach(this.mob, target, 1.15);
        } else if (distance < NEAR && (netted || this.brain.isCrowded())) {
            if (!this.mob.getNavigation().isDone()) return;
            Vec3 away = DefaultRandomPos.getPosAway(this.mob, 10, 5, target.position());
            if (away != null) this.mob.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
        } else if (distance < NEAR || netted) {
            this.mob.getNavigation().stop(); // de cerca le planta cara
        } else if (this.mob.getNavigation().isDone()) {
            this.circle(target);
        }
    }

    /** Rodea al objetivo sin cambiar de distancia. */
    private void circle(LivingEntity target) {
        Vec3 out = this.mob.position().subtract(target.position());
        double turn = (this.mob.getRandom().nextBoolean() ? 1.0 : -1.0) * (0.5 + this.mob.getRandom().nextDouble() * 0.5);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        this.mob.getNavigation().moveTo(target.getX() + out.x * cos - out.z * sin, this.mob.getY(),
                target.getZ() + out.x * sin + out.z * cos, 1.0);
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }
}
