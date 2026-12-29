package com.mutantrework.skeleton;

import com.mutantrework.entity.Harpoon;
import com.mutantrework.entity.Courier;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Anchor;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Lo que el esqueleto hace junto a un zombie mutante: golpear y devolver su hacha, y lanzarlo con el ancla. */
final class CoopAttacks {
    private CoopAttacks() {
    }

    /** Hachazo de arriba abajo con el hacha prestada. */
    static final class Chop extends SkeletonAttack {
        private static final int HIT = 16;
        private static final double REACH = 4.8;

        Chop(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, null, SkeletonAnimations.AXE_CHOP);
        }

        @Override
        boolean needsGround() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.holdsAxe() && distance < 4.4 ? URGENT : 0;
        }

        @Override
        boolean usesAxe() {
            return true;
        }

        @Override
        void start(ServerLevel level) {
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) REACH, Vfx.DANGER, HIT, this.mob);
            this.sound(ModSoundEvents.ENTITY_MUTANT_SKELETON_AMBIENT_SOUND_EVENT.value(), 1.6F, 0.7F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, HIT - 4, 0.0);
            if (tick != HIT) return;
            Vec3 dir = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
            Vec3 pos = this.mob.position().add(dir.scale(2.6));
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(REACH, 1.5, REACH), SkeletonCombat::canHarm)) {
                Vec3 way = living.position().subtract(this.mob.position());
                double distance = way.horizontalDistance();
                if (distance - living.getBbWidth() * 0.5 > REACH || distance > 1.2 && way.x * dir.x + way.z * dir.z < distance * 0.7
                        || !this.mob.hasLineOfSight(living)) continue;
                SkeletonCombat.hit(this.mob, null, living, ReworkConfig.AXE_PASS.damage(1.0), dir.scale(0.9).add(0.0, 0.35, 0.0));
                living.igniteForSeconds(4.0F);
            }
            Vfx.slam(level, pos, dir.x, dir.z, 2.6F, Vfx.PURPLE_FIRE);
            this.sound(SoundEvents.ANVIL_LAND, 1.4F, 0.6F);
            this.sound(SoundEvents.PLAYER_ATTACK_STRONG, 2.0F, 0.6F);
        }
    }

    /** Tras un rato la lanza: pasa por el jugador y vuelve con su dueno. */
    static final class Toss extends SkeletonAttack {
        private static final int THROW = 18;

        Toss(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, null, SkeletonAnimations.AXE_TOSS);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.wantsToss() && distance < 34.0 && (distance > 4.4 || this.brain.isTired()) ? URGENT * 4 : 0;
        }

        @Override
        boolean usesAxe() {
            return true;
        }

        @Override
        void start(ServerLevel level) {
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) Math.min(this.mob.distanceTo(this.target) + 4.0, 36.0),
                    Vfx.DANGER, THROW, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, THROW - 4, 3.0);
            if (tick != THROW) return;
            Vec3 from = this.mob.position().add(0.0, 2.4 + Hover.lift(this.mob), 0.0).add(ZombieCombat.flat(this.mob.position(), this.aim, this.mob));
            this.brain.tossAxe(level, from, SkeletonCombat.aim(from, this.aim, this.mob), this.target);
            this.sound(SoundEvents.TRIDENT_THROW.value(), 3.0F, 0.5F);
        }
    }

    /** Engancha al zombie mutante y lo lanza sobre un jugador lejano. */
    static final class Fling extends SkeletonAttack {
        private static final int FIRE = 14;

        @Nullable
        private MutantZombie zombie;

        Fling(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.ANCHOR, SkeletonAnimations.ANCHOR);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.END;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            MutantZombie found = this.brain.allies.zombie();
            if (found == null || distance < 14.0 || !this.brain.hasArm() || !found.onGround() || found.isAnimationPlaying()) return 0;
            double gap = this.mob.distanceTo(found);
            double jump = found.distanceTo(target);
            if (gap < 3.0 || gap > 20.0 || jump < 10.0 || jump > 46.0 || !this.mob.hasLineOfSight(found) || !found.hasLineOfSight(target)) return 0;
            this.zombie = found;
            return 90;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.zombie == null || !this.zombie.isAlive()) {
                this.finish();
                return;
            }
            this.aim = this.zombie.position().add(0.0, 2.0, 0.0);
            this.mob.getLookControl().setLookAt(this.aim.x, this.aim.y, this.aim.z, 40.0F, 40.0F);
            this.loadingSounds(tick, 9);
            if (tick != FIRE) return;
            Vec3 pos = this.muzzle();
            level.addFreshEntity(new Anchor(this.mob, this.zombie, this.target, pos));
            this.flash(level, pos, 1.2F, Vfx.HUNTER);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.5F);
            this.sound(SoundEvents.CHAIN_BREAK, 2.0F, 0.6F);
        }

        @Override
        void stop() {
            this.zombie = null;
        }
    }

    /** El mensajero tarda demasiado: lo engancha con el arpon y la pieza acaba puesta en el acto. */
    static final class Fetch extends SkeletonAttack {
        private static final int FIRE = 16;
        private static final double RANGE = 72.0;

        @Nullable
        private Courier courier;
        @Nullable
        private Harpoon harpoon;

        Fetch(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, null, SkeletonAnimations.HARPOON);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            Courier found = this.brain.parcel();
            if (found == null || found.distanceToSqr(this.mob) > RANGE * RANGE) return 0;
            this.courier = found;
            return URGENT * 8;
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        boolean worksWithAxe() {
            return true;
        }

        @Override
        void start(ServerLevel level) {
            this.harpoon = null;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.courier == null || this.harpoon == null && !this.courier.isAlive() || this.harpoon != null && this.harpoon.isRemoved()) {
                this.finish();
                return;
            }
            this.aim = this.courier.getBoundingBox().getCenter();
            this.mob.getLookControl().setLookAt(this.aim.x, this.aim.y, this.aim.z, 40.0F, 40.0F);
            if (tick == 2) this.sound(SoundEvents.CHAIN_PLACE, 2.0F, 0.6F);
            if (tick == 8) this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 2.0F, 0.5F);
            if (tick != FIRE) return;
            Vec3 pos = this.muzzle();
            this.harpoon = new Harpoon(this.mob, pos, SkeletonCombat.aim(pos, this.aim, this.mob).scale(Harpoon.FETCH_SPEED)).fetching(this.courier);
            level.addFreshEntity(this.harpoon);
            this.flash(level, pos, 1.0F, Vfx.SKELETON);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.5F);
            this.sound(SoundEvents.TRIDENT_THROW.value(), 1.5F, 0.6F);
        }

        @Override
        void stop() {
            if (this.harpoon != null) this.harpoon.letGo();
            this.harpoon = null;
            this.courier = null;
        }
    }
}
