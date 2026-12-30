package com.mutantrework.enderman;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.KinesisHold;
import com.mutantrework.entity.VoidArm;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Castigos a quien huye o se esconde. */
final class GrabAttacks {
    private GrabAttacks() {
    }

    static final class Kinesis extends EndermanAttack {
        private static final double RANGE = 48.0;
        @Nullable
        private KinesisHold hold;
        private Vec3 aim = Vec3.ZERO;

        Kinesis(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.KINESIS, EndermanAction.KINESIS);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return this.brain.isFleeing() && sight && distance < RANGE - 4.0 ? 1000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.hold = null;
            this.brain.forgiveFlight();
            Vfx.send(level, VfxType.KINESIS_CHARGE, this.mob.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.7F, Vfx.ENDERMAN,
                    EndermanAction.KINESIS_FIRE, this.mob);
            this.sound(SoundEvents.BEACON_ACTIVATE, 3.0F, 0.6F);
        }

        private Vec3 hands() {
            return this.at(2.0, 0.0, 2.6);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < EndermanAction.KINESIS_FIRE - 4) this.face(30.0);
            if (tick < EndermanAction.KINESIS_FIRE) {
                if (tick % 8 == 0) this.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5F, 0.6F + tick * 0.03F);
                // Deja de seguir un momento antes: se puede esquivar
                if (tick == EndermanAction.KINESIS_FIRE - 4) this.aim = this.target.getBoundingBox().getCenter();
                return;
            }
            if (tick == EndermanAction.KINESIS_FIRE) {
                this.fire(level);
                return;
            }
            if (this.hold != null && !this.hold.isRemoved()) this.face(6.0);
            else if (this.hold != null || tick > EndermanAction.KINESIS_FIRE + 12) this.finish();
        }

        private void fire(ServerLevel level) {
            Vec3 from = this.hands();
            Vec3 to = from.add(SkeletonCombat.aim(from, this.aim, this.mob).scale(RANGE));
            to = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob)).getLocation();
            LivingEntity struck = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0), other -> EndermanCombat.canHarm(this.mob, other))) {
                Optional<Vec3> point = living.getBoundingBox().inflate(0.35).clip(from, to);
                if (point.isEmpty() || point.get().distanceToSqr(from) >= best) continue;
                best = point.get().distanceToSqr(from);
                struck = living;
            }
            if (struck != null) to = struck.getBoundingBox().getCenter();
            Vfx.send(level, VfxType.KINESIS_BEAM, from, to.subtract(from), 0.5F, Vfx.ENDERMAN, 12, null);
            this.sound(SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 1.5F);
            this.sound(SoundEvents.BEACON_POWER_SELECT, 3.0F, 0.7F);
            if (struck != null && EndermanCombat.hit(this.mob, struck, ReworkConfig.KINESIS.damage(1.0), Vec3.ZERO) && struck.isAlive()) {
                this.hold = new KinesisHold(this.mob, struck);
                level.addFreshEntity(this.hold);
            }
        }

        @Override
        void stop() {
            if (this.hold != null) this.hold.discard();
        }
    }

    static final class Kidnap extends EndermanAttack {
        private static final int TUNNEL = 6;
        private static final int DROP = 14;
        private Vec3 portal = Vec3.ZERO;
        private boolean grabbed;

        Kidnap(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.KIDNAP, EndermanAction.KIDNAP);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return this.brain.isHiding() && distance < 40.0 ? 1000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.grabbed = false;
            this.brain.forgiveHiding();
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.gone()) {
                this.finish();
                return;
            }
            if (tick == 2) {
                Vec3 center = this.target.getBoundingBox().getCenter();
                // Hacia donde haya hueco; si esta enterrado, encima mismo
                Vec3 out = null;
                for (int i = 0; i < 8 && out == null; i++) {
                    Vec3 way = Vec3.directionFromRotation(0.0F, this.target.getYRot() + i * 45.0F);
                    if (SkeletonCombat.isOpen(level, center, center.add(way.scale(1.5)), this.mob)) out = way;
                }
                if (out == null) out = Vec3.directionFromRotation(0.0F, this.target.getYRot());
                this.portal = center.add(out.scale(1.2)).add(0.0, 0.2, 0.0);
                level.addFreshEntity(new VoidArm(this.mob, this.target, VoidArm.KIDNAP, this.portal, out.scale(-1.0)));
                if (this.target.isInWater()) Vfx.send(level, VfxType.PIXELS, this.portal, 1.0F, 0x9FD8FF, 16);
                level.playSound(null, this.portal.x, this.portal.y, this.portal.z, SoundEvents.PORTAL_TRIGGER, this.mob.getSoundSource(), 0.6F, 1.5F);
            }
            int after = tick - EndermanAction.KIDNAP_GRAB;
            if (after == 0) {
                this.grabbed = this.target.getBoundingBox().getCenter().distanceTo(this.portal) < 3.2;
                if (!this.grabbed) {
                    this.finish();
                    return;
                }
                this.target.playSound(SoundEvents.ENDER_EYE_DEATH, 2.0F, 0.5F);
            }
            if (!this.grabbed) return;
            if (after < DROP) {
                // Tira de el hacia el portal
                Vec3 pull = this.portal.subtract(this.target.getBoundingBox().getCenter());
                this.target.setDeltaMovement(pull.scale(0.35));
                this.target.hurtMarked = true;
                this.target.resetFallDistance();
            }
            if (after == TUNNEL) Vfx.send(level, VfxType.TUNNEL, this.target.position(), Vec3.ZERO, 1.0F, Vfx.ENDERMAN, 9, this.target);
            if (after == DROP) this.drop(level);
            if (after > DROP) this.face(20.0);
        }

        private void drop(ServerLevel level) {
            Vec3 spot = EndermanCombat.room(level, this.target, this.mob.position(), 2.5, 6.0, this.mob.yBodyRot);
            if (spot == null) return;
            this.target.stopRiding();
            this.target.teleportTo(spot.x, spot.y, spot.z);
            this.target.setDeltaMovement(Vec3.ZERO);
            this.target.hurtMarked = true;
            this.target.resetFallDistance();
            Vec3 way = ZombieCombat.flat(this.mob.position(), spot, this.mob);
            Vfx.send(level, VfxType.PORTAL, spot.add(way.scale(-0.6)).add(0.0, 1.1, 0.0), way, 1.1F, Vfx.ENDERMAN, 20, null);
            Vfx.send(level, VfxType.CLOAK, spot.add(0.0, 0.8, 0.0), 1.0F, Vfx.ENDERMAN, 1);
            EndermanCombat.hit(this.mob, this.target, ReworkConfig.KIDNAP.damage(1.0), Vec3.ZERO);
            level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PLAYER_TELEPORT, this.mob.getSoundSource(), 1.5F, 0.6F);
        }
    }
}
