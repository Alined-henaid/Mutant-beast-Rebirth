package com.mutantrework.skeleton;

import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.HunterBolt;
import com.mutantrework.entity.HunterGrenade;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ataques a distancia con la ballesta y granadas. */
final class ShotAttacks {
    private ShotAttacks() {
    }

    /** Flecha grande. Fija la punteria 4 ticks antes de disparar. */
    static final class Heavy extends SkeletonAttack {
        private static final double SPEED = 6.6;

        Heavy(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.HEAVY_SHOT, SkeletonAnimations.SHOT, SkeletonAnimations.SHOT_FAST);
        }

        @Override
        boolean worksWithAxe() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance > 4.0 && distance < 36.0 ? 40 : this.brain.isNetting(target) ? 40 : 0;
        }

        @Override
        boolean worksOnNet() {
            return true;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, this.at(12), this.mob.distanceTo(this.target) / (SPEED * HunterBolt.boost(this.mob)) * 0.7);
            this.loadingSounds(tick, this.at(11));
            if (tick != this.at(16)) return;
            // Al atrapado no puede moverse: mitad de dano
            float damage = this.config.damage(this.brain.isNetting(this.target) ? 0.5 : 1.0);
            Vec3 pos = this.muzzle();
            level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.HEAVY, pos,
                    SkeletonCombat.aim(pos, this.aim, this.mob).scale(SPEED), damage));
            this.flash(level, pos, 1.0F, Vfx.HUNTER);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.6F);
        }
    }

    /** Primera etapa: la misma flecha, mas lenta, con la ballesta y la animacion del original. */
    static final class OldHeavy extends SkeletonAttack {
        private static final double SPEED = 4.0;
        private static final int SHOOT = 26;

        OldHeavy(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.HEAVY_SHOT, MutantSkeleton.SHOOT_ANIMATION);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.START;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance > 5.0 && distance < 30.0 ? 40 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, SHOOT - 5, this.mob.distanceTo(this.target) / SPEED * 0.7);
            this.loadingSounds(tick, 20);
            if (tick != SHOOT) return;
            Vec3 pos = this.muzzle();
            level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.HEAVY, pos,
                    SkeletonCombat.aim(pos, this.aim, this.mob).scale(SPEED), this.config.damage(0.7)));
            this.flash(level, pos, 0.8F, Vfx.SKELETON);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.7F);
        }
    }

    static final class Explosive extends SkeletonAttack {
        private static final double SPEED = 5.1;

        Explosive(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.EXPLOSIVE_SHOT, SkeletonAnimations.EXPLOSIVE, SkeletonAnimations.EXPLOSIVE_FAST);
        }

        @Override
        boolean worksWithAxe() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance > 7.0 && distance < 28.0 ? 28 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, this.at(17), this.mob.distanceTo(this.target) / (SPEED * HunterBolt.boost(this.mob)) * 0.6);
            this.loadingSounds(tick, this.at(14));
            if (tick == this.at(8)) this.sound(SoundEvents.FLINTANDSTEEL_USE, 2.0F, 0.7F);
            if (tick != this.at(21)) return;
            // Hacia los pies: si falla, la carga queda en el suelo a su lado
            Vec3 pos = this.muzzle();
            this.aim = this.aim.add(0.0, -this.target.getBbHeight() * 0.3, 0.0);
            level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.EXPLOSIVE, pos,
                    SkeletonCombat.aim(pos, this.aim, this.mob).scale(SPEED), this.config.damage(1.0)));
            this.flash(level, pos, 1.2F, Vfx.LAVA);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.5F);
            this.sound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.8F);
        }
    }

    /** Entierra los pies y dispara sin parar. Gira despacio: rodearlo lo deja apuntando al vacio. */
    static final class Barrage extends SkeletonAttack {
        private static final int FIRST = 26;
        private static final int LAST = 78;
        private float yaw;
        private float pitch;

        Barrage(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.BARRAGE, SkeletonAnimations.BARRAGE, SkeletonAnimations.BARRAGE_FAST);
        }

        @Override
        boolean needsGround() {
            return true;
        }

        @Override
        boolean worksWithAxe() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance > 6.0 && distance < 26.0 && this.mob.onGround() ? 26 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.mob.setDeltaMovement(0.0, Math.min(0.0, this.mob.getDeltaMovement().y), 0.0);
            this.loadingSounds(tick, this.at(22));
            if (tick == this.at(7) || tick == this.at(14)) {
                Vfx.send(level, VfxType.BURROW, this.mob.position(), 1.2F, Vfx.DUST, 1);
                this.sound(SoundEvents.ROOTED_DIRT_BREAK, 2.0F, 0.6F);
            }
            Vec3 chest = this.mob.position().add(0.0, SHOULDER, 0.0);
            Vec3 way = this.target.getBoundingBox().getCenter().subtract(chest);
            float wantedYaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            float wantedPitch = (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
            int first = this.at(FIRST);
            boolean free = tick < first - 4;
            this.yaw = free ? wantedYaw : Mth.approachDegrees(this.yaw, wantedYaw, 2.6F);
            this.pitch = free ? wantedPitch : Mth.approachDegrees(this.pitch, wantedPitch, 2.6F);
            this.aim = chest.add(Vec3.directionFromRotation(this.pitch, this.yaw).scale(Math.max(4.0, way.length())));
            this.track(1, 0, 0.0);
            if (tick < first || tick > this.at(LAST) || (tick - first) % (Stage.isEnd(this.mob) ? 2 : 3) != 0) return;
            RandomSource random = this.mob.getRandom();
            Vec3 pos = this.muzzle();
            Vec3 dir = SkeletonCombat.aim(pos, this.aim, this.mob)
                    .add(random.nextGaussian() * 0.025, random.nextGaussian() * 0.02, random.nextGaussian() * 0.025);
            level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.LIGHT, pos, dir.scale(6.0), this.config.damage(1.0)));
            this.flash(level, pos, 0.5F, Vfx.SKELETON);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 1.2F, 1.1F);
        }
    }

    static final class Grenades extends SkeletonAttack {
        private static final double[] SIDE = {0.0, 2.6, -2.6};

        Grenades(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.GRENADE, SkeletonAnimations.GRENADE);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance > 5.0 && distance < 20.0 ? 26 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, 16, 6.0);
            if (tick == 5) this.sound(SoundEvents.TRIPWIRE_CLICK_ON, 2.0F, 1.3F);
            int index = (tick - 18) / 3;
            if (tick < 18 || tick > 24 || (tick - 18) % 3 != 0) return;
            Vec3 forward = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
            Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
            Vec3 from = this.mob.position().add(0.0, 3.0 + Hover.lift(this.mob), 0.0).add(forward.scale(0.9)).subtract(side.scale(0.6));
            if (!SkeletonCombat.isOpen(level, this.mob.getEyePosition(), from, this.mob)) from = this.mob.getEyePosition();
            // Cae algo antes del objetivo y llega rebotando
            Vec3 goal = new Vec3(this.aim.x, this.target.getY(), this.aim.z).add(side.scale(SIDE[index])).subtract(forward.scale(2.5));
            Vec3 way = goal.subtract(from);
            double count = Mth.clamp(way.horizontalDistance() * 1.5, 14.0, 26.0);
            level.addFreshEntity(new HunterGrenade(this.mob, from,
                    new Vec3(way.x / count, way.y / count + HunterGrenade.GRAVITY * (count + 1.0) * 0.5, way.z / count)));
            this.sound(SoundEvents.SNOWBALL_THROW, 1.5F, 0.6F);
        }
    }

    /** Flecha de sculk: atraviesa todo en linea recta. La punteria queda fijada 7 ticks antes. */
    static final class Sculk extends SkeletonAttack {
        private static final double RANGE = 40.0;
        private static final double WIDTH = 0.9;

        Sculk(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.SCULK_SHOT, SkeletonAnimations.SCULK);
        }

        @Override
        boolean worksWithAxe() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.isHiding() && distance < RANGE - 6.0 ? 4000 : 0;
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, 43, 0.0);
            if (tick == 4) this.sound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.5F, 0.5F);
            if (tick == 8) this.sound(SoundEvents.SCULK_CATALYST_BLOOM, 2.5F, 0.7F);
            if (tick == 12) this.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 1.0F);
            if (tick >= 12 && tick < 44 && tick % 8 == 0) {
                Vfx.send(level, VfxType.IMPLOSION, this.muzzle(), 1.0F, Vfx.SCULK, 9);
            }
            if (tick != 50) return;
            Vec3 pos = this.muzzle();
            Vec3 dir = SkeletonCombat.aim(pos, this.aim, this.mob);
            double length = Math.min(RANGE, pos.distanceTo(this.aim) + 8.0);
            Vec3 end = pos.add(dir.scale(length));
            Vfx.send(level, VfxType.SONIC, pos, dir.scale(length), 1.2F, Vfx.SCULK, 14, null);
            this.mob.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, end).inflate(WIDTH + 1.0), other -> SkeletonCombat.canHarm(this.mob, other))) {
                AABB box = living.getBoundingBox().inflate(WIDTH);
                if (!box.contains(pos) && box.clip(pos, end).isEmpty()) continue;
                if (living.hurt(level.damageSources().sonicBoom(this.mob), this.config.damage(1.0))) {
                    double force = 1.0 - Mth.clamp(ZombieCombat.resistance(living), 0.0, 1.0);
                    living.push(dir.x * 1.5 * force, 0.35 * force, dir.z * 1.5 * force);
                    living.hurtMarked = true;
                }
            }
        }
    }
}
