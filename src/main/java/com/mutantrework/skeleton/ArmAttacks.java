package com.mutantrework.skeleton;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Encender el ojo y todo lo del brazo que se arranca. */
final class ArmAttacks {
    private ArmAttacks() {
    }

    /** Al descubrir a un jugador. Da un respiro antes del primer ataque. */
    static final class Detect extends SkeletonAttack {
        Detect(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, null, SkeletonAnimations.DETECT);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.surprised ? URGENT : 0;
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        boolean usesAxe() {
            return true;
        }

        @Override
        void start(ServerLevel level) {
            this.brain.surprised = false;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, 40, 0.0);
            if (tick == 8) this.sound(SoundEvents.FIRECHARGE_USE, 1.5F, 0.6F);
            if (tick == 12) this.sound(ModSoundEvents.ENTITY_MUTANT_SKELETON_AMBIENT_SOUND_EVENT.value(), 2.5F, 0.6F);
        }
    }

    /** Se arranca el brazo derecho y lo lanza. */
    static final class Throw extends SkeletonAttack {
        Throw(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.ARM_THROW, SkeletonAnimations.ARM_RIP);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.hasArm() && this.mob.getHealth() < this.mob.getMaxHealth() * 0.6F
                    && distance > 4.0 && distance < 24.0 ? 200 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, 28, 5.0);
            ReworkedSkeleton skeleton = ReworkedSkeleton.of(this.mob);
            if (tick == 6 || tick == 10) this.sound(SoundEvents.BONE_BLOCK_HIT, 2.0F, 0.6F);
            if (tick == 15) {
                skeleton.mutantrework$setFlag(ReworkedSkeleton.ARM_LOST, true);
                skeleton.mutantrework$setFlag(ReworkedSkeleton.HOLDS_ARM, true);
                this.sound(SoundEvents.BONE_BLOCK_BREAK, 2.5F, 0.5F);
                this.sound(ModSoundEvents.ENTITY_MUTANT_SKELETON_HURT_SOUND_EVENT.value(), 2.0F, 0.6F);
                Vfx.send(level, VfxType.SMOKE_BURST, this.mob.position().add(0.0, 2.7 + Hover.lift(this.mob), 0.0), 1.0F, Vfx.SKELETON, 1);
            }
            if (tick != 32) return;
            skeleton.mutantrework$setFlag(ReworkedSkeleton.HOLDS_ARM, false);
            Vec3 forward = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
            Vec3 from = this.mob.position().add(0.0, 2.8 + Hover.lift(this.mob), 0.0).add(forward.scale(0.8));
            Vec3 way = new Vec3(this.aim.x, this.target.getY(), this.aim.z).subtract(from);
            double count = Mth.clamp(way.horizontalDistance() * 1.2, 10.0, 26.0);
            SeveredArm arm = new SeveredArm(this.mob, from,
                    new Vec3(way.x / count, way.y / count + SeveredArm.GRAVITY * (count - 1.0) * 0.5, way.z / count));
            level.addFreshEntity(arm);
            this.brain.setArm(arm);
            this.sound(SoundEvents.TRIDENT_THROW.value(), 2.0F, 0.5F);
        }

        @Override
        void stop() {
            // Interrumpido con el brazo aun en la mano: lo conserva
            ReworkedSkeleton skeleton = ReworkedSkeleton.of(this.mob);
            if (skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_ARM)) {
                skeleton.mutantrework$setFlag(ReworkedSkeleton.HOLDS_ARM, false);
                this.brain.setArm(null);
            }
        }
    }

    /** Le destruyeron el brazo: desaparece y vuelve con el puesto. */
    static final class Reattach extends SkeletonAttack {
        Reattach(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, null, SkeletonAnimations.VANISH);
        }

        @Override
        boolean needsGround() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.isArmDestroyed() ? URGENT : 0;
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        boolean usesAxe() {
            return true;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.animation() == SkeletonAnimations.VANISH) {
                int covered = SkeletonAnimations.CAMO_START + SkeletonAnimations.CAMO_TICKS;
                if (tick == SkeletonAnimations.CAMO_START) {
                    StalkAttack.startCloak(this.mob);
                } else if (tick == covered) {
                    StalkAttack.cloak(level, this.mob, true);
                } else if (tick == covered + 1) {
                    this.play(SkeletonAnimations.REATTACH);
                }
                return;
            }
            this.track(tick, 40, 0.0);
            if (tick == 8 || tick == 13) this.sound(SoundEvents.BONE_BLOCK_PLACE, 2.0F, 0.6F);
            if (tick == 18) {
                this.brain.setArm(null);
                StalkAttack.cloak(level, this.mob, false);
                this.sound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 2.0F, 0.6F);
            }
        }

        @Override
        void stop() {
            this.brain.setArm(null);
            this.mob.setInvisible(false);
            ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, false);
        }
    }
}
