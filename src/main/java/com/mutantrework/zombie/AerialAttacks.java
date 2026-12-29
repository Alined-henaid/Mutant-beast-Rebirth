package com.mutantrework.zombie;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ataques con salto. */
final class AerialAttacks {
    private AerialAttacks() {
    }

    /** Salta y cae con el hacha donde estaba el objetivo. El circulo aparece al despegar. */
    static final class Leap extends ZombieAttack {
        private static final int JUMP = 14;
        private static final double RADIUS = 4.5;
        private static final double MAX_RANGE = 26.0;
        private static final double FLUNG_RANGE = 48.0;

        private Vec3 from = Vec3.ZERO;
        private Vec3 way = Vec3.ZERO;
        private int flight;
        private double height;
        /** Lo lanza un esqueleto con el ancla. */
        private boolean thrown;

        Leap(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.LEAP, ZombieAnimations.LEAP);
        }

        @Override
        boolean isReady() {
            return this.brain.flung > 0 || super.isReady();
        }

        @Override
        int weight(LivingEntity target, double distance) {
            if (this.brain.flung > 0) return distance > 5.0 ? 50_000 : 0;
            return distance > 7.0 && distance < MAX_RANGE && this.brain.hasAxe() && this.mob.onGround()
                    && Math.abs(target.getY() - this.mob.getY()) < 9.0 && this.mob.hasLineOfSight(target) ? 50 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.thrown = this.brain.flung > 0;
            this.brain.flung = 0;
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_GRUNT_SOUND_EVENT, 1.5F, 0.6F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.animation() == ZombieAnimations.LAND) {
                this.aim(tick, 0);
                return;
            }
            this.aim(tick, JUMP);
            if (tick < JUMP) return;
            if (tick == JUMP) this.takeOff(level);
            int step = tick - JUMP;
            this.mob.resetFallDistance();
            if (step > 3 && this.mob.onGround() || step > this.flight + 40) {
                this.land(level);
            } else if (step < this.flight) {
                double next = this.rise((step + 1.0) / this.flight) - this.rise((double) step / this.flight);
                this.mob.setDeltaMovement(this.way.x / this.flight, next, this.way.z / this.flight);
                this.mob.hasImpulse = true;
            } else {
                this.mob.setDeltaMovement(0.0, -1.4, 0.0);
            }
        }

        private void takeOff(ServerLevel level) {
            this.from = this.mob.position();
            Vec3 aim = RangedAttacks.lead(this.target, 16.0, 3.5);
            double ground = ZombieCombat.ground(level, aim.x, aim.y, aim.z, 1, 8);
            // Cae con el hacha por delante: el cuerpo se queda algo corto
            this.dir = ZombieCombat.flat(this.from, aim, this.mob);
            Vec3 landing = new Vec3(aim.x, Double.isNaN(ground) ? this.from.y : ground, aim.z);
            this.way = landing.subtract(this.dir.scale(1.5)).subtract(this.from);
            double distance = Math.sqrt(this.way.horizontalDistanceSqr());
            double range = this.thrown ? FLUNG_RANGE : MAX_RANGE;
            if (distance > range) this.way = new Vec3(this.way.x * range / distance, this.way.y, this.way.z * range / distance);
            // Lanzado con el ancla vuela mas tenso
            this.flight = (int) (this.thrown ? 14.0 + Math.min(distance, range) * 0.32 : 18.0 + Math.min(distance, range) * 0.5);
            this.height = 6.0 + Math.max(0.0, this.way.y);
            if (this.thrown) Vfx.send(level, VfxType.DASH, this.from, Vec3.ZERO, 1.8F, Vfx.PURPLE_FIRE, this.flight, this.mob);
            Vfx.warning(level, landing, (float) RADIUS, this.flight + 2, this.mob);
            Vfx.send(level, VfxType.SHOCKWAVE, this.from, 2.5F, Vfx.DUST, 10);
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.5F, 0.6F);
        }

        /** Altura de la parabola en {@code t} de 0 a 1. */
        private double rise(double t) {
            return this.way.y * t + 4.0 * this.height * t * (1.0 - t);
        }

        private void land(ServerLevel level) {
            this.play(ZombieAnimations.LAND);
            this.mob.setDeltaMovement(Vec3.ZERO);
            Vec3 pos = GroundCrack.startAt(this.mob, this.dir, 1.5);
            ZombieCombat.area(this.mob, null, pos, RADIUS, this.thrown ? ReworkConfig.ANCHOR.damage(1.0) : this.config.damage(1.0), 0.5, 1.0, 0.55, null);
            Vfx.send(level, VfxType.BLAST, pos, 4.0F, ZombieCombat.fire(this.mob), 1);
            Vfx.slam(level, pos, 0.0, 0.0, (float) RADIUS, Vfx.ZOMBIE);
            this.sound(SoundEvents.GENERIC_EXPLODE, 2.5F, 0.55F);
            this.sound(SoundEvents.ANVIL_LAND, 1.0F, 0.5F);
        }
    }

    /**
     * Levanta al objetivo, le lanza el hacha y salta a rematarlo. Bloquear o esquivar el primer golpe lo corta entero.
     */
    static final class Combo extends ZombieAttack {
        private static final int LIFT = 15;
        private static final double REACH = 4.6;

        private boolean lifted;
        private boolean finished;
        @Nullable
        private ThrownAxe axe;

        Combo(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.COMBO, ZombieAnimations.GRAB);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 4.2 && this.sameHeight(target) && this.brain.hasAxe() && this.mob.onGround()
                    && ZombieCombat.resistance(target) < 0.7 ? 40 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.lifted = false;
            this.finished = false;
            this.axe = null;
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_GRUNT_SOUND_EVENT, 1.5F, 0.8F);
            Vfx.warning(level, this.mob.position(), (float) REACH, LIFT, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            EntityAnimation phase = this.animation();
            if (phase == ZombieAnimations.GRAB) {
                this.aim(tick, LIFT - 3);
                if (tick == LIFT) this.lift(level);
                else if (tick == LIFT + 7 && this.lifted) this.play(ZombieAnimations.GRAB_THROW);
            } else if (phase == ZombieAnimations.GRAB_THROW) {
                this.aim(tick, 20);
                if (tick == 6) this.throwAxe(level);
                else if (tick == 13) {
                    this.play(ZombieAnimations.GRAB_AIR);
                    Vfx.send(level, VfxType.SHOCKWAVE, this.mob.position(), 2.5F, Vfx.DUST, 10);
                }
            } else if (phase == ZombieAnimations.GRAB_AIR || phase == ZombieAnimations.GRAB_STRIKE) {
                this.air(level, tick);
            } else {
                this.aim(tick, 0);
            }
        }

        private void lift(ServerLevel level) {
            float damage = this.config.damage(1.0 / 3.0);
            Vec3 center = this.mob.position().add(this.dir.scale(1.6));
            Vfx.send(level, VfxType.SHOCKWAVE, center, 2.5F, Vfx.ZOMBIE, 10);
            this.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.6F);
            for (LivingEntity entity : ZombieCombat.around(this.mob, center, REACH - 1.6, 1.0, 2.5)) {
                boolean main = entity == this.target;
                if (main) entity.stopRiding();
                boolean hit = ZombieCombat.hit(this.mob, null, entity, damage, new Vec3(0.0, main ? 1.2 : 0.6, 0.0));
                if (main) this.lifted = hit && entity.isAlive();
            }
        }

        private void throwAxe(ServerLevel level) {
            Vec3 from = this.mob.position().add(this.dir.x, 3.2, this.dir.z);
            Vec3 way = this.target.getBoundingBox().getCenter().subtract(from);
            double length = way.length();
            Vec3 motion = length > 1.0E-4 ? way.scale(1.9 / length) : new Vec3(0.0, 1.9, 0.0);
            this.axe = new ThrownAxe(this.mob, from, motion, this.target);
            ZombieBrain.setGear(this.mob, Gear.AXE, false);
            level.addFreshEntity(this.axe);
            this.sound(SoundEvents.TRIDENT_THROW, 2.0F, 0.6F);
        }

        private void air(ServerLevel level, int tick) {
            this.mob.resetFallDistance();
            this.mob.getLookControl().setLookAt(this.target, 60.0F, 60.0F);
            if (!this.finished) {
                Vec3 way = this.target.position().subtract(this.mob.position().add(0.0, 1.2, 0.0));
                double distance = way.length();
                if (tick > 22 || !this.target.isAlive() || this.target.level() != level || distance > 24.0) {
                    this.finished = true;
                } else if (tick >= 4 && distance < 2.8) {
                    this.finish(level);
                } else if (distance > 1.0E-4) {
                    this.mob.setDeltaMovement(way.scale(Math.min(distance, 1.7) / distance));
                    this.mob.hasImpulse = true;
                }
            }
            if (tick > 3 && this.finished && this.mob.onGround() || tick > 56) {
                this.play(ZombieAnimations.GRAB_LAND);
                Vfx.slam(level, this.mob.position(), 0.0, 0.0, 3.5F, Vfx.ZOMBIE);
                this.sound(SoundEvents.GENERIC_EXPLODE, 1.2F, 0.7F);
            }
        }

        private void finish(ServerLevel level) {
            this.finished = true;
            this.recoverAxe();
            this.play(ZombieAnimations.GRAB_STRIKE);
            Vec3 way = ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
            Vec3 center = this.target.getBoundingBox().getCenter();
            this.target.invulnerableTime = 0;
            ZombieCombat.hit(this.mob, null, this.target, this.config.damage(1.0), way.scale(0.35).add(0.0, -1.6, 0.0));
            ZombieCombat.area(this.mob, null, center.add(0.0, -1.0, 0.0), 3.0, this.config.damage(0.6), 0.7, 0.6, 0.0, this.target);
            this.mob.setDeltaMovement(way.scale(0.1).add(0.0, -0.4, 0.0));
            Vfx.send(level, VfxType.FORGE, center, 3.0F, ZombieCombat.fire(this.mob), 1);
            Vfx.send(level, VfxType.SHAKE, center, 5.0F, ZombieCombat.fire(this.mob), 12);
            this.sound(SoundEvents.PLAYER_ATTACK_CRIT, 2.5F, 0.5F);
            this.sound(SoundEvents.ANVIL_LAND, 1.2F, 0.7F);
        }

        private void recoverAxe() {
            if (this.axe != null) this.axe.giveBack(this.mob);
            this.axe = null;
            if (!this.brain.hasAxe()) ZombieBrain.setGear(this.mob, Gear.AXE, true);
        }

        @Override
        void stop() {
            this.recoverAxe();
        }
    }
}
