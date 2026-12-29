package com.mutantrework.golem;

import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Solo mueven: los ataques los decide GolemBrain. */
public final class GolemGoals {
    /** Mas lejos del dueno deja la pelea. */
    private static final double LEASH = 26.0;

    private GolemGoals() {
    }

    private static boolean busy(MutantSnowGolem mob) {
        return ReworkedGolem.of(mob).mutantrework$action() != GolemAction.NONE;
    }

    private static boolean follows(MutantSnowGolem mob) {
        return ReworkedGolem.of(mob).mutantrework$order() == GolemOrder.FOLLOW && mob.getOwnerId().isPresent() && !mob.isLeashed();
    }

    public static final class Fight extends Goal {
        private final MutantSnowGolem mob;
        private int repath;

        public Fight(MutantSnowGolem mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || !target.isAlive() || ReworkedGolem.of(this.mob).mutantrework$order() == GolemOrder.STAY) return false;
            Player owner = this.mob.getOwner();
            return !follows(this.mob) || owner == null || owner.distanceToSqr(this.mob) < LEASH * LEASH;
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || busy(this.mob)) return;
            this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            GolemGear gear = ReworkedGolem.of(this.mob).mutantrework$gear();
            double keep = gear == GolemGear.AXE ? 2.6 : gear == GolemGear.CREEPER || gear == GolemGear.SKELETON ? 14.0 : 10.0;
            if (this.mob.distanceTo(target) - target.getBbWidth() * 0.5 < keep && this.mob.getSensing().hasLineOfSight(target)) {
                this.mob.getNavigation().stop();
            } else if (--this.repath <= 0) {
                this.repath = this.adjustedTickDelay(12);
                this.mob.getNavigation().moveTo(target, gear == GolemGear.AXE ? 1.35 : 1.1);
            }
        }
    }

    public static final class Stay extends Goal {
        private final MutantSnowGolem mob;

        public Stay(MutantSnowGolem mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return ReworkedGolem.of(this.mob).mutantrework$order() == GolemOrder.STAY;
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
        }
    }

    public static final class Follow extends Goal {
        private final MutantSnowGolem mob;
        private int repath;

        public Follow(MutantSnowGolem mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean fartherThan(double distance) {
            Player owner = this.mob.getOwner();
            return owner != null && !owner.isSpectator() && follows(this.mob) && owner.distanceToSqr(this.mob) > distance * distance;
        }

        @Override
        public boolean canUse() {
            return this.fartherThan(9.0);
        }

        @Override
        public boolean canContinueToUse() {
            return this.fartherThan(5.0);
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player owner = this.mob.getOwner();
            if (owner == null || busy(this.mob) || --this.repath > 0) return;
            this.repath = this.adjustedTickDelay(10);
            if (this.fartherThan(LEASH + 4.0) && this.jumpTo(owner)) return;
            this.mob.getNavigation().moveTo(owner, 1.35);
        }

        /** Como las mascotas: aparece a su lado si se queda muy atras. */
        private boolean jumpTo(Player owner) {
            if (!owner.onGround()) return false;
            for (int i = 0; i < 10; i++) {
                Vec3 at = owner.position().add(Vec3.directionFromRotation(0.0F, this.mob.getRandom().nextFloat() * 360.0F).scale(2.5 + i * 0.2));
                double ground = ZombieCombat.ground(this.mob.level(), at.x, at.y, at.z, 2, 3);
                if (Double.isNaN(ground)) continue;
                Vec3 spot = new Vec3(at.x, ground, at.z);
                if (!this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(spot.subtract(this.mob.position())))
                        || this.mob.level().containsAnyLiquid(this.mob.getBoundingBox().move(spot.subtract(this.mob.position())))) continue;
                this.mob.moveTo(spot.x, spot.y, spot.z, this.mob.getYRot(), this.mob.getXRot());
                this.mob.getNavigation().stop();
                return true;
            }
            return false;
        }
    }
}
